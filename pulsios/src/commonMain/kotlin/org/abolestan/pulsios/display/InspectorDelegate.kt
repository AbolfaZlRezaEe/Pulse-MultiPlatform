package org.abolestan.pulsios.display

import androidx.compose.runtime.Composable
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.ui.component.MenuEntry

interface InspectorDelegate {
    val displaySettings: ListDisplaySettings
        get() = ListDisplaySettings()

    fun displaySettings(task: NetworkTaskRecord): ListDisplaySettings = displaySettings

    fun menuEntries(task: NetworkTaskRecord): List<MenuEntry> = emptyList()

    fun contentView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    fun responseBodyView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    fun detailsView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    fun redact(
        value: String,
        field: RedactionField,
        task: NetworkTaskRecord,
    ): String = value
}
