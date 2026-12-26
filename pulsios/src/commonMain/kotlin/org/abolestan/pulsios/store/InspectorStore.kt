package org.abolestan.pulsios.store

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use
import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamSummary
import org.abolestan.pulsios.model.TaskState
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.uuid.Uuid

/**
 * Stores sessions, requests and log messages in files.
 *
 * Changes are queued and run one by one on the store's [CoroutineDispatcher], so changes are not done when the call that
 * makes them returns. Observe [snapshot], or wait with [awaitIdle].
 */
@InternalPulsiosApi
class InspectorStore internal constructor(
    private val fileSystem: FileSystem,
    private val rootDirectory: Path,
    private val sessionLock: SessionLock,
    private val session: SessionRecord,
    dispatcher: CoroutineDispatcher,
    internal val configuration: StoreConfiguration = StoreConfiguration(),
) {
    private companion object {
        const val EVENT_BUFFER = 1_024
        const val BODIES_DIRECTORY = "bodies"
        const val STREAMS_DIRECTORY = "streams"
        const val STREAM_EXTENSION = ".jsonl"
        const val SWEEP_STEPS = 20
        val PUBLISH_INTERVAL = 250.milliseconds
        val MAINTENANCE_DELAY = 10.seconds
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }
    private val files = StoreFiles(fileSystem, rootDirectory, json)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val operations = Channel<() -> Unit>(Channel.UNLIMITED)
    private val tasks = LinkedHashMap<String, NetworkTaskRecord>()
    private val messages = LinkedHashMap<String, LogMessageRecord>()
    private val sessions = LinkedHashMap<String, SessionRecord>()
    private val journals = mutableMapOf<String, BufferedSink>()
    private val streams = mutableMapOf<String, StreamJournal>()
    private val _snapshot = MutableStateFlow(InspectorSnapshot(currentSessionId = session.id))
    /** The loaded records, updated at most every 250 ms. */
    val snapshot: StateFlow<InspectorSnapshot> = _snapshot.asStateFlow()
    private val _events = MutableSharedFlow<InspectorEvent>(
        extraBufferCapacity = EVENT_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    /** New and finished records as they happen. Slow collectors lose the oldest events. */
    internal val events: SharedFlow<InspectorEvent> = _events.asSharedFlow()
    /** The id of the session of this run. */
    internal val currentSessionId: String = session.id
    /** The file system of [settingsDirectory]. */
    internal val settingsFileSystem: FileSystem = fileSystem
    /** The root directory of the store. */
    internal val settingsDirectory: Path = rootDirectory
    private val mirroredEventIndexes = HashMap<String, Long>()
    internal var resumesCurrentSession = false
    internal var isCurrentSessionHidden = false
    private var storedBytes = 0L
    private var sweepThreshold = configuration.sizeLimit
    private var isSwept = false
    private var isHistoryLoaded = false
    private var isDirty = false
    private var publishedAt = TimeSource.Monotonic.markNow() - PUBLISH_INTERVAL

    init {
        post(::openCurrentSession)
        scope.launch {
            while (true) {
                nextOperation()?.let { runCatching(it) }
                if (isDirty && publishedAt.elapsedNow() >= PUBLISH_INTERVAL) publish()
            }
        }
        scope.launch {
            delay(MAINTENANCE_DELAY)
            post(::sweepOnce)
        }
    }

    /** Loads earlier sessions into [snapshot]. The inspector calls it when it opens. */
    internal fun loadHistory() = post {
        if (isHistoryLoaded) return@post
        isHistoryLoaded = true
        sweepOnce()
        loadSessions()
    }

    /** Runs [operation] on the store queue. */
    internal fun execute(operation: () -> Unit) = post(operation)

    /** Adds a request. */
    internal fun addTask(create: () -> NetworkTaskRecord) = post {
        val task = create()
        putTask(task)
        _events.tryEmit(InspectorEvent.TaskCreated(task))
    }

    /** Changes the request with [id], if it exists. */
    internal fun updateTask(
        id: String,
        transform: (NetworkTaskRecord) -> NetworkTaskRecord,
    ) = post {
        tasks[id]?.let { updateTaskNow(transform(it)) }
    }

    /** Sets the progress of the request with [id]. */
    internal fun updateProgress(
        id: String,
        completed: Long,
        total: Long,
    ) = post {
        tasks[id]?.let {
            val updated = it.copy(completedUnitCount = completed, totalUnitCount = total)
            tasks[id] = updated
            isDirty = true
            _events.tryEmit(InspectorEvent.TaskProgress(updated))
        }
    }

    /** The newest request of this session matching [predicate]. Call it only inside [execute]. */
    internal fun latestTask(predicate: (NetworkTaskRecord) -> Boolean): NetworkTaskRecord? =
        tasks.values.lastOrNull { it.sessionId == currentSessionId && predicate(it) }

    /** Appends events to the stream of the request with [id]. */
    internal fun addStreamEvents(
        id: String,
        create: (firstIndex: Long) -> List<StreamEventRecord>,
    ) = post {
        val task = tasks[id] ?: return@post
        val summary = task.stream ?: return@post
        val events = create(summary.eventCount)
        if (events.isEmpty()) return@post
        val updated = task.copy(stream = events.fold(summary, StreamSummary::adding))
        if (task.state != TaskState.PENDING) {
            streamSink(task).use { sink -> events.forEach { write(sink, it) } }
            putTask(updated)
            return@post
        }
        val journal = streams.getOrPut(id) { StreamJournal(streamSink(task)) }
        events.forEach {
            write(journal.sink, it)
            journal.add(it)
        }
        val isOverLimit = journal.events.size > configuration.streamEventLimit ||
            journal.size > configuration.streamSizeLimit
        if (isOverLimit) trimStream(task, journal)
        tasks[id] = updated.copy(
            stream = updated.stream?.copy(droppedCount = updated.stream.eventCount - journal.events.size),
        )
        isDirty = true
    }

    /** The events of a stream request. */
    suspend fun streamEvents(task: NetworkTaskRecord): List<StreamEventRecord> {
        if (task.stream == null) return emptyList()
        val open = CompletableDeferred<List<StreamEventRecord>?>()
        post { open.complete(streams[task.id]?.events?.toList()) }
        return open.await() ?: storedStreamEvents(task)
    }

    /** Reads the saved events of a stream request. Blocks on file access. */
    internal fun storedStreamEvents(task: NetworkTaskRecord): List<StreamEventRecord> {
        if (task.stream == null) return emptyList()
        val events = mutableListOf<StreamEventRecord>()
        runCatching { files.readJournal(streamFile(task), StreamEventRecord.serializer(), events::add) }
        return events
    }

    private fun streamFile(task: NetworkTaskRecord): Path =
        sessionDirectory(task.sessionId) / STREAMS_DIRECTORY / (task.id + STREAM_EXTENSION)

    private fun streamSink(task: NetworkTaskRecord): BufferedSink {
        val file = streamFile(task)
        file.parent?.let(fileSystem::createDirectories)
        return fileSystem.appendingSink(file).buffer()
    }

    private fun write(
        sink: BufferedSink,
        event: StreamEventRecord,
    ) {
        val line = json.encodeToString(StreamEventRecord.serializer(), event)
        sink.writeUtf8(line).writeByte('\n'.code)
        bytesStored(line.length + 1L)
    }

    private fun trimStream(
        task: NetworkTaskRecord,
        journal: StreamJournal,
    ) {
        val file = streamFile(task)
        journal.sink.close()
        storedBytes -= fileSystem.metadataOrNull(file)?.size ?: 0
        journal.dropOldestHalf()
        fileSystem.delete(file, mustExist = false)
        journal.sink = streamSink(task)
        journal.events.forEach { write(journal.sink, it) }
    }

    private fun closeStream(id: String) {
        streams.remove(id)?.let { runCatching(it.sink::close) }
    }

    /** Saves [task] at once. Call it only inside [execute]. */
    internal fun updateTaskNow(task: NetworkTaskRecord) {
        if (task.state != TaskState.PENDING) closeStream(task.id)
        putTask(task)
        if (task.state != TaskState.PENDING) _events.tryEmit(InspectorEvent.TaskCompleted(task))
    }

    /** Adds a log message. */
    internal fun addMessage(create: () -> LogMessageRecord) = post {
        val message = create()
        putMessage(message)
        _events.tryEmit(InspectorEvent.MessageStored(message))
    }

    /** Writes a body file. Blocks, so call it inside [execute]. */
    internal fun writeBody(
        sessionId: String,
        fileName: String,
        data: ByteArray,
    ) {
        fileSystem.write(sessionDirectory(sessionId) / BODIES_DIRECTORY / fileName) { write(data) }
        bytesStored(data.size.toLong())
    }

    private fun bytesStored(count: Long) {
        storedBytes += count
        if (storedBytes <= sweepThreshold) return
        sweepThreshold = Long.MAX_VALUE
        sweepSessions()
        if (storedBytes > configuration.sizeLimit) trimCurrentSession()
        sweepThreshold = maxOf(configuration.sizeLimit, storedBytes + configuration.sizeLimit / SWEEP_STEPS)
    }

    /** Reads a body file, or returns `null`. Blocks on file access. */
    fun readBody(
        sessionId: String,
        fileName: String?,
    ): ByteArray? {
        if (fileName == null) return null
        val file = sessionDirectory(sessionId) / BODIES_DIRECTORY / fileName
        return runCatching { fileSystem.read(file) { readByteArray() } }.getOrNull()
    }

    /** Pins or unpins a request or message. */
    internal fun setPinned(
        id: String,
        isPinned: Boolean,
    ) = post {
        tasks[id]?.let { putTask(it.copy(isPinned = isPinned)) }
        messages[id]?.let { putMessage(it.copy(isPinned = isPinned)) }
    }

    /** Saves a session read from a file under a new id, and returns that id. Blocks on file access. */
    internal fun importSession(
        session: SessionRecord,
        tasks: List<NetworkTaskRecord>,
        messages: List<LogMessageRecord>,
        readBody: (String) -> ByteArray?,
        streamEvents: (String) -> List<StreamEventRecord> = { emptyList() },
    ): String {
        val id = newId()
        val directory = sessionDirectory(id)
        val imported = session.copy(id = id, importedAt = Clock.System.now().toEpochMilliseconds())
        val importedTasks = tasks.map { it.copy(sessionId = id).interrupted() }
        val importedMessages = messages.map { it.copy(sessionId = id) }
        fileSystem.createDirectories(directory / BODIES_DIRECTORY)
        importedTasks.flatMap { listOfNotNull(it.requestBody, it.responseBody) }.forEach { body ->
            readBody(body.fileName)?.let { data ->
                fileSystem.write(directory / BODIES_DIRECTORY / body.fileName) { write(data) }
            }
        }
        files.writeJournal(directory / StoreFiles.TASKS_JOURNAL, NetworkTaskRecord.serializer(), importedTasks)
        files.writeJournal(directory / StoreFiles.MESSAGES_JOURNAL, LogMessageRecord.serializer(), importedMessages)
        importedTasks.filter { it.stream != null }.forEach { task ->
            fileSystem.createDirectories(directory / STREAMS_DIRECTORY)
            files.writeJournal(streamFile(task), StreamEventRecord.serializer(), streamEvents(task.id))
        }
        fileSystem.write(directory / StoreFiles.SESSION_FILE) {
            writeUtf8(json.encodeToString(SessionRecord.serializer(), imported))
        }
        post {
            sessions[id] = imported
            importedTasks.forEach { this.tasks[it.id] = it }
            importedMessages.forEach { this.messages[it.id] = it }
            isDirty = true
            bytesStored(files.directorySize(directory))
        }
        return id
    }

    /** Deletes the stored records. */
    internal fun removeAll() = post {
        sessions.keys.toList().forEach(::removeSessionContents)
    }

    /** Deletes the sessions with these ids. */
    internal fun removeSessions(ids: Set<String>) = post {
        ids.forEach(::removeSessionContents)
    }

    /** Counts and sizes of the store. Blocks on file access. */
    internal fun info(): StoreInfo {
        val current = _snapshot.value
        val bodies = current.tasks.sumOf { (it.requestBody?.size ?: 0) + (it.responseBody?.size ?: 0) }
        return StoreInfo(
            createdAt = current.sessions.minOfOrNull { it.createdAt } ?: session.createdAt,
            messageCount = current.messages.size,
            taskCount = current.tasks.size,
            blobsSize = bodies,
            totalSize = files.directorySize(rootDirectory),
            sizeLimit = configuration.sizeLimit,
        )
    }

    /** Waits until the queued changes are written and published. */
    suspend fun awaitIdle() {
        val done = CompletableDeferred<Unit>()
        post {
            flushJournals()
            publish()
            done.complete(Unit)
        }
        done.await()
    }

    internal fun mirrorTask(task: NetworkTaskRecord) = post {
        val current = tasks[task.id]
        val updated = task.copy(
            sessionId = currentSessionId,
            requestBody = task.requestBody ?: current?.requestBody,
            responseBody = task.responseBody ?: current?.responseBody,
            isPinned = current?.isPinned ?: false,
        )
        if (updated != current) putTask(updated)
    }

    internal fun mirrorMessage(message: LogMessageRecord) = post {
        val updated = message.copy(
            sessionId = currentSessionId,
            isPinned = messages[message.id]?.isPinned ?: false,
        )
        if (updated != messages[message.id]) putMessage(updated)
    }

    internal fun mirrorBody(
        fileName: String,
        data: ByteArray,
    ) = post {
        fileSystem.createDirectories(sessionDirectory(currentSessionId) / BODIES_DIRECTORY)
        writeBody(currentSessionId, fileName, data)
    }

    internal fun mirrorStreamEvents(
        taskId: String,
        events: List<StreamEventRecord>,
    ) = post {
        val file = sessionDirectory(currentSessionId) / STREAMS_DIRECTORY / (taskId + STREAM_EXTENSION)
        val last = mirroredEventIndexes[taskId] ?: run {
            var stored = -1L
            runCatching { files.readJournal(file, StreamEventRecord.serializer()) { stored = it.index } }
            stored
        }
        val added = events.filter { it.index > last }
        if (added.isEmpty()) return@post
        file.parent?.let(fileSystem::createDirectories)
        fileSystem.appendingSink(file).buffer().use { sink -> added.forEach { write(sink, it) } }
        mirroredEventIndexes[taskId] = added.last().index
        isDirty = true
    }

    internal fun shutdown(): Job {
        post {
            closeJournals()
            sessionLock.release(sessionDirectory(currentSessionId) / StoreFiles.LOCK_FILE)
            scope.cancel()
        }
        return scope.coroutineContext.job
    }

    /** Closes the open files and releases the lock of the current session. */
    internal fun close() = post {
        closeJournals()
        sessionLock.release(sessionDirectory(currentSessionId) / StoreFiles.LOCK_FILE)
    }

    /** A new unique id. */
    internal fun newId(): String = Uuid.random().toString()

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun nextOperation(): (() -> Unit)? {
        operations.tryReceive().getOrNull()?.let { return it }
        flushJournals()
        val untilPublish = PUBLISH_INTERVAL - publishedAt.elapsedNow()
        return select {
            operations.onReceive { it }
            if (isDirty) onTimeout(untilPublish.coerceAtLeast(Duration.ZERO)) { null }
        }
    }

    private fun flushJournals() {
        journals.values.forEach { runCatching(it::flush) }
        streams.values.forEach { runCatching(it.sink::flush) }
    }

    private fun post(operation: () -> Unit) {
        operations.trySend(operation)
    }

    private fun publish() {
        isDirty = false
        flushJournals()
        publishedAt = TimeSource.Monotonic.markNow()
        _snapshot.value = InspectorSnapshot(
            currentSessionId = currentSessionId,
            sessions = sessions.values
                .filterNot { isCurrentSessionHidden && it.id == currentSessionId }
                .sortedByDescending { it.createdAt },
            tasks = tasks.values.toList(),
            messages = messages.values.toList(),
        )
    }

    private fun sessionDirectory(id: String): Path = rootDirectory / StoreFiles.SESSIONS_DIRECTORY / id

    private fun openCurrentSession() {
        val directory = sessionDirectory(currentSessionId)
        fileSystem.createDirectories(directory / BODIES_DIRECTORY)
        sessionLock.acquire(directory / StoreFiles.LOCK_FILE)
        fileSystem.write(directory / StoreFiles.SESSION_FILE) {
            writeUtf8(json.encodeToString(SessionRecord.serializer(), session))
        }
        sessions[currentSessionId] = session
        isDirty = true
    }

    private fun putTask(task: NetworkTaskRecord) {
        tasks[task.id] = task
        isDirty = true
        append(task.sessionId, StoreFiles.TASKS_JOURNAL, json.encodeToString(NetworkTaskRecord.serializer(), task))
    }

    private fun putMessage(message: LogMessageRecord) {
        messages[message.id] = message
        isDirty = true
        append(message.sessionId, StoreFiles.MESSAGES_JOURNAL, json.encodeToString(LogMessageRecord.serializer(), message))
    }

    private fun append(
        sessionId: String,
        journal: String,
        record: String,
    ) {
        val file = sessionDirectory(sessionId) / journal
        bytesStored(record.length + 1L)
        if (sessionId != currentSessionId) {
            fileSystem.appendingSink(file).buffer().use { it.writeUtf8(record).writeByte('\n'.code) }
            return
        }
        journals.getOrPut(journal) { fileSystem.appendingSink(file).buffer() }
            .writeUtf8(record)
            .writeByte('\n'.code)
    }

    private fun closeJournals() {
        journals.values.forEach { runCatching(it::close) }
        journals.clear()
        streams.keys.toList().forEach(::closeStream)
    }

    private fun loadSessions() {
        val loaded = SessionLoader(files, sessionLock, ::storedStreamEvents)
            .load(
                directories = files.storedSessionDirectories()
                    .filter { resumesCurrentSession || it.name != currentSessionId },
                liveSessionId = currentSessionId.takeIf { resumesCurrentSession },
            )
        loaded.sessions.forEach { sessions[it.id] = it }
        val currentTasks = tasks.values.toList()
        val currentMessages = messages.values.toList()
        tasks.clear()
        messages.clear()
        (loaded.tasks + currentTasks).forEach { tasks[it.id] = it }
        (loaded.messages + currentMessages).forEach { messages[it.id] = it }
        isDirty = true
    }

    private fun sweepOnce() {
        if (isSwept) return
        isSwept = true
        sweepSessions()
    }

    private fun sweepSessions() {
        val now = Clock.System.now().toEpochMilliseconds()
        val stored = files.storedSessionDirectories()
            .filter { it.name != currentSessionId && !sessionLock.isHeldElsewhere(it / StoreFiles.LOCK_FILE) }
        stored.filter { files.isOrphan(it) || fileSystem.exists(it / StoreFiles.SESSION_FILE) && files.isEmptySession(it) }.forEach {
            fileSystem.deleteRecursively(it, mustExist = false)
            forgetSession(it.name)
        }
        val removable = stored
            .mapNotNull { directory ->
                files.readSession(directory)?.let { directory to (it.importedAt ?: it.createdAt) }
            }
            .sortedBy { it.second }
        storedBytes = files.directorySize(rootDirectory)
        removable.forEach { (directory, createdAt) ->
            val isExpired = now - createdAt > configuration.maxAgeMillis
            if (isExpired || storedBytes > configuration.sizeLimit) {
                storedBytes -= files.directorySize(directory)
                fileSystem.deleteRecursively(directory)
                forgetSession(directory.name)
            }
        }
    }

    private fun trimCurrentSession() {
        val target = configuration.sizeLimit / 4 * 3
        val stored = tasks.values.filter {
            it.sessionId == currentSessionId && !it.isPinned &&
                (it.requestBody != null || it.responseBody != null || hasFinishedStream(it))
        }
        for (task in stored) {
            if (storedBytes <= target) return
            listOfNotNull(task.requestBody, task.responseBody).forEach { body ->
                fileSystem.delete(sessionDirectory(task.sessionId) / BODIES_DIRECTORY / body.fileName, mustExist = false)
                storedBytes -= body.size
            }
            if (hasFinishedStream(task)) {
                val file = streamFile(task)
                storedBytes -= fileSystem.metadataOrNull(file)?.size ?: 0
                fileSystem.delete(file, mustExist = false)
            }
            putTask(
                task.copy(
                    requestBody = null,
                    responseBody = null,
                    stream = task.stream?.copy(isRemoved = task.stream.isRemoved || hasFinishedStream(task)),
                ),
            )
        }
    }

    private fun hasFinishedStream(task: NetworkTaskRecord): Boolean =
        task.stream?.isRemoved == false && task.state != TaskState.PENDING

    private fun removeSessionContents(id: String) {
        val directory = sessionDirectory(id)
        if (id == currentSessionId) {
            closeJournals()
            listOf(StoreFiles.TASKS_JOURNAL, StoreFiles.MESSAGES_JOURNAL).forEach { fileSystem.delete(directory / it, mustExist = false) }
            fileSystem.deleteRecursively(directory / BODIES_DIRECTORY, mustExist = false)
            fileSystem.createDirectories(directory / BODIES_DIRECTORY)
            fileSystem.deleteRecursively(directory / STREAMS_DIRECTORY, mustExist = false)
            tasks.values.removeAll { it.sessionId == id }
            messages.values.removeAll { it.sessionId == id }
            isDirty = true
            return
        }
        if (sessionLock.isHeldElsewhere(directory / StoreFiles.LOCK_FILE)) return
        fileSystem.deleteRecursively(directory, mustExist = false)
        forgetSession(id)
    }

    private fun forgetSession(id: String) {
        isDirty = true
        sessions.remove(id)
        tasks.values.removeAll { it.sessionId == id }
        messages.values.removeAll { it.sessionId == id }
    }
}
