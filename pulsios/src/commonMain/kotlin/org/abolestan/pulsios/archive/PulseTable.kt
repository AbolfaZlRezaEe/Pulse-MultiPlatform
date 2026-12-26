package org.abolestan.pulsios.archive

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement

internal class PulseTable(
    private val connection: SQLiteConnection,
    private val name: String,
    private val entity: Int,
) : AutoCloseable {
    private companion object {
        const val FIXED_COLUMNS = "Z_PK, Z_ENT, Z_OPT"
        const val FIXED_COUNT = 3
    }

    private var statement: SQLiteStatement? = null
    private var columns: Set<String> = emptySet()
    var count = 0L
        private set

    fun insert(values: Map<String, Any?>): Long {
        val prepared = statement ?: prepare(values.keys)
        check(columns == values.keys)
        prepared.reset()
        prepared.clearBindings()
        prepared.bindLong(1, ++count)
        prepared.bindLong(2, entity.toLong())
        prepared.bindLong(3, 1)
        values.values.forEachIndexed { index, value ->
            val position = index + FIXED_COUNT + 1
            when (value) {
                null -> prepared.bindNull(position)
                is Boolean -> prepared.bindLong(position, if (value) 1 else 0)
                is Double -> prepared.bindDouble(position, value)
                is Number -> prepared.bindLong(position, value.toLong())
                is ByteArray -> prepared.bindBlob(position, value)
                else -> prepared.bindText(position, value.toString())
            }
        }
        prepared.step()
        return count
    }

    fun finish() {
        close()
        connection.prepare("UPDATE Z_PRIMARYKEY SET Z_MAX = ? WHERE Z_ENT = ?").use {
            it.bindLong(1, count)
            it.bindLong(2, entity.toLong())
            it.step()
        }
    }

    override fun close() {
        statement?.close()
        statement = null
    }

    private fun prepare(names: Set<String>): SQLiteStatement {
        columns = names.toSet()
        val placeholders = List(names.size + FIXED_COUNT) { "?" }.joinToString()
        return connection
            .prepare("INSERT INTO $name ($FIXED_COLUMNS, ${names.joinToString()}) VALUES ($placeholders)")
            .also { statement = it }
    }
}
