package org.abolestan.pulsios.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.archive.ArchiveImporter
import org.abolestan.pulsios.display.DefaultInspectorDelegate
import org.abolestan.pulsios.display.InspectorDelegate
import org.abolestan.pulsios.export.Exporter
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.link.ViewerLink
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.platform.PickedArchive
import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.ConsoleQuery
import org.abolestan.pulsios.query.ConsoleScope
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.GroupKey
import org.abolestan.pulsios.query.SortKey
import org.abolestan.pulsios.remote.RemoteLogger
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.remote.RemoteState
import org.abolestan.pulsios.search.SearchEngine
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.store.InspectorStore
import kotlin.time.Clock

/** State holder of the inspector UI. */
internal class InspectorController(
    val store: InspectorStore,
    val platform: InspectorPlatform,
    val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    val remoteLogger: RemoteLogger? = null,
    val delegate: InspectorDelegate = DefaultInspectorDelegate,
) {
    private companion object {
        const val RECENT_SEARCH_LIMIT = 20
        const val RECENT_FILTERS_LIMIT = 10
    }

    private val storage = SettingsStorage(store.settingsFileSystem, store.settingsDirectory)
    val exporter = Exporter(
        platform = platform,
        dispatcher = computeDispatcher,
        sessions = { store.snapshot.value.sessions },
        readBody = ::body,
        streamEvents = store::storedStreamEvents,
    )

    var settings by mutableStateOf(storage.load())
        private set
    var filters by mutableStateOf(ConsoleFilters())
    var selectedSessions by mutableStateOf(setOf(store.currentSessionId))
    var isOnlyErrors by mutableStateOf(false)
    var searchTerm by mutableStateOf("")
    var isSearching by mutableStateOf(false)
    var isSelecting by mutableStateOf(false)
    var selection by mutableStateOf(emptySet<String>())
    var collapsedSections by mutableStateOf(emptySet<String>())
    var sheet by mutableStateOf<InspectorSheet?>(null)
    var editedFilter by mutableStateOf<CustomFilter?>(null)
    var passcodeServer by mutableStateOf<RemoteServer?>(null)
    var isArchiveBroken by mutableStateOf(false)
    var isExportFailed by mutableStateOf(false)
    var detailsTab by mutableStateOf(DetailsTab.REQUEST)
    internal var viewerLink: ViewerLink? = null
    val remoteState: StateFlow<RemoteState> = remoteLogger?.state ?: MutableStateFlow(RemoteState())
    val routes = mutableStateListOf<InspectorRoute>()
    val isOverlayShown: Boolean
        get() = isArchiveBroken || isExportFailed || passcodeServer != null || editedFilter != null || sheet != null
    val canGoBack: Boolean
        get() = isOverlayShown || routes.isNotEmpty() || isSelecting || isSearching

    init {
        store.loadHistory()
    }

    fun open(route: InspectorRoute) {
        if (route is InspectorRoute.Task) detailsTab = DetailsTab.REQUEST
        routes += route
    }

    fun backButtonClicked(): Boolean {
        when {
            isArchiveBroken -> isArchiveBroken = false
            isExportFailed -> isExportFailed = false
            passcodeServer != null -> passcodeServer = null
            editedFilter != null -> editedFilter = null
            sheet != null -> sheetDismissed()
            routes.isNotEmpty() -> routes.removeAt(routes.lastIndex)
            isSelecting -> selectionDoneClicked()
            isSearching -> searchClosed()
            else -> return false
        }
        return true
    }

    fun updateSettings(transform: (ConsoleSettings) -> ConsoleSettings) {
        val updated = transform(settings)
        settings = updated
        store.execute { storage.save(updated) }
    }

    fun modeSelected(mode: ConsoleMode) = updateSettings { it.copy(mode = mode) }

    fun sortSelected(key: SortKey) = updateSettings { it.copy(sortKey = key) }

    fun orderSelected(isAscending: Boolean) = updateSettings { it.copy(isAscending = isAscending) }

    fun groupSelected(key: GroupKey?) {
        collapsedSections = emptySet()
        updateSettings { it.copy(groupKey = key) }
    }

    fun sheetDismissed() {
        if (sheet == InspectorSheet.FILTERS) saveRecentFilters()
        sheet = null
    }

    fun searchClosed() {
        rememberSearch()
        searchTerm = ""
        isSearching = false
    }

    fun rememberSearch() {
        val term = searchTerm.trim()
        if (term.isEmpty()) return
        updateSettings { current ->
            val entry = RecentSearch(term, current.searchOptions)
            current.copy(
                recentSearches = (listOf(entry) + current.recentSearches.filter { it.term != term })
                    .take(RECENT_SEARCH_LIMIT),
            )
        }
    }

    private fun saveRecentFilters() {
        val current = filters
        if (!current.isModified) return
        updateSettings { settings ->
            val entry = RecentFilters(current, Clock.System.now().toEpochMilliseconds())
            settings.copy(
                recentFilters = (listOf(entry) + settings.recentFilters.filter { it.filters != current })
                    .take(RECENT_FILTERS_LIMIT),
            )
        }
    }

    fun filtersResetClicked() {
        filters = ConsoleFilters()
    }

    fun selectionDoneClicked() {
        isSelecting = false
        selection = emptySet()
    }

    fun selectionToggled(id: String) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun query(snapshot: InspectorSnapshot): ConsoleQuery = ConsoleQuery(
        snapshot = snapshot,
        scope = ConsoleScope(
            mode = settings.mode,
            filters = filters,
            sessions = selectedSessions,
            isOnlyErrors = isOnlyErrors,
        ),
        sortKey = settings.sortKey,
        isAscending = settings.isAscending,
        groupKey = settings.groupKey,
        isCountingOtherSessions = searchTerm.isNotEmpty(),
    )

    fun searchEngine(): SearchEngine = SearchEngine(
        term = searchTerm,
        options = settings.searchOptions,
        scopes = settings.searchScopes,
        streamEvents = store::storedStreamEvents,
    ) { sessionId, body -> store.readBody(sessionId, body?.fileName) }

    fun body(
        task: NetworkTaskRecord,
        isRequest: Boolean,
    ): ByteArray? = store.readBody(task.sessionId, (if (isRequest) task.requestBody else task.responseBody)?.fileName)

    suspend fun openArchive(archive: PickedArchive) {
        val sessions = withContext(computeDispatcher) {
            val importer = ArchiveImporter(store, platform.fileSystem, platform.workDirectory)
            runCatching { importer.import(archive.file, archive.name) }
                .also { if (archive.isTemporary) platform.fileSystem.delete(archive.file, mustExist = false) }
                .getOrNull()
        }
        if (sessions == null) {
            isArchiveBroken = true
            return
        }
        selectedSessions = sessions
        filters = ConsoleFilters()
        updateSettings { it.copy(mode = ConsoleMode.ALL) }
        sheet = null
    }

    internal suspend fun exportSession(sessionId: String) {
        val snapshot = store.snapshot.value
        val session = snapshot.sessions.firstOrNull { it.id == sessionId } ?: return
        val entries = (
            snapshot.tasks.filter { it.sessionId == sessionId }.map { InspectorEntry.Task(it) } +
                snapshot.messages.filter { it.sessionId == sessionId }.map { InspectorEntry.Message(it) }
            ).sortedBy { it.createdAt }
        if (entries.isEmpty()) return
        try {
            exporter.shareSession(session, entries)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            isExportFailed = true
        }
    }

    fun serverSelected(server: RemoteServer) {
        if (server.isProtected && server.name != remoteState.value.selectedServer) {
            passcodeServer = server
        } else {
            remoteLogger?.connect(server)
        }
    }

    fun passcodeEntered(
        server: RemoteServer,
        passcode: String,
    ) {
        passcodeServer = null
        remoteLogger?.connect(server, passcode)
    }

    fun openOnMac(entry: InspectorEntry) {
        when (entry) {
            is InspectorEntry.Task -> remoteLogger?.open(entry.task)
            is InspectorEntry.Message -> remoteLogger?.open(entry.message)
        }
    }

    suspend fun share(
        entries: List<InspectorEntry>,
        format: ShareFormat,
    ) {
        if (entries.isEmpty()) return
        try {
            exporter.share(entries, format, Clock.System.now().toEpochMilliseconds())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            isExportFailed = true
        }
    }
}
