package com.stonecode.simplehomescreen.storage

import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WorkspaceFileStoreTest {
    private lateinit var directory: File
    private lateinit var file: File
    private lateinit var store: WorkspaceFileStore

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("workspace-store-test").toFile()
        file = File(directory, WorkspaceFileStore.FILE_NAME)
        store = WorkspaceFileStore(file)
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun missingFileIsExplicit() {
        assertEquals(WorkspaceLoadResult.Missing, store.load())
    }

    @Test
    fun currentWorkspaceRoundTripsAllPersistentFields() {
        val appId = StoredAppId("com.example/.MainActivity", 42)
        val expected = Workspace(
            dashboardItems = listOf(
                DashboardItem.AppShortcut(
                    id = "app:42:com.example/.MainActivity",
                    appId = appId,
                    position = GridPosition(0, 1, 2)
                ),
                DashboardItem.Widget(
                    id = "widget:17",
                    appWidgetId = 17,
                    provider = "com.widgets/.WeatherProvider",
                    position = GridPosition(1, 0, 0),
                    span = GridSpan(3, 2),
                    widgetSize = WidgetSize.LARGE
                )
            ),
            categoryOverrides = mapOf(appId to "work-and-finance"),
            categoryWidgets = listOf(
                CategoryWidget(
                    id = "category-widget:23",
                    appWidgetId = 23,
                    provider = "com.slack/.WidgetProvider",
                    categoryId = "communication",
                    heightDp = 180
                )
            ),
            dashboardPageNames = mapOf(0 to "Home", 2 to "Work \"stuff\""),
            customCategories = listOf(CustomCategory("custom:farm", "Farm")),
            dashboardPinnedBottomPages = setOf(0, 2)
        )

        assertEquals(WorkspaceSaveResult.Saved, store.save(expected))

        val loaded = store.load() as WorkspaceLoadResult.Loaded
        assertEquals(expected, loaded.workspace)
        assertEquals(null, loaded.migratedFromVersion)
        assertFalse(File(directory, ".workspace.json.tmp").exists())
    }

    @Test
    fun saveReportsFailureWhenTheWriteCannotLand() {
        // Force the atomic write to fail by making the target path a directory, so the move onto it
        // cannot succeed. The store must report the failure rather than throw, and leave no temp file.
        val blocked = File(directory, WorkspaceFileStore.FILE_NAME)
        assertTrue(blocked.mkdir())
        val result = WorkspaceFileStore(blocked).save(
            Workspace(dashboardItems = emptyList(), dockApps = emptyList())
        )

        assertTrue(result is WorkspaceSaveResult.Failed)
        assertFalse(File(directory, ".${WorkspaceFileStore.FILE_NAME}.tmp").exists())
    }

    @Test
    fun v0WidgetOnlyFileMigratesAndKeepsOriginalBackup() {
        val legacy = """
            {"widgets":[
              {"id":7,"provider":"com.clock/.ClockProvider"},
              {"id":8,"provider":""},
              {"id":9,"provider":"com.notes/.NotesProvider"}
            ]}
        """.trimIndent()
        file.writeText(legacy)

        val result = store.load() as WorkspaceLoadResult.Loaded

        assertEquals(0, result.migratedFromVersion)
        assertEquals(legacy, result.migrationBackup?.readText())
        assertEquals(
            listOf(
                GridPosition(0, 0, 0),
                GridPosition(0, 2, 0),
                GridPosition(0, 0, 2)
            ),
            result.workspace.dashboardItems.map { it.position }
        )
        val widgets = result.workspace.dashboardItems.filterIsInstance<DashboardItem.Widget>()
        assertEquals(listOf(7, 8, 9), widgets.map { it.appWidgetId })
        assertEquals(null, widgets[1].provider)

        val secondLoad = store.load() as WorkspaceLoadResult.Loaded
        assertEquals(null, secondLoad.migratedFromVersion)
        assertEquals(result.workspace, secondLoad.workspace)
    }

    @Test
    fun v1WorkspaceMigratesKeepingContentsAndLeavingDockEmpty() {
        // A populated v1 workspace (the previous release shape, before the dock existed). It has
        // app shortcuts, a category override, a category widget, a page name, and a custom
        // category. Migrating to the current schema must preserve every one of them and simply add
        // an empty dock, so a user's dashboard survives the upgrade untouched.
        val appId = StoredAppId("com.example.notes/.Main", 0)
        // The in-memory Workspace only accepts the current schema, so build it at the current
        // version, encode it, then downgrade the encoded schemaVersion to v1 (the shape the
        // previous release wrote). This is a genuine v1 file on disk.
        val current = Workspace(
            dashboardItems = listOf(
                DashboardItem.AppShortcut(
                    id = "app:0:com.example.notes/.Main",
                    appId = appId,
                    position = GridPosition(0, 1, 2),
                ),
                DashboardItem.Widget(
                    id = "widget:17",
                    appWidgetId = 17,
                    provider = "com.widgets/.WeatherProvider",
                    position = GridPosition(1, 0, 0),
                    span = GridSpan(3, 2),
                ),
            ),
            categoryOverrides = mapOf(appId to "work_finance"),
            categoryWidgets = listOf(
                CategoryWidget(
                    id = "category-widget:23",
                    appWidgetId = 23,
                    provider = "com.slack/.WidgetProvider",
                    categoryId = "communication",
                    heightDp = 180,
                ),
            ),
            dashboardPageNames = mapOf(0 to "Home", 2 to "Work \"stuff\""),
            customCategories = listOf(CustomCategory("custom:farm", "Farm")),
        )
        val v1Text = WorkspaceJsonCodec().encode(current)
            .replace("\"schemaVersion\":2", "\"schemaVersion\":1")
        file.writeText(v1Text)

        val result = store.load() as WorkspaceLoadResult.Loaded

        // v1 is the immediately-preceding schema, so it loads in place without a migration event.
        assertEquals(null, result.migratedFromVersion)
        assertEquals(Workspace.CURRENT_SCHEMA_VERSION, result.workspace.schemaVersion)
        assertEquals(emptyList<DockShortcut>(), result.workspace.dockApps)
        // Every other field survives the upgrade byte-for-byte.
        assertEquals(current.dashboardItems, result.workspace.dashboardItems)
        assertEquals(current.categoryOverrides, result.workspace.categoryOverrides)
        assertEquals(current.categoryWidgets, result.workspace.categoryWidgets)
        assertEquals(current.dashboardPageNames, result.workspace.dashboardPageNames)
        assertEquals(current.customCategories, result.workspace.customCategories)

        // A save after the upgrade still carries the migrated contents and stays a valid v2.
        assertEquals(WorkspaceSaveResult.Saved, store.save(result.workspace))
        val reloaded = store.load() as WorkspaceLoadResult.Loaded
        assertEquals(result.workspace, reloaded.workspace)
    }

    @Test
    fun itemsArrangedOnTheOldGridComeBackInReadingOrder() {
        // Version 0.2.0 kept items in the order they were pinned. Where they were on the screen
        // was only in their positions.
        fun app(name: String, page: Int, column: Int, row: Int) =
            """{"type":"app","id":"$name","componentName":"$name/.Main","userSerial":0,
               "position":{"page":$page,"column":$column,"row":$row},"span":{"columns":1,"rows":1},"unplaced":false}"""
        val clock =
            """{"type":"widget","id":"clock","appWidgetId":3,"provider":"clock/.Widget",
               "position":{"page":0,"column":0,"row":1},"span":{"columns":4,"rows":2},"unplaced":false}"""
        val items = listOf(
            app("pinned-first", page = 0, column = 1, row = 3),
            app("next-page", page = 1, column = 0, row = 0),
            app("top-right", page = 0, column = 3, row = 0),
            clock,
            app("top-left", page = 0, column = 0, row = 0),
        )
        file.writeText("""{"schemaVersion":2,"dashboardItems":$items,"categoryOverrides":[],"dockApps":[]}""")

        val workspace = (store.load() as WorkspaceLoadResult.Loaded).workspace

        assertEquals(
            listOf("top-left", "top-right", "clock", "pinned-first", "next-page"),
            workspace.dashboardItems.map { it.id },
        )
    }

    @Test
    fun corruptFileReturnsRecoverySignalAndDoesNotModifySource() {
        val corrupt = "{ definitely-not-json"
        file.writeText(corrupt)

        val result = store.load() as WorkspaceLoadResult.RecoveryRequired

        assertTrue(result.problem is WorkspaceProblem.InvalidData)
        assertEquals(file, result.sourceFile)
        assertEquals(corrupt, file.readText())
        assertFalse(File(directory, ".workspace.json.tmp").exists())
    }

    @Test
    fun workspaceWithoutCategoryWidgetsStillLoads() {
        File(directory, WorkspaceFileStore.FILE_NAME)
            .writeText("""{"schemaVersion":1,"dashboardItems":[],"categoryOverrides":[]}""")

        val loaded = store.load() as WorkspaceLoadResult.Loaded
        assertEquals(emptyList<CategoryWidget>(), loaded.workspace.categoryWidgets)
    }

    @Test
    fun newerSchemaReturnsUnsupportedVersionWithoutOverwrite() {
        val future = """{"schemaVersion":99,"dashboardItems":[],"categoryOverrides":[]}"""
        file.writeText(future)

        val result = store.load() as WorkspaceLoadResult.RecoveryRequired

        assertEquals(WorkspaceProblem.UnsupportedVersion(99), result.problem)
        assertEquals(future, file.readText())
    }

    @Test
    fun invalidGridFieldsReturnRecoverySignal() {
        file.writeText(
            """{"schemaVersion":1,"dashboardItems":[{"type":"widget","id":"widget:1","appWidgetId":1,"provider":null,"position":{"page":0,"column":-1,"row":0},"span":{"columns":2,"rows":2}}],"categoryOverrides":[]}"""
        )

        val result = store.load() as WorkspaceLoadResult.RecoveryRequired

        assertTrue(result.problem is WorkspaceProblem.InvalidData)
    }

    @Test
    fun writeQueuePersistsLatestSnapshotOffMainThreadAndReportsFailures() = runBlocking {
        val callerThread = Thread.currentThread().id
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val results = mutableListOf<WorkspaceSaveResult>()
        val settledCallbacks = mutableListOf<Pair<String, WorkspaceSaveResult>>()
        val persistThreadIds = mutableListOf<Long>()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val written = mutableListOf<Map<Int, String>>()

        val queue = WorkspaceWriteQueue(
            persist = { candidate ->
                persistThreadIds += Thread.currentThread().id
                written += candidate.dashboardPageNames
                if (written.size == 1) {
                    started.countDown()
                    assertTrue(release.await(5, TimeUnit.SECONDS))
                }
                store.save(candidate)
            },
            scope = scope,
            onResult = { results += it },
        )

        queue.enqueue(Workspace(dashboardPageNames = mapOf(0 to "First"))) {
            settledCallbacks += "First" to it
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        // Rapid burst while First is in flight coalesces to Third, and both callbacks settle on Third.
        queue.enqueue(Workspace(dashboardPageNames = mapOf(0 to "Second"))) {
            settledCallbacks += "Second" to it
        }
        queue.enqueue(Workspace(dashboardPageNames = mapOf(0 to "Third"))) {
            settledCallbacks += "Third" to it
        }
        release.countDown()
        queue.flushAndClose()

        assertTrue(persistThreadIds.isNotEmpty())
        assertTrue("writes must run off the caller thread", persistThreadIds.none { it == callerThread })
        assertEquals(listOf(mapOf(0 to "First"), mapOf(0 to "Third")), written)
        assertEquals(
            listOf("First" to WorkspaceSaveResult.Saved, "Second" to WorkspaceSaveResult.Saved, "Third" to WorkspaceSaveResult.Saved),
            settledCallbacks,
        )
        assertTrue(results.all { it == WorkspaceSaveResult.Saved })
        val loaded = store.load() as WorkspaceLoadResult.Loaded
        assertEquals(mapOf(0 to "Third"), loaded.workspace.dashboardPageNames)

        // close() alone still drains the last queued snapshot durably.
        val closeDone = CountDownLatch(1)
        val closeQueue = WorkspaceWriteQueue(
            persist = store::save,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
        closeQueue.enqueue(Workspace(dashboardPageNames = mapOf(0 to "Closed"))) {
            closeDone.countDown()
        }
        closeQueue.close()
        assertTrue(closeDone.await(5, TimeUnit.SECONDS))
        assertEquals(mapOf(0 to "Closed"), (store.load() as WorkspaceLoadResult.Loaded).workspace.dashboardPageNames)

        // Repository rolls back in-memory state when persistence fails and preserves prior durable snapshot.
        val failTarget = File(directory, "fail-workspace.json")
        val failRepo = WorkspaceRepository(
            fileStore = WorkspaceFileStore(failTarget),
            writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
        assertEquals(WorkspaceLoadResult.Missing, failRepo.load())
        // Block the target path after initial load so the background write fails.
        assertTrue(failTarget.mkdir())
        val failLatch = CountDownLatch(1)
        var failResult: WorkspaceSaveResult? = null
        var effectiveAfterFailure: Workspace? = null
        assertTrue(
            failRepo.saveAsync(Workspace(dashboardPageNames = mapOf(0 to "Unsaved"))) { result, effective ->
                failResult = result
                effectiveAfterFailure = effective
                failLatch.countDown()
            },
        )
        assertTrue(failLatch.await(5, TimeUnit.SECONDS))
        assertTrue(failResult is WorkspaceSaveResult.Failed)
        assertEquals(Workspace(), effectiveAfterFailure)
        assertEquals(Workspace(), (failRepo.load() as WorkspaceLoadResult.Loaded).workspace)
        failRepo.flushAndClose()
    }
}
