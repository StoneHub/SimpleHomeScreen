package com.stonecode.simplehomescreen.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stonecode.simplehomescreen.R
import com.stonecode.simplehomescreen.domain.HOME_ROW_APPS
import com.stonecode.simplehomescreen.domain.HomeList

private val IconSizeInRow = 48.dp
private val IconSizeByName = 40.dp
private val LinePadding = 12.dp

/** The panel needs this much height to give each app its own line, and looks empty with more than the maximum. */
internal val NamedListMinHeight = 48.dp * (2 * HOME_ROW_APPS) + 32.dp * 2 + 16.dp
internal val NamedListMaxHeight = 72.dp * (2 * HOME_ROW_APPS) + 32.dp * 2 + 16.dp

/**
 * The self-organizing list: the apps the user is likely to want now, and the ones used last.
 *
 * Every app has a fixed place and places can be empty, so the panel is the same size whatever is
 * in it and nothing around it moves when the apps change.
 */
@Composable
internal fun HomeListPanel(
    list: HomeList<AppTile>,
    loading: Boolean,
    needsUsageAccess: Boolean,
    appMenu: (AppTile) -> List<MenuAction>,
    onAllowUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    /** Gives each app a line with its full name, filling the height, instead of two rows of icons. */
    named: Boolean = false,
) {
    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
        LocalWallpaperShadow provides null,
    ) {
        Box(modifier) {
            // Apart from the apps, so that they can glide in from outside the panel.
            Box(Modifier.matchParentSize().glidingBounds("list").solidGlass(RoundedCornerShape(28.dp)))
            Column(Modifier.padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Title(R.string.home_list_likely, Modifier.weight(1f))
                    // Launches from the home screen are known without access, so there can be guesses.
                    if (needsUsageAccess && list.likely.isNotEmpty()) UsageAccessLink(onAllowUsageAccess)
                }
                Apps(list.likely, named, appMenu) {
                    when {
                        needsUsageAccess -> UsageAccessPrompt(onAllowUsageAccess)
                        !loading -> EmptyNote()
                    }
                }
                Title(R.string.home_list_recent)
                Apps(list.recent, named, appMenu) {
                    if (!loading) EmptyNote()
                }
            }
        }
    }
}

@Composable
private fun Title(@StringRes title: Int, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { heading() }
            .wrapContentWidth(Alignment.Start)
            .gliding(title),
    )
}

@Composable
private fun ColumnScope.Apps(
    apps: List<AppTile>,
    named: Boolean,
    appMenu: (AppTile) -> List<MenuAction>,
    /** Fills the places of the apps while there are none. */
    note: @Composable () -> Unit,
) {
    Box(
        modifier = if (named) Modifier.weight(1f) else Modifier,
        contentAlignment = Alignment.Center,
    ) {
        if (named) {
            Column {
                repeat(HOME_ROW_APPS) { place ->
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        apps.getOrNull(place)?.let { AppLine(it, appMenu) }
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(HOME_ROW_APPS) { place ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val app = apps.getOrNull(place)
                        if (app != null) {
                            val glide = Modifier.glidingByIcon(app.inList, IconSizeInRow, AppCellPadding, Alignment.TopCenter)
                            AppCell(app, appMenu, IconSizeInRow, glide)
                        } else {
                            IconWithLabel("", Modifier.clearAndSetSemantics {}) { Spacer(Modifier.size(IconSizeInRow)) }
                        }
                    }
                }
            }
        }
        if (apps.isEmpty()) note()
    }
}

/** An app as a line: its icon, then its name. */
@Composable
private fun AppLine(app: AppTile, menu: (AppTile) -> List<MenuAction>) {
    val glide = Modifier.glidingByIcon(app.inList, IconSizeByName, LinePadding, Alignment.CenterStart)
    AppButton(app, menu, glide.fillMaxSize().clip(AppCellShape)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LinePadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(IconSizeByName))
            Text(
                text = app.label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.emerging(),
            )
        }
    }
}

/** The same app can be a pin as well, and that glides on its own. */
private val AppTile.inList: String get() = "list:$key"

@Composable
private fun UsageAccessPrompt(onAllow: () -> Unit) {
    Row(
        modifier = Modifier.emerging().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.usage_access_prompt),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(onClick = onAllow) { Text(stringResource(R.string.usage_access_allow)) }
    }
}

/** The same question for when apps have taken its place. As high as the title it stands next to. */
@Composable
private fun UsageAccessLink(onAllow: () -> Unit) {
    Text(
        text = stringResource(R.string.usage_access_link),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .emerging()
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onAllow)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun EmptyNote() {
    Text(
        text = stringResource(R.string.home_list_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.emerging().padding(horizontal = 12.dp),
    )
}
