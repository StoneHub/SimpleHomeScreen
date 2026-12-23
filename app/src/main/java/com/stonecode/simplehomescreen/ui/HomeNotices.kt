package com.stonecode.simplehomescreen.ui

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R

/** Says so when the installed apps or the saved dashboard could not be read, for as long as that is the case. */
@Composable
internal fun HomeNotices(loadError: String?, workspaceError: String?) {
    if (loadError != null) Notice(R.string.apps_load_failed, loadError)
    if (workspaceError != null) Notice(R.string.workspace_recovery_required, workspaceError)
}

@Composable
private fun Notice(@StringRes title: Int, details: String) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(details, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Says why a change the user made did not happen. */
internal fun Context.report(result: EditResult) = when (result) {
    EditResult.SAVED -> Unit
    EditResult.DOCK_FULL -> showMessage(R.string.dock_full)
    EditResult.FAILED -> showMessage(R.string.workspace_recovery_required)
}

internal fun Context.showMessage(@StringRes message: Int) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
