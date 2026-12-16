package com.stonecode.simplehomescreen.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.storage.IconSize

/** Icon size for the page being drawn; each page chooses its own. */
internal val LocalIconSize = compositionLocalOf { IconSize.MEDIUM }

internal val IconSize.iconDp: Dp
    get() = when (this) {
        IconSize.EXTRA_SMALL -> 38.dp
        IconSize.SMALL -> 44.dp
        IconSize.MEDIUM -> 54.dp
        IconSize.LARGE -> 64.dp
        IconSize.EXTRA_LARGE -> 74.dp
    }

/** Pages fit more columns with smaller icons and fewer with larger ones. */
internal fun IconSize.columns(base: Int): Int = when (this) {
    IconSize.EXTRA_SMALL -> base + 2
    IconSize.SMALL -> base + 1
    IconSize.MEDIUM -> base
    IconSize.LARGE -> base - 1
    IconSize.EXTRA_LARGE -> base - 2
}.coerceIn(3, 9)

private val IconSize.label: Int
    get() = when (this) {
        IconSize.EXTRA_SMALL -> R.string.icon_size_extra_small
        IconSize.SMALL -> R.string.icon_size_small
        IconSize.MEDIUM -> R.string.icon_size_medium
        IconSize.LARGE -> R.string.icon_size_large
        IconSize.EXTRA_LARGE -> R.string.icon_size_extra_large
    }

/** Long-press menu entries that set this page's icon size. */
@Composable
internal fun IconSizeMenuItems(current: IconSize, onSelect: (IconSize) -> Unit) {
    HorizontalDivider()
    IconSize.entries.forEach { size ->
        DropdownMenuItem(
            text = { Text(stringResource(size.label)) },
            trailingIcon = if (size == current) {
                { Icon(Icons.Default.Check, contentDescription = null) }
            } else {
                null
            },
            onClick = { onSelect(size) },
        )
    }
}

internal fun dashboardPageKey(page: Int) = "dashboard:$page"
internal fun categoryPageKey(category: String) = "category:$category"
