package org.abolestan.pulsios.archive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.abolestan.pulsios.model.CodingKeyRecord
import org.abolestan.pulsios.model.DecodingErrorKind
import org.abolestan.pulsios.model.DecodingErrorRecord

internal object DecodingErrorJson {
    private const val UNDERLYING = "decodingError"
    private const val ASSOCIATED = "_0"
    private const val CONTEXT = "context"
    private const val CODING_PATH = "codingPath"
    private const val DESCRIPTION = "debugDescription"
    private const val TYPE = "type"
    private const val CODING_KEY = "codingKey"
    private const val STRING_KEY = "string"
    private const val INT_KEY = "int"

    fun encode(error: DecodingErrorRecord): JsonObject = buildJsonObject {
        putJsonObject(UNDERLYING) {
            putJsonObject(ASSOCIATED) {
                putJsonObject(error.kind.label) {
                    when (error.kind) {
                        DecodingErrorKind.TYPE_MISMATCH, DecodingErrorKind.VALUE_NOT_FOUND -> put(TYPE, error.type)
                        DecodingErrorKind.KEY_NOT_FOUND -> put(CODING_KEY, key(CodingKeyRecord(error.key)))
                        else -> Unit
                    }
                    if (error.kind != DecodingErrorKind.UNKNOWN) put(CONTEXT, context(error))
                }
            }
        }
    }

    fun decode(text: String): DecodingErrorRecord? = runCatching {
        val (label, value) = Json.parseToJsonElement(text).jsonObject
            .getValue(UNDERLYING).jsonObject
            .getValue(ASSOCIATED).jsonObject.entries.first()
        val fields = value.jsonObject
        val context = fields[CONTEXT]?.jsonObject
        DecodingErrorRecord(
            kind = DecodingErrorKind.entries.firstOrNull { it.label == label } ?: DecodingErrorKind.UNKNOWN,
            path = context?.get(CODING_PATH)?.jsonArray?.map(::key).orEmpty(),
            description = context?.get(DESCRIPTION)?.jsonPrimitive?.contentOrNull.orEmpty(),
            type = fields[TYPE]?.jsonPrimitive?.contentOrNull.orEmpty(),
            key = fields[CODING_KEY]?.let { key(it).name }.orEmpty(),
        )
    }.getOrNull()

    private fun context(error: DecodingErrorRecord): JsonObject = buildJsonObject {
        put(CODING_PATH, JsonArray(error.path.map(::key)))
        put(DESCRIPTION, error.description)
    }

    private fun key(key: CodingKeyRecord): JsonObject = buildJsonObject {
        val index = key.name.toLongOrNull()?.takeIf { key.isIndex }
        putJsonObject(if (index == null) STRING_KEY else INT_KEY) {
            put(ASSOCIATED, if (index == null) JsonPrimitive(key.name) else JsonPrimitive(index))
        }
    }

    private fun key(element: JsonElement): CodingKeyRecord {
        val (kind, value) = element.jsonObject.entries.first()
        return CodingKeyRecord(
            name = value.jsonObject.getValue(ASSOCIATED).jsonPrimitive.content,
            isIndex = kind == INT_KEY,
        )
    }
}
