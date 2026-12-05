package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.GridSize
import com.stonecode.simplehomescreen.domain.PlacementFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DashboardWorkspaceTest {
    @get:Rule val folder = TemporaryFolder()

    private val app = AppId("example.notes/.MainActivity", 0)
    private val workApp = app.copy(userSerial = 12)
    private val dashboard = DashboardWorkspace(GridSize(3, 4))

    @Test
    fun pinUsesFirstFreeCellAndKeepsProfileIdentity() {
        val original = widget(1, column = 0, row = 0)
        val pinned = success(dashboard.pin(listOf(original), app))
        val withWork = success(dashboard.pin(pinned, workApp))

        assertEquals(original, withWork.first())
        assertEquals(GridPosition(0, 2, 0), withWork[1].position)
        assertEquals(GridPosition(0, 2, 1), withWork[2].position)
        assertEquals(GridSpan(1, 1), withWork[2].span)
        assertEquals(workApp.toStoredAppId(), (withWork[2] as DashboardItem.AppShortcut).appId)
        assertEquals(DashboardChange.Rejected(PlacementFailure.DUPLICATE_ID), dashboard.pin(withWork, workApp))
    }

    @Test
    fun pinFillsTheVisibleRowsOfEveryPageBeforeTheRowsBelow() {
        // Two columns, four saved rows, two of them on screen.
        val board = DashboardWorkspace(GridSize(2, 4), fillRows = 2)
        val secondPage = DashboardItem.AppShortcut(
            id = "page-two", appId = StoredAppId("example.page2/.Main", 0), position = GridPosition(1, 0, 0),
        )
        var items: List<DashboardItem> = listOf(secondPage)
        repeat(7) { index -> items = success(board.pin(items, AppId("example.app$index/.Main", 0))) }

        val placed = items.drop(1).map { it.position }
        assertEquals(
            listOf(
                GridPosition(0, 0, 0), GridPosition(0, 1, 0), GridPosition(0, 0, 1), GridPosition(0, 1, 1),
                GridPosition(1, 1, 0), GridPosition(1, 0, 1), GridPosition(1, 1, 1),
            ),
            placed,
        )
        val overflow = success(board.pin(items, AppId("example.overflow/.Main", 0)))
        assertEquals(GridPosition(0, 0, 2), overflow.last().position)
    }

    @Test
    fun moveToAnotherPagePrefersAVisibleRow() {
        val board = DashboardWorkspace(GridSize(2, 4), fillRows = 2)
        val blockers = listOf(
            DashboardItem.AppShortcut("b1", StoredAppId("example.b1/.Main", 0), GridPosition(1, 0, 0)),
            DashboardItem.AppShortcut("b2", StoredAppId("example.b2/.Main", 0), GridPosition(1, 1, 0)),
        )
        // Moving from row 3 lands on row 1 of the next page, not on row 3 below the screen.
        val mover = DashboardItem.AppShortcut("m", StoredAppId("example.m/.Main", 0), GridPosition(0, 1, 3))
        val moved = success(board.edit(blockers + mover, "m", DashboardEdit.MoveToPage(1)))

        assertEquals(GridPosition(1, 0, 1), moved.last().position)
    }

    @Test
    fun pinRejectsAFullGrid() {
        val oneCellDashboard = DashboardWorkspace(GridSize(1, 1))
        val full = success(oneCellDashboard.pin(emptyList(), app))

        assertEquals(DashboardChange.Rejected(PlacementFailure.NO_SPACE), oneCellDashboard.pin(full, workApp))
    }

    @Test
    fun removeFreesTheCellWithoutMovingOtherItems() {
        val first = success(dashboard.pin(emptyList(), app))
        val two = success(dashboard.pin(first, workApp))
        val removed = success(dashboard.remove(two, first.single().id))

        assertEquals(listOf(two[1]), removed)
        val pinnedAgain = success(dashboard.pin(removed, app))
        assertEquals(GridPosition(0, 0, 0), pinnedAgain.last().position)
    }

    @Test
    fun placementMappingRoundTripsShortcutsAndLegacyWidgets() {
        val shortcut = DashboardItem.AppShortcut(
            id = "work-app",
            appId = workApp.toStoredAppId(),
            position = GridPosition(0, 1, 3),
            span = GridSpan(2, 1),
        )
        val items = listOf(shortcut, widget(1, 0, 0), widget(2, 0, 2).copy(provider = null))

        assertEquals(items, items.map { it.toPlacement().toStored() })
    }

    @Test
    fun repairKeepsValidCellsAndRelocatesInvalidAndOverlappingItemsOnce() {
        val invalid = widget(1, column = 0, row = 0).copy(
            position = GridPosition(3, 5, 7),
            span = GridSpan(12, 1),
        )
        val kept = widget(2, column = 0, row = 0)
        val overlapping = widget(3, column = 1, row = 0).copy(span = GridSpan(1, 2))
        val store = WorkspaceFileStore(folder.newFile())
        val workspace = Workspace(dashboardItems = listOf(invalid, kept, overlapping))
        assertEquals(WorkspaceSaveResult.Saved, store.save(workspace))
        val loaded = (store.load() as WorkspaceLoadResult.Loaded).workspace
        val repaired = dashboard.repair(loaded.dashboardItems)

        assertEquals(kept, repaired[1])
        assertEquals(invalid.copy(position = GridPosition(0, 0, 2), span = GridSpan(3, 1)), repaired[0])
        assertEquals(overlapping.copy(position = GridPosition(0, 2, 0)), repaired[2])
        assertEquals(repaired, dashboard.repair(repaired))
    }

    @Test
    fun overflowStaysSavedAndRemovableWithoutPromotingItWhenSpaceFrees() {
        val oneCellDashboard = DashboardWorkspace(GridSize(1, 1))
        val first = success(oneCellDashboard.pin(emptyList(), app)).single()
        val overflow = widget(1, column = 0, row = 8)
        val repaired = oneCellDashboard.repair(listOf(first, overflow))
        val store = WorkspaceFileStore(folder.newFile())
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = repaired)))

        val restored = (store.load() as WorkspaceLoadResult.Loaded).workspace.dashboardItems
        assertEquals(listOf(first, overflow.copy(unplaced = true)), restored)
        val removed = success(oneCellDashboard.remove(restored, first.id))
        assertTrue(oneCellDashboard.displayItems(oneCellDashboard.repair(removed)).first.isEmpty())
        assertTrue(success(oneCellDashboard.remove(removed, overflow.id)).isEmpty())
        val repinned = success(oneCellDashboard.pin(removed, workApp))
        assertEquals(repinned, oneCellDashboard.repair(repinned))
    }

    @Test
    fun shortcutRemainsStoredWithoutAnInstalledAppToResolveIt() {
        val store = WorkspaceFileStore(folder.newFile())
        val saved = success(dashboard.pin(emptyList(), workApp))
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = saved)))

        val loaded = (store.load() as WorkspaceLoadResult.Loaded).workspace.dashboardItems
        val restored = dashboard.repair(loaded).single() as DashboardItem.AppShortcut
        assertEquals(workApp.toStoredAppId(), restored.appId)
        assertEquals(saved, dashboard.displayItems(loaded).first)
        assertTrue(success(dashboard.remove(loaded, restored.id)).isEmpty())
    }

    @Test
    fun widgetsUseFirstCellThatFitsTheirSpanAndRejectFragmentedSpace() {
        val items = success(dashboard.pin(emptyList(), app))
        val placed = success(dashboard.addWidget(items, 7, "example.widgets/.Provider", GridSpan(2, 3)))
        val added = placed.last() as DashboardItem.Widget

        assertEquals(GridPosition(0, 1, 0), added.position)
        assertEquals(GridSpan(2, 3), added.span)
        assertEquals(DashboardChange.Rejected(PlacementFailure.NO_SPACE),
            dashboard.addWidget(placed, 8, "example.widgets/.Provider", GridSpan(2, 2)))
        val clamped = success(dashboard.addWidget(emptyList(), 9, "example.widgets/.Provider", GridSpan(8, 9)))
        assertEquals(GridSpan(3, 4), clamped.single().span)
    }

    @Test
    fun repairsMigratedWidgetsForNarrowerGridAndKeepsMissingProvider() {
        val file = folder.newFile()
        file.writeText("""{"widgets":[{"id":1},{"id":2,"provider":"example.widgets/.Provider"}]}""")
        val store = WorkspaceFileStore(file)
        val migrated = (store.load() as WorkspaceLoadResult.Loaded).workspace
        val repaired = dashboard.repair(migrated.dashboardItems)
        assertEquals(WorkspaceSaveResult.Saved, store.save(migrated.copy(dashboardItems = repaired)))

        val restored = (store.load() as WorkspaceLoadResult.Loaded).workspace.dashboardItems
        assertEquals(migrated.dashboardItems.first(), restored.first())
        assertEquals(GridPosition(0, 0, 2), restored.last().position)
        assertFalse(restored.any { it.unplaced })
    }

    private fun widget(id: Int, column: Int, row: Int) = DashboardItem.Widget(
        id = "widget:$id",
        appWidgetId = id,
        provider = "example.widgets/.Provider",
        position = GridPosition(0, column, row),
        span = GridSpan(2, 2),
    )

    private fun success(result: DashboardChange): List<DashboardItem> =
        (result as DashboardChange.Success).items
}
