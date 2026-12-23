package com.stonecode.simplehomescreen.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.round

/** One entry of a menu. */
internal class MenuAction(
    @param:StringRes val label: Int,
    /** Goes where the label has a placeholder. */
    val labelArgument: String = "",
    val enabled: Boolean = true,
    val checked: Boolean = false,
    /** Draws a line above this entry. */
    val startsGroup: Boolean = false,
    val onClick: () -> Unit,
)

/** A menu of [actions], which are worked out when it opens. */
@Composable
internal fun ActionMenu(
    expanded: Boolean,
    actions: () -> List<MenuAction>,
    onDismiss: () -> Unit,
) {
    GlassDropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        // Kept while the menu is on screen, so its labels don't change as it fades out.
        val entries = remember { actions() }
        entries.forEach { action ->
            if (action.startsGroup) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(action.label, action.labelArgument)) },
                trailingIcon = if (action.checked) {
                    { Icon(Icons.Default.Check, contentDescription = null) }
                } else {
                    null
                },
                enabled = action.enabled,
                onClick = {
                    onDismiss()
                    action.onClick()
                },
            )
        }
    }
}

/**
 * Opens a menu where the user long-presses empty space in [content]. Apps and widgets keep the
 * touches that land on them, so those never get here.
 */
@Composable
internal fun EmptySpaceMenu(
    actions: () -> List<MenuAction>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var pressedAt by remember { mutableStateOf<Offset?>(null) }
    Box(
        modifier.pointerInput(enabled) {
            if (enabled) {
                detectTapGestures(
                    onLongPress = { position ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        pressedAt = position
                    },
                )
            }
        },
    ) {
        content()
        pressedAt?.let { position ->
            Box(Modifier.absoluteOffset { position.round() }) {
                ActionMenu(expanded = true, actions = actions, onDismiss = { pressedAt = null })
            }
        }
    }
}
