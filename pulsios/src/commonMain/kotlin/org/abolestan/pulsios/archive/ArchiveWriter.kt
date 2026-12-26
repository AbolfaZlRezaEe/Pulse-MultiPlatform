package org.abolestan.pulsios.archive

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.compression.LzfseEncoder
import org.abolestan.pulsios.export.streamTranscript
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.DecodingErrorRecord
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.TransactionRecord
import kotlin.time.Clock
import kotlin.uuid.Uuid

internal class ArchiveWriter(
    private val fileSystem: FileSystem,
    private val temporaryDirectory: Path,
    private val templates: ArchiveTemplates,
    private val readBody: (NetworkTaskRecord, Boolean) -> ByteArray?,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    private companion object {
        const val INLINE_LIMIT = 16_384
        const val MILLIS = 1000.0
        const val DEFAULT_TIMEOUT = 60
        const val TRANSCRIPT_TYPE = "text/plain; charset=utf-8"
    }

    private val driver = BundledSQLiteDriver()

    fun write(
        sessions: List<SessionRecord>,
        tasks: List<NetworkTaskRecord>,
        messages: List<LogMessageRecord>,
    ): ByteArray {
        val id = Uuid.random().toString()
        val archiveFile = temporaryDirectory / "$id.archive"
        val storeFile = temporaryDirectory / "$id.store"
        fileSystem.createDirectories(temporaryDirectory)
        return try {
            fileSystem.write(archiveFile) { write(templates.archive) }
            fileSystem.write(storeFile) { write(templates.store) }
            driver.open(archiveFile.toString()).use { connection ->
                transaction(connection) {
                    fillArchive(connection, storeFile, id, sessions, tasks, messages)
                }
            }
            fileSystem.read(archiveFile) { readByteArray() }
        } finally {
            fileSystem.delete(archiveFile, mustExist = false)
            fileSystem.delete(storeFile, mustExist = false)
        }
    }

    private fun transaction(
        connection: SQLiteConnection,
        block: () -> Unit,
    ) {
        connection.execSQL("BEGIN")
        block()
        connection.execSQL("COMMIT")
    }

    private fun fillArchive(
        connection: SQLiteConnection,
        storeFile: Path,
        id: String,
        sessions: List<SessionRecord>,
        tasks: List<NetworkTaskRecord>,
        messages: List<LogMessageRecord>,
    ) {
        val table = PulseTable(connection, "ZPULSEBLOBENTITY", 1)
        val blobs = ArchiveBlobs(table, INLINE_LIMIT)
        driver.open(storeFile.toString()).use { store ->
            transaction(store) { StoreTables(store, table).fill(blobs, sessions, tasks, messages) }
        }
        val database = fileSystem.read(storeFile) { readByteArray() }
        val info = ArchiveInfo(
            storeId = id,
            session = sessions.firstOrNull(),
            messageCount = messages.size,
            taskCount = tasks.size,
            blobCount = blobs.count,
            blobsSize = blobs.size,
            totalSize = database.size + blobs.size,
            createdAt = Clock.System.now().toEpochMilliseconds(),
        )
        table.insert(mapOf("ZKEY" to PulseFormat.INFO_KEY, "ZDATA" to info.json().encodeToByteArray()))
        table.insert(mapOf("ZKEY" to PulseFormat.DATABASE_KEY, "ZDATA" to LzfseEncoder().encode(database)))
        table.finish()
    }

    private inner class StoreTables(
        connection: SQLiteConnection,
        private val archive: PulseTable,
    ) {
        private val blobTable = PulseTable(connection, "ZLOGGERBLOBHANDLEENTITY", 1)
        private val messageTable = PulseTable(connection, "ZLOGGERMESSAGEENTITY", 2)
        private val sessionTable = PulseTable(connection, "ZLOGGERSESSIONENTITY", 3)
        private val requestTable = PulseTable(connection, "ZNETWORKREQUESTENTITY", 4)
        private val responseTable = PulseTable(connection, "ZNETWORKRESPONSEENTITY", 5)
        private val taskTable = PulseTable(connection, "ZNETWORKTASKENTITY", 6)
        private val transactionTable = PulseTable(connection, "ZNETWORKTRANSACTIONMETRICSENTITY", 8)

        fun fill(
            blobs: ArchiveBlobs,
            sessions: List<SessionRecord>,
            tasks: List<NetworkTaskRecord>,
            messages: List<LogMessageRecord>,
        ) {
            sessions.forEach(::add)
            messages.forEach(::add)
            tasks.forEach { add(it, blobs) }
            blobs.store(blobTable)
            listOf(
                blobTable,
                messageTable,
                sessionTable,
                requestTable,
                responseTable,
                taskTable,
                transactionTable,
            ).forEach(PulseTable::finish)
        }

        private fun add(session: SessionRecord) = sessionTable.insert(
            mapOf(
                "ZCREATEDAT" to PulseFormat.date(session.createdAt),
                "ZVERSION" to session.appVersion.substringBefore(" ("),
                "ZBUILD" to session.appVersion.substringAfter(" (", "").removeSuffix(")"),
                "ZID" to uuid(session.id),
            ),
        )

        private fun add(message: LogMessageRecord) = messageTable.insert(
            messageRow(
                sessionId = message.sessionId,
                createdAt = message.createdAt,
                level = message.level,
                label = message.label,
                text = message.text,
                line = message.line.toLong(),
                file = message.file,
                function = message.function,
                metadata = message.metadata,
                isPinned = message.isPinned,
                task = null,
            ),
        )

        private fun messageRow(
            sessionId: String,
            createdAt: Long,
            level: LogLevel,
            label: String,
            text: String,
            line: Long,
            file: String,
            function: String,
            metadata: Map<String, String>,
            isPinned: Boolean,
            task: Long?,
        ): Map<String, Any?> = mapOf(
            "ZISPINNED" to isPinned,
            "ZLEVEL" to PulseFormat.level(level),
            "ZLINE" to line,
            "ZTASK" to task,
            "ZCREATEDAT" to PulseFormat.date(createdAt),
            "ZFILE" to file,
            "ZFUNCTION" to function,
            "ZLABEL" to label,
            "ZRAWMETADATA" to PulseFormat.keyValueText(metadata).orEmpty(),
            "ZTEXT" to text,
            "ZSESSION" to uuid(sessionId),
        )

        private fun add(
            task: NetworkTaskRecord,
            blobs: ArchiveBlobs,
        ) {
            val id = taskTable.count + 1
            val message = messageTable.insert(
                messageRow(
                    sessionId = task.sessionId,
                    createdAt = task.createdAt,
                    level = if (task.state == TaskState.FAILURE) LogLevel.ERROR else LogLevel.DEBUG,
                    label = PulseFormat.NETWORK_LABEL,
                    text = task.url,
                    line = PulseFormat.state(task.state),
                    file = "",
                    function = "",
                    metadata = emptyMap(),
                    isPinned = task.isPinned,
                    task = id,
                ),
            )
            val url = UrlParts(task.url)
            val transcript = archiveStream(task)
            val error = task.error
            val originalRequest = add(task.originalRequest)
            taskTable.insert(
                mapOf(
                    "ZERRORCODE" to (error?.code ?: 0),
                    "ZISFROMCACHE" to task.isFromCache,
                    "ZISMOCKED" to false,
                    "ZISPINNED" to task.isPinned,
                    "ZREDIRECTCOUNT" to (task.metrics?.redirectCount ?: 0),
                    "ZREQUESTBODYSIZE" to task.requestBodySize,
                    "ZREQUESTSTATE" to PulseFormat.state(task.state),
                    "ZRESPONSEBODYSIZE" to (transcript?.size ?: task.responseBodySize),
                    "ZSTATUSCODE" to task.statusCode,
                    "ZTASKTYPE" to PulseFormat.taskType(task.taskType),
                    "ZCURRENTREQUEST" to (task.currentRequest?.let(::add) ?: originalRequest),
                    "ZMESSAGE" to message,
                    "ZORIGINALREQUEST" to originalRequest,
                    "ZREQUESTBODY" to blobs.add(readBody(task, true), task.requestBody),
                    "ZRESPONSE" to task.response?.let(::add),
                    "ZRESPONSEBODY" to blobs.add(
                        data = transcript ?: readBody(task, false),
                        body = if (transcript == null) task.responseBody else transcriptBody(transcript),
                    ),
                    "ZCREATEDAT" to PulseFormat.date(task.createdAt),
                    "ZDURATION" to task.durationMillis / MILLIS,
                    "ZSTARTDATE" to PulseFormat.date(task.metrics?.taskStart ?: task.createdAt),
                    "ZERRORDEBUGDESCRIPTION" to error?.description,
                    "ZERRORDOMAIN" to error?.domain,
                    "ZHOST" to url.host,
                    "ZHTTPMETHOD" to task.method,
                    "ZPATH" to url.path,
                    "ZRESPONSECONTENTTYPE" to if (transcript == null) task.response?.contentType else TRANSCRIPT_TYPE,
                    "ZURL" to task.url,
                    "ZSESSION" to uuid(task.sessionId),
                    "ZTASKID" to uuid(task.id),
                    "ZUNDERLYINGERROR" to error?.decodingError?.let(::underlyingError),
                ),
            )
            task.metrics?.transactions?.forEachIndexed { index, transaction -> add(transaction, index, id) }
        }

        private fun archiveStream(task: NetworkTaskRecord): ByteArray? {
            val summary = task.stream ?: return null
            val events = streamEvents(task)
            val transcript = if (task.responseBody == null && events.isNotEmpty()) {
                streamTranscript(events).text.encodeToByteArray()
            } else {
                null
            }
            val stream = StreamArchive(
                summary = summary,
                events = events,
                isTranscriptBody = transcript != null,
            )
            val data = Json.encodeToString(StreamArchive.serializer(), stream).encodeToByteArray()
            archive.insert(
                mapOf(
                    "ZKEY" to StreamArchive.key(task.id.lowercase()),
                    "ZDATA" to LzfseEncoder().encode(data),
                ),
            )
            return transcript
        }

        private fun transcriptBody(transcript: ByteArray): BodyRecord = BodyRecord(
            fileName = "",
            size = transcript.size.toLong(),
            contentType = TRANSCRIPT_TYPE,
        )

        private fun underlyingError(error: DecodingErrorRecord): ByteArray =
            DecodingErrorJson.encode(error).toString().encodeToByteArray()

        private fun add(request: RequestRecord): Long = requestTable.insert(
            mapOf(
                "ZALLOWSCELLULARACCESS" to true,
                "ZALLOWSCONSTRAINEDNETWORKACCESS" to true,
                "ZALLOWSEXPENSIVENETWORKACCESS" to true,
                "ZHTTPSHOULDHANDLECOOKIES" to true,
                "ZHTTPSHOULDUSEPIPELINING" to false,
                "ZRAWCACHEPOLICY" to 0,
                "ZTIMEOUTINTERVAL" to DEFAULT_TIMEOUT,
                "ZHTTPHEADERS" to PulseFormat.keyValueText(request.headers).orEmpty(),
                "ZHTTPMETHOD" to request.method,
                "ZURL" to request.url,
            ),
        )

        private fun add(response: ResponseRecord): Long = responseTable.insert(
            mapOf(
                "ZSTATUSCODE" to response.statusCode,
                "ZHTTPHEADERS" to PulseFormat.keyValueText(response.headers).orEmpty(),
            ),
        )

        private fun add(
            transaction: TransactionRecord,
            index: Int,
            task: Long,
        ) {
            val timing = transaction.timing
            val transfer = transaction.transferSize
            transactionTable.insert(
                mapOf(
                    "ZINDEX" to index,
                    "ZISCELLULAR" to transaction.isCellular,
                    "ZISCONSTRAINED" to transaction.isConstrained,
                    "ZISEXPENSIVE" to transaction.isExpensive,
                    "ZISMULTIPATH" to transaction.isMultipath,
                    "ZISPROXYCONNECTION" to transaction.isProxyConnection,
                    "ZISREUSEDCONNECTION" to transaction.isReusedConnection,
                    "ZLOCALPORT" to transaction.localPort,
                    "ZRAWFETCHTYPE" to PulseFormat.fetchType(transaction.fetchType),
                    "ZRAWNEGOTIATEDTLSCIPHERSUITE" to TlsCodes.suite(transaction.tlsCipherSuite),
                    "ZRAWNEGOTIATEDTLSPROTOCOLVERSION" to TlsCodes.version(transaction.tlsVersion),
                    "ZREMOTEPORT" to transaction.remotePort,
                    "ZREQUESTBODYBYTESBEFOREENCODING" to transfer.requestBodyBytesBeforeEncoding,
                    "ZREQUESTBODYBYTESSENT" to transfer.requestBodyBytesSent,
                    "ZREQUESTHEADERBYTESSENT" to transfer.requestHeaderBytesSent,
                    "ZRESPONSEBODYBYTESAFTERDECODING" to transfer.responseBodyBytesAfterDecoding,
                    "ZRESPONSEBODYBYTESRECEIVED" to transfer.responseBodyBytesReceived,
                    "ZRESPONSEHEADERBYTESRECEIVED" to transfer.responseHeaderBytesReceived,
                    "ZREQUEST" to add(transaction.request),
                    "ZRESPONSE" to transaction.response?.let(::add),
                    "Z6TRANSACTIONS" to task,
                    "ZCONNECTENDDATE" to timing.connectEnd?.let(PulseFormat::date),
                    "ZCONNECTSTARTDATE" to timing.connectStart?.let(PulseFormat::date),
                    "ZDOMAINLOOKUPENDDATE" to timing.domainLookupEnd?.let(PulseFormat::date),
                    "ZDOMAINLOOKUPSTARTDATE" to timing.domainLookupStart?.let(PulseFormat::date),
                    "ZFETCHSTARTDATE" to timing.fetchStart?.let(PulseFormat::date),
                    "ZREQUESTENDDATE" to timing.requestEnd?.let(PulseFormat::date),
                    "ZREQUESTSTARTDATE" to timing.requestStart?.let(PulseFormat::date),
                    "ZRESPONSEENDDATE" to timing.responseEnd?.let(PulseFormat::date),
                    "ZRESPONSESTARTDATE" to timing.responseStart?.let(PulseFormat::date),
                    "ZSECURECONNECTIONENDDATE" to timing.secureConnectionEnd?.let(PulseFormat::date),
                    "ZSECURECONNECTIONSTARTDATE" to timing.secureConnectionStart?.let(PulseFormat::date),
                    "ZLOCALADDRESS" to transaction.localAddress,
                    "ZNETWORKPROTOCOL" to transaction.networkProtocol,
                    "ZREMOTEADDRESS" to transaction.remoteAddress,
                ),
            )
        }
    }

    private fun uuid(id: String): ByteArray = Uuid.parseOrNull(id)?.toByteArray() ?: id.encodeToByteArray().copyOf(16)
}
