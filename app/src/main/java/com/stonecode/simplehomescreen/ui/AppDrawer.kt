package com.stonecode.simplehomescreen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.AppSearch

internal enum class DrawerMode {
    CLOSED,

    /** Opened with the All Apps button, to look through every app. */
    BROWSE,

    /** Opened with a swipe, to type a name: the keyboard comes up with it. */
    SEARCH,
}

/** Whether the app drawer is open, and how it was opened. */
@Stable
internal class DrawerState(mode: DrawerMode = DrawerMode.CLOSED, openings: Int = 0) {
    var mode by mutableStateOf(mode)
        private set

    /**
     * How often the drawer was opened. What its content remembers belongs to one opening: Android
     * saves the typed text when the user leaves for another app, and gives it back when the phone
     * is unfolded there, long after the drawer closed.
     */
    var openings by mutableIntStateOf(openings)
        private set

    val isOpen: Boolean get() = mode != DrawerMode.CLOSED

    fun open(mode: DrawerMode) {
        openings++
        this.mode = mode
    }

    fun close() {
        mode = DrawerMode.CLOSED
    }

    companion object {
        /** The mode is saved as a number, because class names can change with an update of the app. */
        val Saver = listSaver<DrawerState, Int>(
            save = { listOf(it.mode.ordinal, it.openings) },
            restore = { (mode, openings) -> DrawerState(DrawerMode.entries[mode], openings) },
        )
    }
}

private val IconSizeInDrawer = 52.dp
private val DrawerCellWidth = 84.dp
private val GridPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
private const val MAX_SUGGESTION_ROWS = 2

/**
 * Every installed app, and the search through them.
 *
 * The search field is at the bottom and rides on top of the keyboard. Results fill up from the
 * field, best match first, so the app the user is typing for is never behind the keyboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppDrawer(
    state: DrawerState,
    /** A to Z. */
    apps: List<AppTile>,
    suggestions: List<AppTile>,
    timesOpened: (AppTile) -> Int,
    appMenu: (AppTile) -> List<MenuAction>,
    moreMenu: () -> List<MenuAction>,
    onOpenSettings: () -> Unit,
) {
    SlideUpSheet(
        open = state.isOpen,
        onClose = state::close,
        title = stringResource(R.string.drawer_all_apps),
        contentKey = state.openings,
    ) {
        var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
        val search = remember(apps) { lazy { AppSearch(apps, AppTile::label, timesOpened) } }
        val results = remember(search, query.text) {
            if (query.text.isBlank()) null else search.value.find(query.text)
        }

        BoxWithConstraints {
            val columns = (maxWidth / DrawerCellWidth).toInt().coerceIn(4, 7)
            // Where the keyboard is going rather than where it is, so the layout changes only once.
            val keyboardHeight = with(LocalDensity.current) { WindowInsets.imeAnimationTarget.getBottom(this).toDp() }
            // A phone on its side has room for one row above the keyboard, so the field shares it.
            val oneRow = keyboardHeight > 0.dp && maxHeight - keyboardHeight < 300.dp
            Column(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.ime.union(WindowInsets.navigationBars).only(WindowInsetsSides.Bottom),
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!oneRow) {
                    Handle()
                    if (results == null) Header(moreMenu, onOpenSettings)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        when {
                            results == null -> AllApps(apps, suggestions.inFullRows(columns), columns, appMenu)
                            results.isEmpty() -> NothingFound()
                            else -> SearchResults(results, columns, appMenu)
                        }
                    }
                }
                Row(
                    modifier = if (oneRow) Modifier.weight(1f) else Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchField(
                        query = query,
                        onQueryChange = { query = it },
                        resultCount = results?.size,
                        onSearch = { results?.firstOrNull()?.launch?.invoke() },
                        mode = state.mode,
                        modifier = Modifier.weight(2f),
                    )
                    if (oneRow) {
                        Box(Modifier.weight(3f)) {
                            when {
                                results == null -> AppRow(suggestions + apps, appMenu)
                                results.isEmpty() -> NothingFound()
                                else -> AppRow(results, appMenu, highlightFirst = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** As many as fill whole rows, so that no row has a gap unless there is only one. */
private fun List<AppTile>.inFullRows(columns: Int): List<AppTile> =
    take(columns * (size / columns).coerceIn(1, MAX_SUGGESTION_ROWS))

@Composable
private fun Handle() {
    Box(
        Modifier
            .padding(vertical = 10.dp)
            .size(width = 36.dp, height = 4.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
    )
}

@Composable
private fun Header(moreMenu: () -> List<MenuAction>, onOpenSettings: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.drawer_all_apps),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.dashboard_actions))
            }
            ActionMenu(expanded = menuOpen, actions = moreMenu, onDismiss = { menuOpen = false })
        }
    }
}

@Composable
private fun AllApps(
    apps: List<AppTile>,
    suggestions: List<AppTile>,
    columns: Int,
    appMenu: (AppTile) -> List<MenuAction>,
) {
    val grid = rememberLazyGridState()
    val keyboard = LocalSoftwareKeyboardController.current
    // Scrolling means looking rather than typing, so the keyboard makes room for more apps.
    LaunchedEffect(grid) {
        snapshotFlow { grid.isScrollInProgress }.collect { scrolling -> if (scrolling) keyboard?.hide() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = grid,
        modifier = Modifier.fillMaxSize(),
        contentPadding = GridPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (suggestions.isNotEmpty()) {
            item(key = "suggestions", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.drawer_suggestions),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp).semantics { heading() },
                )
            }
            items(suggestions, key = { "suggestion:${it.key}" }) { DrawerApp(it, appMenu) }
            item(key = "divider", span = { GridItemSpan(maxLineSpan) }) {
                HorizontalDivider(Modifier.padding(horizontal = 12.dp))
            }
        }
        items(apps, key = { it.key }) { DrawerApp(it, appMenu) }
    }
}

@Composable
private fun SearchResults(results: List<AppTile>, columns: Int, appMenu: (AppTile) -> List<MenuAction>) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        // With every letter the best match may be another app, and it has to be in view.
        state = remember(results) { LazyGridState() },
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = GridPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        itemsIndexed(results) { index, app -> DrawerApp(app, appMenu, highlighted = index == 0) }
    }
}

/** Apps side by side next to the search field. */
@Composable
private fun AppRow(apps: List<AppTile>, appMenu: (AppTile) -> List<MenuAction>, highlightFirst: Boolean = false) {
    LazyRow(state = remember(apps) { LazyListState() }, contentPadding = PaddingValues(end = 12.dp)) {
        itemsIndexed(apps) { index, app ->
            Box(Modifier.width(DrawerCellWidth)) {
                DrawerApp(app, appMenu, highlighted = highlightFirst && index == 0)
            }
        }
    }
}

@Composable
private fun NothingFound() {
    Text(
        text = stringResource(R.string.search_no_results),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
    )
}

@Composable
private fun DrawerApp(app: AppTile, menu: (AppTile) -> List<MenuAction>, highlighted: Boolean = false) {
    val highlight = Modifier
        .background(MaterialTheme.colorScheme.surfaceContainerHighest, AppCellShape)
        .semantics { selected = true }
    Box(contentAlignment = Alignment.Center) {
        AppCell(app, menu, IconSizeInDrawer, if (highlighted) highlight else Modifier)
    }
}

@Composable
private fun SearchField(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    /** Null when there is nothing to search for. */
    resultCount: Int?,
    onSearch: () -> Unit,
    mode: DrawerMode,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(mode) {
        when (mode) {
            DrawerMode.SEARCH -> focus.requestFocus()
            DrawerMode.BROWSE -> Unit
            DrawerMode.CLOSED -> focusManager.clearFocus()
        }
    }
    val colors = MaterialTheme.colorScheme
    val found = resultCount?.let { pluralStringResource(R.plurals.search_results, it, it) }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.text.isNotEmpty()) {
                IconButton(onClick = { onQueryChange(TextFieldValue()) }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            focusedBorderColor = colors.outline,
            unfocusedBorderColor = colors.outlineVariant,
        ),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .focusRequester(focus)
            .semantics { if (found != null) stateDescription = found },
    )
}
