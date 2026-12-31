package com.stonecode.simplehomescreen.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.UserHandle
import androidx.collection.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun iconCacheKey(componentShortName: String, userSerial: Long): String =
    "$componentShortName@$userSerial"

internal fun isCacheKeyForPackage(key: String, packageName: String, userSerial: Long): Boolean {
    val separator = key.lastIndexOf('@')
    if (separator <= 0) return false
    val keySerial = key.substring(separator + 1).toLongOrNull() ?: return false
    if (userSerial >= 0L && keySerial != userSerial) return false
    val component = key.substring(0, separator)
    return component.substringBefore('/') == packageName
}

internal class VersionedIconMemory<V : Any>(maxEntries: Int) {
    private val lock = Any()
    private var generation = 0L
    private val cache = object : LruCache<String, V>(maxEntries) {
        override fun sizeOf(key: String, value: V): Int = 1
    }

    fun currentGeneration(): Long = synchronized(lock) { generation }

    fun get(key: String): V? = synchronized(lock) { cache.get(key) }

    /** Stores [value] only if no eviction or clear happened since [capturedGeneration]. */
    fun putIfCurrent(key: String, value: V, capturedGeneration: Long): Boolean = synchronized(lock) {
        if (generation != capturedGeneration) return false
        cache.put(key, value)
        true
    }

    fun ensureCapacity(minEntries: Int) = synchronized(lock) {
        if (minEntries > cache.maxSize()) {
            cache.resize(minEntries)
        }
    }

    fun evictPackage(packageName: String, userSerial: Long) = synchronized(lock) {
        generation++
        val keysToRemove = cache.snapshot().keys.filter { key ->
            isCacheKeyForPackage(key, packageName, userSerial)
        }
        keysToRemove.forEach { cache.remove(it) }
    }

    fun clear() = synchronized(lock) {
        generation++
        cache.evictAll()
    }
}

class IconCache(
    private val context: Context,
    maxEntries: Int = DEFAULT_MAX_ENTRIES
) {
    private val packageManager = context.packageManager
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val memory = VersionedIconMemory<Bitmap>(maxEntries)

    /** Lightweight transparent placeholder painted immediately while icons decode in the background. */
    val placeholder: ImageBitmap =
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()

    fun ensureCapacity(minEntries: Int) {
        memory.ensureCapacity(maxOf(DEFAULT_MAX_ENTRIES, minEntries))
    }

    fun peek(component: ComponentName, userSerial: Long): ImageBitmap? =
        memory.get(iconCacheKey(component.flattenToShortString(), userSerial))?.asImageBitmap()

    suspend fun get(
        component: ComponentName,
        user: UserHandle,
        userSerial: Long,
        iconLoader: IconLoader? = null,
    ): ImageBitmap = withContext(Dispatchers.IO) {
        val key = iconCacheKey(component.flattenToShortString(), userSerial)
        memory.get(key)?.let { return@withContext it.asImageBitmap() }
        val capturedGeneration = memory.currentGeneration()

        val bitmap = runCatching {
            val drawable = iconLoader?.load() ?: loadDrawable(component, user)
            drawable.renderBitmap()
        }.recoverCatching {
            packageManager.defaultActivityIcon.renderBitmap()
        }.getOrElse {
            Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        }
        memory.putIfCurrent(key, bitmap, capturedGeneration)
        bitmap.asImageBitmap()
    }

    fun evictPackage(packageName: String, userSerial: Long) {
        memory.evictPackage(packageName, userSerial)
    }

    fun clear() {
        memory.clear()
    }

    private fun loadDrawable(component: ComponentName, user: UserHandle): Drawable {
        val activities = launcherApps?.getActivityList(component.packageName, user).orEmpty()
        val activityInfo = activities.firstOrNull { it.componentName == component }

        return runCatching { activityInfo?.getBadgedIcon(0) }.getOrNull()
            ?: runCatching { packageManager.getActivityIcon(component) }.getOrNull()
            ?: runCatching { packageManager.getApplicationIcon(component.packageName) }.getOrNull()
            ?: packageManager.defaultActivityIcon
    }

    private fun Drawable.renderBitmap(): Bitmap {
        val sizePx = ICON_SIZE_PX
        val raw = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also { bmp ->
            val canvas = Canvas(bmp)
            setBounds(0, 0, sizePx, sizePx)
            draw(canvas)
        }
        // System-masked adaptive icons already fill their standard footprint; skip the pixel scan.
        if (this is AdaptiveIconDrawable) return raw
        return raw.fillToEdges()
    }

    /**
     * Old-style (non-adaptive) icons often arrive with wide transparent margins, so they look
     * smaller than their neighbours. Crop to the visible pixels and scale them back up to the
     * same footprint as an adaptive icon. Icons that already fill the canvas are left alone.
     */
    private fun Bitmap.fillToEdges(): Bitmap {
        val pixels = IntArray(width * height)
        getPixels(pixels, 0, width, 0, 0, width, height)
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height step SCAN_STRIDE) {
            val rowOffset = y * width
            for (x in 0 until width step SCAN_STRIDE) {
                if (pixels[rowOffset + x] ushr 24 > VISIBLE_ALPHA) {
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    if (y > bottom) bottom = y
                }
            }
        }
        if (right < 0) return this
        val content = Rect(
            maxOf(0, left - (SCAN_STRIDE - 1)),
            maxOf(0, top - (SCAN_STRIDE - 1)),
            minOf(width, right + SCAN_STRIDE),
            minOf(height, bottom + SCAN_STRIDE),
        )
        val longest = maxOf(content.width(), content.height())
        if (longest >= width * FILLED_SHARE) return this

        val target = width * TARGET_SHARE
        val scale = target / longest
        val drawnWidth = content.width() * scale
        val drawnHeight = content.height() * scale
        val destination = RectF(
            (width - drawnWidth) / 2f,
            (height - drawnHeight) / 2f,
            (width + drawnWidth) / 2f,
            (height + drawnHeight) / 2f,
        )
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { scaled ->
            Canvas(scaled).drawBitmap(this, content, destination, Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }

    private companion object {
        const val DEFAULT_MAX_ENTRIES = 256
        const val ICON_SIZE_PX = 160
        const val SCAN_STRIDE = 2
        const val VISIBLE_ALPHA = 24
        /** Icons whose visible part spans at least this share of the canvas count as full size. */
        const val FILLED_SHARE = 0.86f
        /** Footprint of a system-masked adaptive icon, which legacy icons are scaled to match. */
        const val TARGET_SHARE = 0.92f
    }
}
