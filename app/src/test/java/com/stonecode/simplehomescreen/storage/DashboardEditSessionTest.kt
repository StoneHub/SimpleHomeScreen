package com.stonecode.simplehomescreen.storage

import com.stonecode.simplehomescreen.domain.GridSize
import com.stonecode.simplehomescreen.domain.PlacementFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DashboardEditSessionTest {
    @get:Rule val folder = TemporaryFolder()

    private val editor = DashboardWorkspace(GridSize(4, 4))
    private val app = DashboardItem.AppShortcut("app", StoredAppId("example/.MainActivity", 12), pos(0, 0))
    private val widget = DashboardItem.Widget("clock", 7, "example/.Clock", pos(1, 0), GridSpan(2, 1))
    private val unplaced = widget.copy(id = "old", appWidgetId = 8, position = pos(2, 2), unplaced = true)
    private val saved = listOf(widget, unplaced, app)

    @Test
    fun previewDoesNotStageAndRejectedDropDoesNotReplaceAValidDraft() {
        val session = DashboardEditSession(editor, saved)
        val valid = DashboardEdit.Move(pos(0, 1))

        assertTrue(session.preview(app.id, valid) is DashboardChange.Success)
        assertEquals(listOf(widget, app), session.visibleItems())
        assertTrue(session.stage(app.id, valid))

        val overlap = DashboardEdit.Move(pos(1, 0))
        assertEquals(DashboardChange.Rejected(PlacementFailure.COLLISION), session.preview(app.id, overlap))
        assertFalse(session.stage(app.id, overlap))
        assertEquals(listOf(widget, app.copy(position = pos(0, 1))), session.visibleItems())
    }

    @Test
    fun invalidPositionsAndSpansRejectWithoutChangingAnyItems() {
        val session = DashboardEditSession(editor, saved)
        val invalid = listOf(
            widget.id to DashboardEdit.Move(pos(-1, 0)),
            widget.id to DashboardEdit.Move(pos(Int.MAX_VALUE, 0)),
            widget.id to DashboardEdit.Move(pos(3, 0)),
            widget.id to DashboardEdit.Move(pos(0, 0).copy(page = 1)),
            widget.id to DashboardEdit.Resize(GridSpan(0, 1)),
            widget.id to DashboardEdit.Resize(GridSpan(4, 1)),
            unplaced.id to DashboardEdit.Move(pos(0, 2)),
            app.id to DashboardEdit.Resize(GridSpan(2, 1)),
        )
        invalid.forEach { (id, edit) -> assertFalse(session.stage(id, edit)) }
        assertEquals(listOf(widget, app), session.visibleItems())
        assertTrue(session.commit(saved) { error("An unchanged draft must not write") })
    }

    @Test
    fun resizeUsesTheSameCollisionRulesAndKeepsTheAnchor() {
        val neighbor = app.copy(position = pos(1, 1))
        val session = DashboardEditSession(editor, listOf(widget, neighbor))
        assertFalse(session.stage(widget.id, DashboardEdit.Resize(GridSpan(2, 2))))
        assertTrue(session.stage(widget.id, DashboardEdit.Resize(GridSpan(3, 1))))
        assertEquals(listOf(widget.copy(span = GridSpan(3, 1)), neighbor), session.visibleItems())
    }

    @Test
    fun doneSavesMovesAndResizesInOneWriteAndRestoresExactPlacements() {
        val store = WorkspaceFileStore(folder.newFile())
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = saved)))
        val session = DashboardEditSession(editor, saved)

        assertTrue(session.stage(app.id, DashboardEdit.Move(pos(0, 2))))
        assertTrue(session.stage(widget.id, DashboardEdit.Resize(GridSpan(3, 2))))
        assertEquals(saved, loadItems(store))

        var writes = 0
        assertTrue(session.commit(loadItems(store)) {
            writes++
            store.save(Workspace(dashboardItems = it)) == WorkspaceSaveResult.Saved
        })
        assertEquals(1, writes)
        assertEquals(
            listOf(widget.copy(span = GridSpan(3, 2)), unplaced, app.copy(position = pos(0, 2))),
            loadItems(store),
        )
    }

    @Test
    fun cancelAndSaveFailureLeaveTheOriginalLayoutOnDisk() {
        val store = WorkspaceFileStore(folder.newFile())
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = saved)))
        val edit = DashboardEdit.Move(pos(0, 2))

        val canceled = DashboardEditSession(editor, loadItems(store))
        assertTrue(canceled.stage(app.id, edit))
        assertEquals(saved, loadItems(store))

        val failed = DashboardEditSession(editor, loadItems(store))
        assertTrue(failed.stage(app.id, edit))
        assertFalse(failed.commit(loadItems(store)) { false })
        assertEquals(listOf(widget, app), DashboardEditSession(editor, loadItems(store)).visibleItems())
    }

    @Test
    fun staleDraftCannotOverwriteANewerWorkspace() {
        val session = DashboardEditSession(editor, saved)
        assertTrue(session.stage(app.id, DashboardEdit.Move(pos(0, 2))))
        assertFalse(session.commit(listOf(widget, app)) { error("A stale draft must not write") })
    }

    @Test
    fun widgetRemovalDoesNotPersistUntilDoneAndPreservesUnplacedWidgets() {
        val store = WorkspaceFileStore(folder.newFile())
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = saved)))
        val session = DashboardEditSession(editor, saved)

        assertTrue(session.remove(widget.id))
        assertEquals(listOf(app), session.visibleItems())
        assertEquals(saved, loadItems(store))
        assertFalse(session.commit(saved) { false })
        assertEquals(saved, loadItems(store))

        assertTrue(session.commit(saved) {
            store.save(Workspace(dashboardItems = it)) == WorkspaceSaveResult.Saved
        })
        assertEquals(listOf(unplaced, app), loadItems(store))
    }

    @Test
    fun edgeDropCreatesADashboardPageOnlyWhenCommittedAndReloadsIt() {
        val store = WorkspaceFileStore(folder.newFile())
        assertEquals(WorkspaceSaveResult.Saved, store.save(Workspace(dashboardItems = saved)))
        val session = DashboardEditSession(editor, saved)

        assertTrue(session.stage(app.id, DashboardEdit.MoveToPage(1)))
        assertEquals(2, dashboardPageCount(session.visibleItems()))
        assertEquals(saved, loadItems(store))
        assertEquals(saved, editor.repair(loadItems(store)))

        assertTrue(session.commit(loadItems(store)) {
            store.save(Workspace(dashboardItems = it)) == WorkspaceSaveResult.Saved
        })
        val reloaded = loadItems(store)
        assertEquals(listOf(widget, unplaced, app.copy(position = GridPosition(1, 0, 0))), reloaded)
        assertEquals(reloaded, editor.repair(reloaded))

        val returnTrip = DashboardEditSession(editor, reloaded)
        assertTrue(returnTrip.stage(app.id, DashboardEdit.MoveToPage(0)))
        assertEquals(1, dashboardPageCount(returnTrip.visibleItems()))
        assertEquals(GridPosition(0, 3, 0), returnTrip.visibleItems().last().position)
    }

    @Test
    fun crossPageDropRejectsAFullDestinationSkippedPageAndWidget() {
        val fullPage = widget.copy(position = GridPosition(1, 0, 0), span = GridSpan(4, 4))
        val session = DashboardEditSession(editor, listOf(app, fullPage))
        assertEquals(
            DashboardChange.Rejected(PlacementFailure.NO_SPACE),
            session.preview(app.id, DashboardEdit.MoveToPage(1)),
        )
        assertFalse(session.stage(app.id, DashboardEdit.MoveToPage(2)))
        assertFalse(session.stage(widget.id, DashboardEdit.MoveToPage(0)))
        assertEquals(listOf(app, fullPage), session.visibleItems())
    }

    @Test
    fun arrangeFlowsAppsAroundWidgetsInTheRequestedOrderOnOnePageOnly() {
        fun shortcut(id: String, position: GridPosition) =
            DashboardItem.AppShortcut(id, StoredAppId("example/.$id", 12), position)
        val a = shortcut("a", pos(0, 2))
        val b = shortcut("b", pos(3, 3))
        val c = shortcut("c", pos(0, 0))
        val otherPage = shortcut("d", GridPosition(1, 2, 2))
        val session = DashboardEditSession(editor, listOf(widget, a, b, c, otherPage))

        assertTrue(session.arrange(page = 0, order = listOf("b", "a", "c")))

        // The widget fills columns 1-2 of row 0, so the free cells start (0,0), (3,0), (0,1).
        assertEquals(
            listOf(widget, a.copy(position = pos(3, 0)), b.copy(position = pos(0, 0)), c.copy(position = pos(0, 1)), otherPage),
            session.visibleItems(),
        )
    }

    private fun loadItems(store: WorkspaceFileStore): List<DashboardItem> =
        (store.load() as WorkspaceLoadResult.Loaded).workspace.dashboardItems

    private fun pos(column: Int, row: Int) = GridPosition(0, column, row)
}
