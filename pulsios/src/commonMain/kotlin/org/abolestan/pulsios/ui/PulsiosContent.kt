package org.abolestan.pulsios.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import org.abolestan.pulsios.platform.isMotionReduced
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_export_failed
import org.abolestan.pulsios.resources.inspector_export_failed_title
import org.abolestan.pulsios.resources.inspector_open_archive_failed
import org.abolestan.pulsios.resources.inspector_open_archive_title
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.MessageDialog
import org.abolestan.pulsios.ui.console.ConsoleScreen
import org.abolestan.pulsios.ui.details.CookiesScreen
import org.abolestan.pulsios.ui.details.MessageDetailsScreen
import org.abolestan.pulsios.ui.details.MessageScreen
import org.abolestan.pulsios.ui.details.MetricsScreen
import org.abolestan.pulsios.ui.details.StoreDetailsScreen
import org.abolestan.pulsios.ui.details.StreamEventScreen
import org.abolestan.pulsios.ui.details.StreamScreen
import org.abolestan.pulsios.ui.details.TaskDetailsScreen
import org.abolestan.pulsios.ui.details.TextScreen
import org.abolestan.pulsios.ui.details.TransactionScreen
import org.abolestan.pulsios.ui.link.PairingPresentation
import org.abolestan.pulsios.ui.motion.LocalReducedMotion
import org.abolestan.pulsios.ui.motion.Presentation
import org.abolestan.pulsios.ui.motion.ScreenStack
import org.abolestan.pulsios.ui.sheet.FilterEditorSheet
import org.abolestan.pulsios.ui.sheet.FiltersSheet
import org.abolestan.pulsios.ui.sheet.PasscodeSheet
import org.abolestan.pulsios.ui.sheet.RecentFiltersSheet
import org.abolestan.pulsios.ui.sheet.RecentSearchesSheet
import org.abolestan.pulsios.ui.sheet.RemoteFailureDialog
import org.abolestan.pulsios.ui.sheet.SearchOptionsSheet
import org.abolestan.pulsios.ui.sheet.SessionsSheet
import org.abolestan.pulsios.ui.sheet.SettingsSheet
import org.abolestan.pulsios.ui.sheet.ShareSheet
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.state.LocalInspectorDelegate
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.theme.InspectorTheme
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.stringResource

/** The inspector UI for a given controller. Use `PulsiosScreen` in apps. */
@Composable
internal fun PulsiosContent(
    controller: InspectorController,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    isDark: Boolean = isSystemInDarkTheme(),
    isReduced: Boolean = isMotionReduced(),
) {
    val snapshot by controller.store.snapshot.collectAsState()
    CompositionLocalProvider(
        LocalReducedMotion provides isReduced,
        LocalInspectorScope provides rememberCoroutineScope(),
        LocalInspectorDelegate provides controller.delegate,
    ) {
        InspectorTheme(isDark) { Root(controller, snapshot, modifier, onClose) }
    }
}

@Composable
private fun Root(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
    modifier: Modifier,
    onClose: (() -> Unit)?,
) {
    val rootFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val routes = controller.routes.toList()
    val isStackBack = routes.isNotEmpty() && !controller.isOverlayShown
    LaunchedEffect(routes.size) { rootFocus.requestFocus() }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when {
                    event.key == Key.Escape -> controller.backButtonClicked() || onClose?.let { it(); true } == true
                    event.key == Key.F && (event.isMetaPressed || event.isCtrlPressed) && routes.isEmpty() -> {
                        searchFocus.requestFocus()
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(rootFocus)
            .focusTarget(),
    ) {
        BackHandler(enabled = controller.canGoBack && !isStackBack) { controller.backButtonClicked() }
        ScreenStack(
            routes = routes,
            isBackEnabled = isStackBack,
            onBack = { controller.backButtonClicked() },
            background = { screenBackground(it) },
            root = {
                ConsoleScreen(
                    controller = controller,
                    snapshot = snapshot,
                    searchFocus = searchFocus,
                    onClose = onClose,
                )
            },
        ) { route ->
            Screen(
                controller = controller,
                snapshot = snapshot,
                route = route,
            )
        }
        Sheets(controller, snapshot)
        controller.viewerLink?.let { PairingPresentation(it) }
    }
}

@Composable
private fun screenBackground(route: InspectorRoute?): Color {
    val colors = LocalInspectorColors.current
    return when (route) {
        null, is InspectorRoute.Task, is InspectorRoute.Metrics, is InspectorRoute.StoreDetails,
        is InspectorRoute.MessageDetails,
        -> colors.groupedBackground
        else -> colors.background
    }
}

@Composable
private fun Screen(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
    route: InspectorRoute,
) {
    fun task(id: String) = snapshot.tasks.firstOrNull { it.id == id }
    fun message(id: String) = snapshot.messages.firstOrNull { it.id == id }
    when (route) {
        is InspectorRoute.Task -> task(route.id)?.let { TaskDetailsScreen(controller, it) }
        is InspectorRoute.Message -> message(route.id)?.let { MessageScreen(controller, it) }
        is InspectorRoute.MessageDetails -> message(route.id)?.let { MessageDetailsScreen(controller, it) }
        is InspectorRoute.Text -> task(route.taskId)?.let { TextScreen(controller, it, route) }
        is InspectorRoute.Cookies -> task(route.taskId)?.let { CookiesScreen(controller, it, route.isRequest) }
        is InspectorRoute.Metrics -> task(route.taskId)?.let { MetricsScreen(controller, it) }
        is InspectorRoute.Transaction -> task(route.taskId)?.metrics?.transactions?.getOrNull(route.index)
            ?.let { TransactionScreen(controller, it) }
        is InspectorRoute.Stream -> task(route.taskId)?.let { StreamScreen(controller, it) }
        is InspectorRoute.StreamEvent -> StreamEventScreen(controller, route.event)
        InspectorRoute.StoreDetails -> StoreDetailsScreen(controller, snapshot)
    }
}

@Composable
private fun Sheets(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    Presentation(controller.sheet) { sheet ->
        when (sheet) {
            InspectorSheet.FILTERS -> FiltersSheet(controller, snapshot)
            InspectorSheet.RECENT_FILTERS -> RecentFiltersSheet(controller)
            InspectorSheet.SESSIONS -> SessionsSheet(controller, snapshot)
            InspectorSheet.SHARE -> ShareSheet(controller, snapshot)
            InspectorSheet.SETTINGS -> SettingsSheet(controller)
            InspectorSheet.SEARCH_OPTIONS -> SearchOptionsSheet(controller)
            InspectorSheet.RECENT_SEARCHES -> RecentSearchesSheet(controller)
        }
    }
    Presentation(controller.editedFilter) { FilterEditorSheet(controller, it) }
    Presentation(controller.passcodeServer) { PasscodeSheet(controller, it) }
    RemoteFailureDialog(controller)
    Presentation(Unit.takeIf { controller.isArchiveBroken }) {
        MessageDialog(
            title = stringResource(Res.string.inspector_open_archive_title),
            text = stringResource(Res.string.inspector_open_archive_failed),
            onDismiss = { controller.isArchiveBroken = false },
        )
    }
    Presentation(Unit.takeIf { controller.isExportFailed }) {
        MessageDialog(
            title = stringResource(Res.string.inspector_export_failed_title),
            text = stringResource(Res.string.inspector_export_failed),
            onDismiss = { controller.isExportFailed = false },
        )
    }
}
