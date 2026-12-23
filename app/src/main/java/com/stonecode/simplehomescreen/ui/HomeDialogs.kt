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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.widgets.WidgetController

/** The dialogs that open from the menus of the home screen. */
internal sealed interface HomeDialog {
    data class MoveApp(val app: AppTile) : HomeDialog
    data class RenamePage(val page: Int) : HomeDialog
    data class RenameCategory(val category: AppCategory) : HomeDialog
    data class DeleteCategory(val category: AppCategory) : HomeDialog
}

@Composable
internal fun HomeDialogs(
    dialog: HomeDialog?,
    viewModel: HomeViewModel,
    widgets: WidgetController,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val workspace = viewModel.state.value.workspace

    fun closeWith(result: EditResult) {
        onClose()
        context.report(result)
    }

    when (dialog) {
        null -> Unit

        is HomeDialog.MoveApp -> {
            val appId = dialog.app.appId
            // An app uninstalled while its menu was open has nothing left to move.
            val choice = viewModel.categoryChoice(appId) ?: return
            MoveToCategoryDialog(
                appLabel = dialog.app.label,
                categories = workspace.categories(),
                choice = choice,
                onPick = { closeWith(viewModel.moveAppToCategory(appId, it)) },
                onCreate = { name ->
                    val created = viewModel.createCategory(name)
                    closeWith(if (created == null) EditResult.FAILED else viewModel.moveAppToCategory(appId, created))
                },
                onDismiss = onClose,
            )
        }

        is HomeDialog.RenamePage -> NameDialog(
            title = stringResource(R.string.dashboard_rename_page),
            label = stringResource(R.string.dashboard_page_name),
            hint = stringResource(R.string.dashboard_page_name_hint),
            initial = workspace.dashboardPageNames[dialog.page].orEmpty(),
            confirmLabel = stringResource(R.string.save),
            allowEmpty = true,
            onDismiss = onClose,
            onSave = { closeWith(viewModel.renameDashboardPage(dialog.page, it)) },
        )

        is HomeDialog.RenameCategory -> NameDialog(
            title = stringResource(R.string.category_rename),
            label = stringResource(R.string.category_name),
            initial = dialog.category.displayName,
            confirmLabel = stringResource(R.string.save),
            onDismiss = onClose,
            onSave = { closeWith(viewModel.renameCategory(dialog.category.id, it)) },
        )

        is HomeDialog.DeleteCategory -> DeleteCategoryDialog(
            name = dialog.category.displayName,
            hasWidgets = workspace.categoryWidgets.any { it.categoryId == dialog.category.id.value },
            onDismiss = onClose,
            onDelete = {
                val widgetIds = viewModel.deleteCategory(dialog.category.id)
                widgetIds?.forEach(widgets::deleteId)
                closeWith(if (widgetIds == null) EditResult.FAILED else EditResult.SAVED)
            },
        )
    }
}

/** Shown once, the first time the launcher runs. */
@Composable
internal fun OnboardingDialog(onUseAsHome: () -> Unit, onKeepPreviewing: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.onboarding_title)) },
        text = { Text(stringResource(R.string.onboarding_message)) },
        confirmButton = {
            TextButton(onClick = onUseAsHome) { Text(stringResource(R.string.onboarding_use_launcher)) }
        },
        dismissButton = {
            TextButton(onClick = onKeepPreviewing) { Text(stringResource(R.string.onboarding_preview)) }
        },
    )
}

/**
 * Picks the category for one app: back to the automatic choice, any existing category, or a
 * new one named here. [onPick] gets null for automatic.
 */
@Composable
private fun MoveToCategoryDialog(
    appLabel: String,
    categories: List<AppCategory>,
    choice: CategoryChoice,
    onPick: (CategoryId?) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var naming by remember { mutableStateOf(false) }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.category_new_title),
            label = stringResource(R.string.category_name),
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

/** Asks for the name of a category or a page. */
@Composable
private fun NameDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    hint: String? = null,
    allowEmpty: Boolean = false,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val canSave = allowEmpty || text.text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                supportingText = hint?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(text.text) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.text) }, enabled = canSave) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun DeleteCategoryDialog(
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
