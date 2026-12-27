package org.abolestan.pulsios.archive

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import okio.ByteString.Companion.toByteString
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.compression.LzfseDecoder
import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.DecodingErrorRecord
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.TimingRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.model.TransferSizeRecord
import kotlin.uuid.Uuid

internal class ArchiveReader(
    private val fileSystem: FileSystem,
    private val temporaryDirectory: Path,
    private val source: Path,
) : AutoCloseable {
    private companion object {
        const val MILLIS = 1000
        const val ROW_LIMIT = 500_000
        const val DECODING_FAILED = "Decoding Failed"
    }

    private val driver = BundledSQLiteDriver()
    private val isPackage = fileSystem.metadata(source).isDirectory
    private val archive: SQLiteConnection? = if (isPackage) null else driver.open(source.toString())
    private val storeFile = temporaryDirectory / "${Uuid.random()}.store"
    private val store: SQLiteConnection
    private val json = Json { ignoreUnknownKeys = true }
    private val bodies = mutableMapOf<String, Long>()
    private val streams = mutableMapOf<String, List<StreamEventRecord>>()

    init {
        try {
            fileSystem.createDirectories(temporaryDirectory)
            if (isPackage) {
                listOf("", "-wal").forEach { suffix ->
                    val file = source / (PulseFormat.PACKAGE_DATABASE + suffix)
                    if (fileSystem.exists(file)) fileSystem.copy(file, storeFile.parent!! / (storeFile.name + suffix))
                }
            } else {
                val database = checkNotNull(archived(PulseFormat.DATABASE_KEY)) { "The file is not a Pulsios archive" }
                fileSystem.write(storeFile) { write(LzfseDecoder().decode(database)) }
            }
            store = driver.open(storeFile.toString())
        } catch (error: Throwable) {
            runCatching { archive?.close() }
            listOf("", "-wal").forEach { suffix ->
                runCatching { fileSystem.delete(temporaryDirectory / (storeFile.name + suffix), mustExist = false) }
            }
            throw error
        }
    }

    fun sessions(): List<SessionRecord> {
        val info = archived(PulseFormat.INFO_KEY)?.decodeToString()?.let(ArchiveInfo::session)
        return rows(store, "SELECT * FROM ZLOGGERSESSIONENTITY") { row ->
            val version = row.text("ZVERSION").orEmpty()
            val build = row.text("ZBUILD").orEmpty()
            SessionRecord(
                id = uuid(row.blob("ZID")),
                createdAt = row.date("ZCREATEDAT") ?: 0,
                appName = info?.appName.orEmpty(),
                appVersion = when {
                    version.isEmpty() -> info?.appVersion.orEmpty()
                    build.isEmpty() -> version
                    else -> "$version ($build)"
                },
                deviceName = info?.deviceName.orEmpty(),
                systemName = info?.systemName.orEmpty(),
                appIdentifier = info?.appIdentifier.orEmpty(),
            )
        }
    }

    fun messages(): List<LogMessageRecord> =
        rows(store, "SELECT * FROM ZLOGGERMESSAGEENTITY WHERE ZTASK IS NULL ORDER BY ZCREATEDAT") { row ->
            LogMessageRecord(
                id = Uuid.random().toString(),
                sessionId = uuid(row.blob("ZSESSION")),
                createdAt = row.date("ZCREATEDAT") ?: 0,
                level = PulseFormat.level(row.long("ZLEVEL") ?: 0),
                label = row.text("ZLABEL").orEmpty(),
                text = row.text("ZTEXT").orEmpty(),
                isPinned = row.flag("ZISPINNED"),
                file = row.text("ZFILE").orEmpty(),
                function = row.text("ZFUNCTION").orEmpty(),
                line = row.long("ZLINE")?.toInt() ?: 0,
                metadata = PulseFormat.keyValues(row.text("ZRAWMETADATA")),
            )
        }

    fun tasks(): List<NetworkTaskRecord> {
        val requests = keyed("ZNETWORKREQUESTENTITY") { row ->
            RequestRecord(
                url = row.text("ZURL").orEmpty(),
                method = row.text("ZHTTPMETHOD").orEmpty(),
                headers = PulseFormat.keyValues(row.text("ZHTTPHEADERS")),
            )
        }
        val responses = keyed("ZNETWORKRESPONSEENTITY") { row ->
            ResponseRecord(
                statusCode = row.long("ZSTATUSCODE")?.toInt() ?: 0,
                headers = PulseFormat.keyValues(row.text("ZHTTPHEADERS")),
            )
        }
        val blobs = keyed("ZLOGGERBLOBHANDLEENTITY") { row ->
            (row.long("ZDECOMPRESSEDSIZE") ?: 0) to row.text("ZRAWCONTENTTYPE")
        }
        val transactions = rows(store, "SELECT * FROM ZNETWORKTRANSACTIONMETRICSENTITY ORDER BY ZINDEX") { row ->
            row.long("Z6TRANSACTIONS") to transaction(row, requests, responses)
        }.groupBy({ it.first }, { it.second })

        return rows(store, "SELECT * FROM ZNETWORKTASKENTITY ORDER BY ZCREATEDAT") { row ->
            val id = Uuid.random().toString()
            fun body(
                column: String,
                suffix: String,
            ): BodyRecord? {
                val blob = row.long(column) ?: return null
                val (size, contentType) = blobs[blob] ?: return null
                val fileName = id + suffix
                bodies[fileName] = blob
                return BodyRecord(
                    fileName = fileName,
                    size = size,
                    contentType = contentType,
                )
            }

            val stream = stream(row.blob("ZTASKID"))
            stream?.let { streams[id] = it.events }
            val hasResponseBody = stream?.isTranscriptBody != true
            val metrics = transactions[row.long("Z_PK")]
            val duration = ((row.double("ZDURATION") ?: 0.0) * MILLIS).toLong()
            val startedAt = row.date("ZSTARTDATE") ?: row.date("ZCREATEDAT") ?: 0
            val originalRequest = requests[row.long("ZORIGINALREQUEST")] ?: RequestRecord(
                url = row.text("ZURL").orEmpty(),
                method = row.text("ZHTTPMETHOD").orEmpty(),
            )
            NetworkTaskRecord(
                id = id,
                sessionId = uuid(row.blob("ZSESSION")),
                createdAt = row.date("ZCREATEDAT") ?: 0,
                taskType = PulseFormat.taskType(row.long("ZTASKTYPE") ?: 0),
                originalRequest = originalRequest,
                currentRequest = requests[row.long("ZCURRENTREQUEST")],
                state = PulseFormat.state(row.long("ZREQUESTSTATE") ?: 0),
                response = responses[row.long("ZRESPONSE")],
                error = error(row),
                durationMillis = duration,
                requestBodySize = row.long("ZREQUESTBODYSIZE")?.coerceAtLeast(0) ?: 0,
                responseBodySize = row.long("ZRESPONSEBODYSIZE")?.takeIf { hasResponseBody }?.coerceAtLeast(0) ?: 0,
                requestBody = body("ZREQUESTBODY", ".request"),
                responseBody = if (hasResponseBody) body("ZRESPONSEBODY", ".response") else null,
                stream = stream?.summary,
                metrics = metrics?.let {
                    MetricsRecord(
                        taskStart = startedAt,
                        taskEnd = startedAt + duration,
                        redirectCount = row.long("ZREDIRECTCOUNT")?.toInt() ?: 0,
                        transactions = it,
                    )
                },
                isPinned = row.flag("ZISPINNED"),
                isFromCache = row.flag("ZISFROMCACHE"),
            )
        }
    }

    fun streamEvents(taskId: String): List<StreamEventRecord> = streams[taskId].orEmpty()

    fun body(fileName: String): ByteArray? {
        val blob = bodies[fileName] ?: return null
        return rows(store, "SELECT * FROM ZLOGGERBLOBHANDLEENTITY WHERE Z_PK = $blob") { row ->
            val data = row.blob("ZINLINEDATA") ?: row.blob("ZKEY")?.toByteString()?.hex()?.let(::external)
            if (data == null || row.flag("ZISUNCOMPRESSED")) data else LzfseDecoder().decode(data)
        }.firstOrNull()
    }

    private fun stream(taskId: ByteArray?): StreamArchive? {
        val data = archived(StreamArchive.key(uuid(taskId).lowercase())) ?: return null
        return runCatching {
            json.decodeFromString(StreamArchive.serializer(), LzfseDecoder().decode(data).decodeToString())
        }.getOrNull()
    }

    override fun close() {
        store.close()
        archive?.close()
        listOf("", "-wal", "-shm").forEach { suffix ->
            fileSystem.delete(temporaryDirectory / (storeFile.name + suffix), mustExist = false)
        }
    }

    private fun external(key: String): ByteArray? {
        if (!isPackage) return archived(key)
        val file = source / PulseFormat.PACKAGE_BLOBS / key
        return if (fileSystem.exists(file)) fileSystem.read(file) { readByteArray() } else null
    }

    private fun archived(key: String): ByteArray? = archive
        ?.prepare("SELECT ZDATA FROM ZPULSEBLOBENTITY WHERE ZKEY = ?")
        ?.use {
            it.bindText(1, key)
            if (it.step() && !it.isNull(0)) it.getBlob(0) else null
        }

    private fun error(row: PulseRow): ErrorRecord? {
        val domain = row.text("ZERRORDOMAIN") ?: return null
        val description = row.text("ZERRORDEBUGDESCRIPTION").orEmpty()
        val decodingError = row.blob("ZUNDERLYINGERROR")
            ?.takeIf { domain == DecodingErrorRecord.DOMAIN }
            ?.decodeToString()
            ?.let(DecodingErrorJson::decode)
        return ErrorRecord(
            domain = domain,
            code = row.long("ZERRORCODE")?.toInt() ?: 0,
            description = description,
            shortDescription = if (domain == DecodingErrorRecord.DOMAIN) DECODING_FAILED else description,
            decodingError = decodingError,
        )
    }

    private fun transaction(
        row: PulseRow,
        requests: Map<Long, RequestRecord>,
        responses: Map<Long, ResponseRecord>,
    ): TransactionRecord = TransactionRecord(
        request = requests[row.long("ZREQUEST")] ?: RequestRecord(url = "", method = ""),
        response = responses[row.long("ZRESPONSE")],
        fetchType = PulseFormat.fetchType(row.long("ZRAWFETCHTYPE") ?: 0),
        timing = TimingRecord(
            fetchStart = row.date("ZFETCHSTARTDATE"),
            domainLookupStart = row.date("ZDOMAINLOOKUPSTARTDATE"),
            domainLookupEnd = row.date("ZDOMAINLOOKUPENDDATE"),
            connectStart = row.date("ZCONNECTSTARTDATE"),
            secureConnectionStart = row.date("ZSECURECONNECTIONSTARTDATE"),
            secureConnectionEnd = row.date("ZSECURECONNECTIONENDDATE"),
            connectEnd = row.date("ZCONNECTENDDATE"),
            requestStart = row.date("ZREQUESTSTARTDATE"),
            requestEnd = row.date("ZREQUESTENDDATE"),
            responseStart = row.date("ZRESPONSESTARTDATE"),
            responseEnd = row.date("ZRESPONSEENDDATE"),
        ),
        transferSize = TransferSizeRecord(
            requestHeaderBytesSent = row.long("ZREQUESTHEADERBYTESSENT") ?: 0,
            requestBodyBytesBeforeEncoding = row.long("ZREQUESTBODYBYTESBEFOREENCODING") ?: 0,
            requestBodyBytesSent = row.long("ZREQUESTBODYBYTESSENT") ?: 0,
            responseHeaderBytesReceived = row.long("ZRESPONSEHEADERBYTESRECEIVED") ?: 0,
            responseBodyBytesReceived = row.long("ZRESPONSEBODYBYTESRECEIVED") ?: 0,
            responseBodyBytesAfterDecoding = row.long("ZRESPONSEBODYBYTESAFTERDECODING") ?: 0,
        ),
        networkProtocol = row.text("ZNETWORKPROTOCOL"),
        remoteAddress = row.text("ZREMOTEADDRESS"),
        remotePort = row.long("ZREMOTEPORT")?.toInt() ?: 0,
        localAddress = row.text("ZLOCALADDRESS"),
        localPort = row.long("ZLOCALPORT")?.toInt() ?: 0,
        tlsCipherSuite = TlsCodes.suiteName(row.long("ZRAWNEGOTIATEDTLSCIPHERSUITE") ?: 0),
        tlsVersion = TlsCodes.versionName(row.long("ZRAWNEGOTIATEDTLSPROTOCOLVERSION") ?: 0),
        isCellular = row.flag("ZISCELLULAR"),
        isExpensive = row.flag("ZISEXPENSIVE"),
        isConstrained = row.flag("ZISCONSTRAINED"),
        isProxyConnection = row.flag("ZISPROXYCONNECTION"),
        isReusedConnection = row.flag("ZISREUSEDCONNECTION"),
        isMultipath = row.flag("ZISMULTIPATH"),
    )

    private fun <T> keyed(
        table: String,
        transform: (PulseRow) -> T,
    ): Map<Long, T> = rows(store, "SELECT * FROM $table") { (it.long("Z_PK") ?: 0) to transform(it) }.toMap()

    private fun <T> rows(
        connection: SQLiteConnection,
        query: String,
        transform: (PulseRow) -> T,
    ): List<T> = connection.prepare(query).use { statement ->
        val columns = statement.getColumnNames().withIndex().associate { (index, name) -> name to index }
        val row = PulseRow(statement, columns)
        buildList {
            while (statement.step()) {
                require(size < ROW_LIMIT) { "The archive has too many rows" }
                add(transform(row))
            }
        }
    }

    private fun uuid(data: ByteArray?): String =
        data?.takeIf { it.size == Uuid.SIZE_BYTES }?.let(Uuid::fromByteArray)?.toString().orEmpty()
}
