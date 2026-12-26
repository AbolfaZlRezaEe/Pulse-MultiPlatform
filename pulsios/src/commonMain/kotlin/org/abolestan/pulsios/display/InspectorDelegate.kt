package org.abolestan.pulsios.display

import androidx.compose.runtime.Composable
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.ui.component.MenuEntry

/**
 * Customizes how the inspector shows requests. Implement what you need and set it to `Pulsios.delegate` before the
 * inspector is opened. The functions are called from the UI thread while drawing, so keep them fast.
 *
 * ```kotlin
 * Pulsios.delegate = object : InspectorDelegate {
 *     override fun menuEntries(task: NetworkTaskRecord) =
 *         listOf(MenuEntry.Action("Print URL") { println(task.url) })
 * }
 * ```
 */
interface InspectorDelegate {
    /** How rows of the list look. Also used for log message rows. */
    val displaySettings: ListDisplaySettings
        get() = ListDisplaySettings()

    /**
     * How the row of one request looks.
     *
     * @param task the request.
     */
    fun displaySettings(task: NetworkTaskRecord): ListDisplaySettings = displaySettings

    /**
     * Extra entries for the menu of a request.
     *
     * @param task the request.
     */
    fun menuEntries(task: NetworkTaskRecord): List<MenuEntry> = emptyList()

    /**
     * A composable that replaces the method and URL line of a row, or `null` to keep it.
     *
     * @param task the request.
     */
    fun contentView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    /**
     * A composable shown in the response tab above the body, or `null`. Only shown when there is a response body.
     *
     * @param task the request.
     */
    fun responseBodyView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    /**
     * A composable added at the bottom of the request details, or `null`.
     *
     * @param task the request.
     */
    fun detailsView(task: NetworkTaskRecord): (@Composable () -> Unit)? = null

    /**
     * Changes a value before it is shown in the request list. This only affects the list: stored data and exports are not
     * changed. To keep a value out of them use `Pulsios.redactionRules`.
     *
     * @param value the value to show.
     * @param field what the value is.
     * @param task the request.
     * @return the text to show.
     */
    fun redact(
        value: String,
        field: RedactionField,
        task: NetworkTaskRecord,
    ): String = value
}
