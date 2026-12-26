package org.abolestan.pulsios.ui.component

import org.abolestan.pulsios.ui.theme.InspectorIcon

/** A menu item: an action, a submenu, a header or a divider. Used by `InspectorDelegate.menuEntries`. */
sealed interface MenuEntry {
    data class Action(
        val title: String,
        val icon: InspectorIcon? = null,
        val isDestructive: Boolean = false,
        val isChecked: Boolean = false,
        val isEnabled: Boolean = true,
        val onClick: () -> Unit,
    ) : MenuEntry

    data class Submenu(
        val title: String,
        val icon: InspectorIcon? = null,
        val entries: List<MenuEntry>,
    ) : MenuEntry

    data class Header(val title: String) : MenuEntry

    data object Divider : MenuEntry
}
