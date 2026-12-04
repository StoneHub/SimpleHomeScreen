package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Frosted-glass tokens shared by the category strip and long-press menus. */
internal object Glass {
    @Composable
    fun fill(): Brush = if (isSystemInDarkTheme()) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.07f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.52f), Color.White.copy(alpha = 0.30f)))
    }

    /** Solid approximation of [fill] for components that only accept a color. */
    @Composable
    fun menuColor(): Color = if (isSystemInDarkTheme()) {
        Color(0xFF1E1F24).copy(alpha = 0.86f)
    } else {
        Color(0xFFF8F8FB).copy(alpha = 0.86f)
    }

    @Composable
    fun edge(): BorderStroke = BorderStroke(
        1.dp,
        Brush.verticalGradient(
            if (isSystemInDarkTheme()) {
                listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f))
            } else {
                listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.35f))
            },
        ),
    )

    /** Selected-item tint that reads on glass without turning opaque. */
    @Composable
    fun highlight(): Color = if (isSystemInDarkTheme()) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.White.copy(alpha = 0.70f)
    }

    val MenuShape = RoundedCornerShape(20.dp)
}

@Composable
internal fun Modifier.glass(shape: Shape): Modifier {
    val edge = Glass.edge()
    return clip(shape).background(Glass.fill(), shape).border(edge, shape)
}

@Composable
internal fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = Glass.MenuShape,
        containerColor = Glass.menuColor(),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = Glass.edge(),
        content = content,
    )
}
