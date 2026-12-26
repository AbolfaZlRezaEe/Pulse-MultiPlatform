package org.abolestan.pulsios.archive

import androidx.sqlite.SQLiteStatement

internal class PulseRow(
    private val statement: SQLiteStatement,
    private val columns: Map<String, Int>,
) {
    fun long(name: String): Long? = index(name)?.let(statement::getLong)

    fun double(name: String): Double? = index(name)?.let(statement::getDouble)

    fun text(name: String): String? = index(name)?.let(statement::getText)

    fun blob(name: String): ByteArray? = index(name)?.let(statement::getBlob)

    fun flag(name: String): Boolean = (long(name) ?: 0) != 0L

    fun date(name: String): Long? = double(name)?.let(PulseFormat::millis)

    private fun index(name: String): Int? = columns[name]?.takeIf { !statement.isNull(it) }
}
