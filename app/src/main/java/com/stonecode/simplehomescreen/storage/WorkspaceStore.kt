package com.stonecode.simplehomescreen.storage

import android.content.Context
import com.stonecode.simplehomescreen.domain.AppCategory
import com.stonecode.simplehomescreen.domain.AppId
import com.stonecode.simplehomescreen.domain.CategoryId
import com.stonecode.simplehomescreen.domain.DefaultCategories
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Stable identity for an app, including the Android user/profile that owns it. */
data class StoredAppId(
    val componentName: String,
    val userSerial: Long
)

data class GridPosition(
    val page: Int,
    val column: Int,
    val row: Int
)

data class GridSpan(
    val columns: Int,
    val rows: Int
)

/** Fixed physical size tier for a dashboard widget; independent of the app icon grid zoom. */
enum class WidgetSize(val storageKey: String) {
    SMALL("small"),
    MEDIUM("medium"),
    LARGE("large");

    companion object {
        fun fromStorageKey(key: String?): WidgetSize? =
            entries.firstOrNull { it.storageKey == key }

        fun fromSpan(span: GridSpan): WidgetSize = when {
            span.rows >= 3 -> LARGE
            span.columns <= 2 && span.rows <= 2 -> SMALL
            else -> MEDIUM
        }
    }
}

sealed interface DashboardItem {
    val id: String
    val position: GridPosition
    val span: GridSpan
    val unplaced: Boolean

    data class AppShortcut(
        override val id: String,
        val appId: StoredAppId,
        override val position: GridPosition,
        override val span: GridSpan = GridSpan(1, 1),
        override val unplaced: Boolean = false
    ) : DashboardItem

    data class Widget(
        override val id: String,
        val appWidgetId: Int,
        val provider: String?,
        override val position: GridPosition,
        override val span: GridSpan,
        override val unplaced: Boolean = false,
        val widgetSize: WidgetSize = WidgetSize.fromSpan(span)
    ) : DashboardItem
}

/** A widget stacked full-width above the apps on one category page. */
data class CategoryWidget(
    val id: String,
    val appWidgetId: Int,
    val provider: String?,
    val categoryId: String,
    val heightDp: Int
)

/** A category the user created. Its id starts with [CUSTOM_CATEGORY_PREFIX]. */
data class CustomCategory(
    val id: String,
    val name: String
)

/**
 * One pinned app in the persistent bottom dock, keyed by the same stable identity as a
 * dashboard shortcut and ordered by [order]. The dock stays on every home page.
 */
data class DockShortcut(
    val id: String,
    val appId: StoredAppId,
    val order: Int
)

internal const val CUSTOM_CATEGORY_PREFIX = "custom:"

data class Workspace(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val dashboardItems: List<DashboardItem> = emptyList(),
    val categoryOverrides: Map<StoredAppId, String> = emptyMap(),
    val categoryWidgets: List<CategoryWidget> = emptyList(),
    /** User-chosen dashboard page names, keyed by page index. Unnamed pages are absent. */
    val dashboardPageNames: Map<Int, String> = emptyMap(),
    val customCategories: List<CustomCategory> = emptyList(),
    /**
     * Apps pinned to the persistent bottom dock, in display order. Empty means the dock is off;
     * the UI shows nothing until the user pins at least one app.
     */
    val dockApps: List<DockShortcut> = emptyList(),
    /** Dashboard pages whose pinned section (widgets + pinned apps) is anchored at the bottom. */
    val dashboardPinnedBottomPages: Set<Int> = emptySet()
) {
    init {
        require(schemaVersion == CURRENT_SCHEMA_VERSION) {
            "Unsupported in-memory workspace schema: $schemaVersion"
        }
    }

    internal fun categoryOverrideFor(appId: AppId): CategoryId? {
        val savedId = categoryOverrides[appId.toStoredAppId()]
        // Keep unrecognized IDs on disk without hiding their apps from the built-in pages.
        return categories().firstOrNull { it.id.value == savedId }?.id
    }

    /** Every category in page order: built-ins, then the user's own, with Other last. */
    internal fun categories(): List<AppCategory> {
        val custom = customCategories.map { AppCategory(CategoryId(it.id), it.name) }
        val builtIn = DefaultCategories.all.filterNot { it == DefaultCategories.Other }
        return builtIn + custom + DefaultCategories.Other
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

sealed interface WorkspaceLoadResult {
    data class Loaded(
        val workspace: Workspace,
        val migratedFromVersion: Int? = null,
        val migrationBackup: File? = null
    ) : WorkspaceLoadResult

    data object Missing : WorkspaceLoadResult

    /** The source file is deliberately left untouched for diagnosis or manual recovery. */
    data class RecoveryRequired(
        val sourceFile: File,
        val problem: WorkspaceProblem
    ) : WorkspaceLoadResult
}

sealed interface WorkspaceSaveResult {
    data object Saved : WorkspaceSaveResult
    data class Failed(val problem: WorkspaceProblem) : WorkspaceSaveResult
}

sealed interface WorkspaceProblem {
    data class InvalidData(val message: String) : WorkspaceProblem
    data class UnsupportedVersion(val version: Int) : WorkspaceProblem
    data class IoFailure(val operation: String, val message: String) : WorkspaceProblem
}

/**
 * Versioned file store. Writes are fsynced to a sibling temporary file and atomically moved into
 * place. V0 is the prototype's widget-only JSON shape; its original bytes are retained as a backup.
 */
class WorkspaceFileStore internal constructor(
    private val file: File,
    private val codec: WorkspaceJsonCodec = WorkspaceJsonCodec()
) {
    fun load(): WorkspaceLoadResult {
        if (!file.exists()) return WorkspaceLoadResult.Missing
        val source = try {
            file.readText()
        } catch (error: Exception) {
            return WorkspaceLoadResult.RecoveryRequired(
                file,
                WorkspaceProblem.IoFailure("read", error.message ?: error.javaClass.simpleName)
            )
        }

        return when (val decoded = codec.decode(source)) {
            is WorkspaceJsonCodec.DecodeResult.Current ->
                WorkspaceLoadResult.Loaded(decoded.workspace)

            is WorkspaceJsonCodec.DecodeResult.LegacyV0 -> migrateV0(source, decoded.widgets)
            is WorkspaceJsonCodec.DecodeResult.Invalid -> WorkspaceLoadResult.RecoveryRequired(
                file,
                WorkspaceProblem.InvalidData(decoded.message)
            )

            is WorkspaceJsonCodec.DecodeResult.Unsupported -> WorkspaceLoadResult.RecoveryRequired(
                file,
                WorkspaceProblem.UnsupportedVersion(decoded.version)
            )
        }
    }

    fun save(workspace: Workspace): WorkspaceSaveResult {
        return try {
            atomicWrite(codec.encode(workspace))
            WorkspaceSaveResult.Saved
        } catch (error: Exception) {
            WorkspaceSaveResult.Failed(
                WorkspaceProblem.IoFailure("write", error.message ?: error.javaClass.simpleName)
            )
        }
    }

    private fun migrateV0(
        source: String,
        widgets: List<WorkspaceJsonCodec.LegacyWidget>
    ): WorkspaceLoadResult {
        val workspace = Workspace(
            dashboardItems = widgets.mapIndexed { index, widget ->
                val widgetsPerRow = DEFAULT_GRID_COLUMNS / LEGACY_WIDGET_SPAN
                val column = (index % widgetsPerRow) * LEGACY_WIDGET_SPAN
                val row = (index / widgetsPerRow) * LEGACY_WIDGET_SPAN
                DashboardItem.Widget(
                    id = "widget:${widget.id}",
                    appWidgetId = widget.id,
                    provider = widget.provider,
                    position = GridPosition(page = 0, column = column, row = row),
                    span = GridSpan(LEGACY_WIDGET_SPAN, LEGACY_WIDGET_SPAN)
                )
            }
        )
        val backup = File(file.parentFile, "$FILE_NAME.v0.bak")
        return try {
            if (!backup.exists()) writeFileDurably(backup, source)
            atomicWrite(codec.encode(workspace))
            WorkspaceLoadResult.Loaded(workspace, migratedFromVersion = 0, migrationBackup = backup)
        } catch (error: Exception) {
            WorkspaceLoadResult.RecoveryRequired(
                file,
                WorkspaceProblem.IoFailure("migrate", error.message ?: error.javaClass.simpleName)
            )
        }
    }

    private fun atomicWrite(text: String) {
        file.parentFile?.mkdirs()
        val temporary = File(file.parentFile, ".${file.name}.tmp")
        try {
            writeFileDurably(temporary, text)
            try {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temporary.toPath(),
                    file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } finally {
            temporary.delete()
        }
    }

    private fun writeFileDurably(destination: File, text: String) {
        destination.parentFile?.mkdirs()
        FileOutputStream(destination).use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
    }

    companion object {
        const val FILE_NAME = "workspace.json"
        private const val DEFAULT_GRID_COLUMNS = 5
        private const val LEGACY_WIDGET_SPAN = 2
    }
}

class WorkspaceStore(context: Context) {
    private val repository = repositoryFor(File(context.filesDir, WorkspaceFileStore.FILE_NAME))

    fun loadWorkspace(): WorkspaceLoadResult = repository.load()

    fun saveWorkspace(workspace: Workspace): WorkspaceSaveResult = repository.saveSync(workspace)

    internal fun saveWorkspaceAsync(
        workspace: Workspace,
        onSettled: (WorkspaceSaveResult, Workspace) -> Unit,
    ): Boolean = repository.saveAsync(workspace, onSettled)

    companion object {
        private val repositories = ConcurrentHashMap<String, WorkspaceRepository>()

        internal fun repositoryFor(file: File): WorkspaceRepository {
            val key = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
            return repositories.computeIfAbsent(key) {
                WorkspaceRepository(
                    fileStore = WorkspaceFileStore(file),
                    writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
                )
            }
        }
    }
}

/**
 * Process-wide coordinator for one `workspace.json` file. Keeps one ordered background write queue
 * and serves loads from the latest in-memory snapshot so recreated ViewModels and SettingsActivity
 * never race with an in-flight write or touch `.workspace.json.tmp` concurrently.
 */
internal class WorkspaceRepository(
    private val fileStore: WorkspaceFileStore,
    writeScope: CoroutineScope,
) {
    private val stateLock = Any()
    private var cachedLoad: WorkspaceLoadResult? = null
    private var lastDurableWorkspace: Workspace = Workspace()
    private var latestVersion: Long = 0L

    private val queue = WorkspaceWriteQueue(
        persist = fileStore::save,
        scope = writeScope,
    )

    fun load(): WorkspaceLoadResult = synchronized(stateLock) {
        cachedLoad?.let { return it }
        val loaded = fileStore.load()
        cachedLoad = loaded
        if (loaded is WorkspaceLoadResult.Loaded) {
            lastDurableWorkspace = loaded.workspace
        }
        loaded
    }

    fun saveSync(workspace: Workspace): WorkspaceSaveResult {
        val result = fileStore.save(workspace)
        if (result == WorkspaceSaveResult.Saved) {
            synchronized(stateLock) {
                latestVersion++
                lastDurableWorkspace = workspace
                cachedLoad = WorkspaceLoadResult.Loaded(workspace)
            }
        }
        return result
    }

    /**
     * Records [workspace] in memory and schedules a serialized off-main-thread write.
     * Returns false without scheduling if the backing file requires manual recovery.
     */
    fun saveAsync(
        workspace: Workspace,
        onSettled: (result: WorkspaceSaveResult, effectiveWorkspace: Workspace) -> Unit,
    ): Boolean {
        val version = synchronized(stateLock) {
            val current = cachedLoad ?: fileStore.load().also { loaded ->
                cachedLoad = loaded
                if (loaded is WorkspaceLoadResult.Loaded) {
                    lastDurableWorkspace = loaded.workspace
                }
            }
            if (current is WorkspaceLoadResult.RecoveryRequired) return false
            latestVersion++
            cachedLoad = WorkspaceLoadResult.Loaded(workspace)
            latestVersion
        }

        queue.enqueue(workspace) { result ->
            val effective = synchronized(stateLock) {
                when (result) {
                    WorkspaceSaveResult.Saved -> {
                        if (version <= latestVersion) {
                            lastDurableWorkspace = workspace
                        }
                        (cachedLoad as? WorkspaceLoadResult.Loaded)?.workspace ?: workspace
                    }
                    is WorkspaceSaveResult.Failed -> {
                        if (version == latestVersion) {
                            cachedLoad = WorkspaceLoadResult.Loaded(lastDurableWorkspace)
                        }
                        (cachedLoad as? WorkspaceLoadResult.Loaded)?.workspace ?: lastDurableWorkspace
                    }
                }
            }
            onSettled(result, effective)
        }
        return true
    }

    internal suspend fun flushAndClose() = queue.flushAndClose()
}

/**
 * Serializes durable workspace writes onto a background coroutine scope so `fsync()` never blocks
 * the UI thread. Rapid edits coalesce cleanly to the latest immutable snapshot, and every
 * coalesced caller's callback fires once a durable write covering that snapshot settles.
 */
internal class WorkspaceWriteQueue(
    private val persist: (Workspace) -> WorkspaceSaveResult,
    scope: CoroutineScope,
    private val onResult: (WorkspaceSaveResult) -> Unit = {},
) {
    private val lock = Any()
    private var latest: Workspace? = null
    private val callbacks = mutableListOf<(WorkspaceSaveResult) -> Unit>()
    private val signal = Channel<Unit>(Channel.CONFLATED)
    private val worker: Job = scope.launch {
        for (tick in signal) {
            drain()
        }
        drain()
    }

    private fun drain() {
        while (true) {
            val snapshot: Workspace
            val pendingCallbacks: List<(WorkspaceSaveResult) -> Unit>
            synchronized(lock) {
                snapshot = latest ?: return
                latest = null
                pendingCallbacks = callbacks.toList()
                callbacks.clear()
            }
            val result = persist(snapshot)
            onResult(result)
            pendingCallbacks.forEach { it(result) }
        }
    }

    fun enqueue(workspace: Workspace, onSettled: (WorkspaceSaveResult) -> Unit = {}) {
        synchronized(lock) {
            latest = workspace
            callbacks += onSettled
        }
        signal.trySend(Unit)
    }

    /** Lets any in-flight or latest queued write finish durably, then lets the worker exit. */
    fun close() {
        signal.close()
    }

    suspend fun flushAndClose() {
        signal.close()
        worker.join()
    }
}
