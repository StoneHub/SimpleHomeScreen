package com.stonecode.simplehomescreen.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.stonecode.simplehomescreen.ui.theme.SimpleHomeTheme
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.Role
import com.stonecode.simplehomescreen.storage.NavigationLayout
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.BuildConfig
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.DefaultCategories
import com.stonecode.simplehomescreen.storage.PreferencesStore
import com.stonecode.simplehomescreen.storage.WorkspaceLoadResult
import com.stonecode.simplehomescreen.storage.WorkspaceStore

class SettingsActivity : ComponentActivity() {
    private val defaultLauncher = DefaultLauncherRequest(this)

    private val preferencesStore by lazy { PreferencesStore(this) }

    override fun onDestroy() {
        preferencesStore.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SimpleHomeTheme {
                SettingsScreen(
                    preferencesStore = preferencesStore,
                    onSetAsDefaultLauncher = { requestDefaultLauncher() },
                    onOpenAppInfo = { openAppInfo() },
                    onNavigateBack = { finish() }
                )
            }
        }
    }

    private fun requestDefaultLauncher() = defaultLauncher.request()

    private fun openAppInfo() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferencesStore: PreferencesStore,
    onSetAsDefaultLauncher: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            // Appearance Section
            SettingsSection(title = stringResource(R.string.settings_appearance_section)) {
                NavigationLayoutOptions(preferencesStore)
                StripVisibleTabsSlider(preferencesStore)
                // Grid columns slider
                GridColumnsSlider(preferencesStore)
            }

            HorizontalDivider()

            // Category visibility
            SettingsSection(title = stringResource(R.string.settings_categories_section)) {
                CategoryVisibilityToggles(preferencesStore)
            }

            HorizontalDivider()

            // Launcher Settings Section
            SettingsSection(title = stringResource(R.string.settings_launcher_section)) {
                SettingsItem(
                    title = stringResource(R.string.settings_set_default_launcher),
                    subtitle = stringResource(R.string.settings_set_default_launcher_desc),
                    onClick = onSetAsDefaultLauncher
                )
            }

            HorizontalDivider()

            // About Section
            SettingsSection(title = stringResource(R.string.settings_about_section)) {
                SettingsItem(
                    title = stringResource(R.string.settings_app_info),
                    subtitle = stringResource(R.string.settings_app_info_desc),
                    onClick = onOpenAppInfo
                )

                SettingsItem(
                    title = stringResource(R.string.settings_version),
                    subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    onClick = null
                )
            }
        }
    }
}

@Composable
private fun NavigationLayoutOptions(preferencesStore: PreferencesStore) {
    val preferences by preferencesStore.preferences.collectAsState()
    Column(Modifier.selectableGroup().padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.settings_navigation_layout))
        NavigationLayout.entries.forEach { layout ->
            val selected = layout == preferences.navigationLayout
            val label = when (layout) {
                NavigationLayout.MINIMAL -> R.string.settings_layout_minimal
                NavigationLayout.CATEGORY_STRIP -> R.string.settings_layout_category_strip
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                    selected = selected,
                    role = Role.RadioButton,
                    onClick = { preferencesStore.navigationLayout = layout },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                Text(stringResource(label), Modifier.padding(start = 12.dp))
            }
        }
    }
}

@Composable
private fun StripVisibleTabsSlider(preferencesStore: PreferencesStore) {
    var sliderValue by remember { mutableFloatStateOf(preferencesStore.stripVisibleTabs.toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_strip_tabs),
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_strip_tabs_count, sliderValue.toInt()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                preferencesStore.stripVisibleTabs = sliderValue.toInt()
            },
            valueRange = PreferencesStore.MIN_STRIP_VISIBLE_TABS.toFloat()..PreferencesStore.MAX_STRIP_VISIBLE_TABS.toFloat(),
            steps = PreferencesStore.MAX_STRIP_VISIBLE_TABS - PreferencesStore.MIN_STRIP_VISIBLE_TABS - 1
        )
    }
}

@Composable
private fun GridColumnsSlider(preferencesStore: PreferencesStore) {
    var sliderValue by remember { mutableFloatStateOf(preferencesStore.gridColumns.toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.settings_grid_columns),
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${sliderValue.toInt()} columns",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = {
                preferencesStore.gridColumns = sliderValue.toInt()
            },
            valueRange = PreferencesStore.MIN_GRID_COLUMNS.toFloat()..PreferencesStore.MAX_GRID_COLUMNS.toFloat(),
            steps = PreferencesStore.MAX_GRID_COLUMNS - PreferencesStore.MIN_GRID_COLUMNS - 1
        )
    }
}

@Composable
private fun CategoryVisibilityToggles(preferencesStore: PreferencesStore) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        // Settings only reads the workspace, for the names of the user's own categories.
        val categories = remember {
            (WorkspaceStore(context).loadWorkspace() as? WorkspaceLoadResult.Loaded)?.workspace?.categories()
                ?: DefaultCategories.all
        }
        categories.forEach { category ->
            var checked by remember { mutableStateOf(preferencesStore.isCategoryVisible(category.id)) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = category.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = checked,
                    onCheckedChange = { value ->
                        checked = value
                        preferencesStore.setCategoryVisible(category.id, value)
                    }
                )
            }
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        content()
    }
}

@Composable
fun SettingsItem(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
