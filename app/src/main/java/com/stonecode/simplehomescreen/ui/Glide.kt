package com.stonecode.simplehomescreen.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.unit.toSize
import kotlin.math.roundToInt

/**
 * Moves something from its place on the front screen of a folding phone to its place on the inner
 * one while the phone is opened, and back while it is closed. [key] is the same on both screens.
 * What was not on the front screen fades in.
 */
internal fun Modifier.gliding(key: Any): Modifier = this then GlideElement(key)

/**
 * [gliding] for an icon with its name, which is below it on one screen and maybe beside it on the
 * other. The icon glides to its place and takes the name along.
 */
internal fun Modifier.glidingByIcon(key: Any, iconSize: Dp, padding: Dp, alignment: Alignment): Modifier =
    this then GlideElement(key, icon = Icon(iconSize, padding, alignment))

/** [gliding] for something that is wider or higher on one of the screens. It is laid out again on the way. */
internal fun Modifier.glidingBounds(key: Any): Modifier = this then GlideElement(key, resized = true)

/** Fades in on the inner screen, for text and for what the front screen never has. Text can wrap differently there. */
internal fun Modifier.emerging(): Modifier = this then GlideElement(key = null)

/** Where things are on the front screen, so that the inner screen can take over from there. */
internal class FrontPlaces {
    private val onScreen = mutableMapOf<Any, Pair<LayoutCoordinates, Rect>>()
    private var places = emptyMap<Any, Rect>()
    private var screen = Size.Zero

    /** Something came on the screen or moved there. [anchor] is the part of it that counts. */
    fun add(key: Any, coordinates: LayoutCoordinates, anchor: Rect) {
        onScreen[key] = coordinates to anchor
    }

    fun remove(key: Any, coordinates: LayoutCoordinates) {
        if (onScreen[key]?.first === coordinates) onScreen -= key
    }

    /** Takes note of what is on the front screen right now, which is [size] big. */
    fun remember(size: IntSize) {
        val visible = onScreen.filterValues { (it) -> it.isAttached && it.boundsInRoot().height > it.size.height / 2 }
        places = visible.mapValues { (_, it) -> it.second.translate(it.first.positionInRoot()) }
        screen = size.toSize()
    }

    /**
     * Where [key] was, seen from the inner screen. The front screen lies right on top of the half
     * that stays put, the right one. The two can differ in how many pixels they have there.
     */
    fun find(key: Any, inner: IntSize): Rect? {
        val place = places[key] ?: return null
        val half = Size(inner.width / 2f, inner.height.toFloat())
        val scale = minOf(half.width / screen.width, half.height / screen.height)
        val corner = Offset(
            x = half.width + (half.width - screen.width * scale) / 2,
            y = (half.height - screen.height * scale) / 2,
        )
        return Rect(corner + place.topLeft * scale, place.size * scale)
    }
}

/** New things wait until what is already there has moved out of their way. */
private fun emerged(swap: Float) = (1 - 2 * swap).coerceAtLeast(0f)

private data class Icon(val size: Dp, val padding: Dp, val alignment: Alignment)

private data class GlideElement(
    val key: Any?,
    val icon: Icon? = null,
    val resized: Boolean = false,
) : ModifierNodeElement<GlideNode>() {
    override fun create() = GlideNode(key, icon, resized)
    override fun update(node: GlideNode) = node.update(key, icon, resized)
    override fun InspectorInfo.inspectableProperties() {
        name = "gliding"
        properties["key"] = key
    }
}

private class GlideNode(private var key: Any?, private var icon: Icon?, private var resized: Boolean) :
    Modifier.Node(),
    LayoutModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {

    private var fold: FoldMotion? = null
    private var here: LayoutCoordinates? = null

    /** Where it is at rest on this screen. Observed, because the bars can still move everything after a swap. */
    private var place by mutableStateOf<Offset?>(null)

    override fun onAttach() {
        fold = currentValueOf(LocalFoldMotion)
    }

    override fun onDetach() = forget()

    fun update(key: Any?, icon: Icon?, resized: Boolean) {
        forget()
        this.key = key
        this.icon = icon
        this.resized = resized
        note()
    }

    private fun note() {
        val key = key ?: return
        here?.let { fold?.front?.add(key, it, anchor(it.size)) }
    }

    private fun forget() {
        val key = key ?: return
        here?.let { fold?.front?.remove(key, it) }
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (fold == null) return
        here = coordinates
        place = coordinates.positionInRoot()
        note()
    }

    /** Where it comes from, relative to where it is at rest. Null when it was not on the front screen. */
    private fun origin(fold: FoldMotion): Rect? {
        val place = place ?: return null
        return key?.let { fold.front.find(it, fold.screen) }?.translate(-place)
    }

    /** The part of it that has a place on both screens: all of it, or only the icon. */
    private fun anchor(size: IntSize): Rect {
        val icon = icon ?: return Rect(Offset.Zero, size.toSize())
        return with(requireDensity()) {
            val withPadding = (icon.size + icon.padding * 2).roundToPx()
            val corner = icon.alignment.align(IntSize(withPadding, withPadding), size, requireLayoutDirection())
            Rect(corner.toOffset(), Size(withPadding.toFloat(), withPadding.toFloat())).deflate(icon.padding.toPx())
        }
    }

    private val glide: GraphicsLayerScope.() -> Unit = {
        val fold = fold
        val swap = if (fold?.inner == true) fold.swap else 0f
        if (fold != null && swap > 0f) {
            val origin = origin(fold)
            if (origin == null) {
                alpha = emerged(swap)
            } else {
                val anchor = anchor(size.roundToIntSize())
                translationX = (origin.center.x - anchor.center.x) * swap
                translationY = (origin.center.y - anchor.center.y) * swap
                val scale = 1 + (origin.height / anchor.height - 1) * swap
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(anchor.center.x / size.width, anchor.center.y / size.height)
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val fold = fold
        if (resized && fold?.inner == true && fold.swap > 0f) return measureBetween(measurable, constraints, fold)
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            if (fold == null || resized) placeable.place(0, 0) else placeable.placeWithLayer(0, 0, layerBlock = glide)
        }
    }

    /** Takes the space it has at rest, but fills what is between that and its place on the front screen. */
    private fun MeasureScope.measureBetween(
        measurable: Measurable,
        constraints: Constraints,
        fold: FoldMotion,
    ): MeasureResult {
        val swap = fold.swap
        val before = origin(fold)
        fun between(now: Int, before: Float) = (now + (before - now) * swap).roundToInt().coerceAtLeast(0)
        val width = before?.let { between(constraints.maxWidth, it.width) } ?: constraints.maxWidth
        val fixedHeight = constraints.maxHeight.takeIf { constraints.hasFixedHeight }
        val height = if (before == null) fixedHeight else fixedHeight?.let { between(it, before.height) }
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = width,
                maxWidth = width,
                minHeight = height ?: constraints.minHeight,
                maxHeight = height ?: constraints.maxHeight,
            ),
        )
        return layout(constraints.maxWidth, fixedHeight ?: placeable.height) {
            val origin = origin(fold)
            if (origin == null) {
                placeable.placeWithLayer(0, 0) { alpha = emerged(fold.swap) }
            } else {
                placeable.place((origin.left * swap).roundToInt(), (origin.top * swap).roundToInt())
            }
        }
    }
}
