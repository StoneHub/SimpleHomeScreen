package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.CategoryId

/** Opens "Move to category" for an app. Null where apps can't be moved, such as previews. */
internal val LocalMoveToCategory = compositionLocalOf<((AppId) -> Unit)?> { null }

/**
 * Picks the category for one app: back to the automatic choice, any existing category, or a
 * new one named here. [onPick] gets null for automatic.
 */
@Composable
internal fun MoveToCategoryDialog(
    appLabel: String,
    categories: List<AppCategory>,
    choice: CategoryChoice,
    onPick: (CategoryId?) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by remember { mutableStateOf(false) }
    if (naming) {
        CategoryNameDialog(
            title = stringResource(R.string.category_new_title),
            initial = "",
            confirmLabel = stringResource(R.string.category_create),
            onDismiss = { naming = false },
            onSave = onCreate,
        )
        return
    }
    val automaticName = categories.firstOrNull { it.id == choice.automatic }?.displayName.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appLabel) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).selectableGroup()) {
                CategoryOption(
                    label = stringResource(R.string.category_automatic, automaticName),
                    selected = !choice.chosen,
                    onClick = { onPick(null) },
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                categories.forEach { category ->
                    CategoryOption(
                        label = category.displayName,
                        selected = choice.chosen && category.id == choice.current,
                        icon = { Icon(categoryIcon(category.id), contentDescription = null) },
                        onClick = { onPick(category.id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { naming = true }) { Text(stringResource(R.string.category_new)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun CategoryOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        if (icon != null) {
            Row(Modifier.padding(start = 12.dp)) { icon() }
        }
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Asks for a category name, for a new category or a rename. */
@Composable
internal fun CategoryNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val save = { if (text.text.isNotBlank()) onSave(text.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.category_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = save, enabled = text.text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
internal fun DeleteCategoryDialog(
    name: String,
    hasWidgets: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_delete)) },
        text = {
            Column {
                Text(stringResource(R.string.category_delete_confirm, name))
                if (hasWidgets) {
                    Text(stringResource(R.string.category_delete_widgets), Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}
