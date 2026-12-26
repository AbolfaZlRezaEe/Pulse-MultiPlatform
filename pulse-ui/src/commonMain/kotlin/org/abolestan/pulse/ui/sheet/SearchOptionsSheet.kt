package org.abolestan.pulse.ui.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.abolestan.pulse.query.filter.StringOptions
import org.abolestan.pulse.resources.*
import org.abolestan.pulse.search.SearchScope
import org.abolestan.pulse.ui.component.BottomSheet
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.Checkbox
import org.abolestan.pulse.ui.component.FormRow
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.SectionTitle
import org.abolestan.pulse.ui.component.SheetTextButton
import org.abolestan.pulse.ui.state.ConsoleSettings
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SearchOptionsSheet(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val settings = controller.settings
    BottomSheet(
        title = stringResource(Res.string.inspector_options),
        onDismiss = controller::sheetDismissed,
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_reset),
                onClick = {
                    controller.updateSettings {
                        it.copy(
                            searchScopes = ConsoleSettings.DEFAULT_SCOPES,
                            searchOptions = StringOptions(),
                        )
                    }
                },
            )
        },
        trailing = { SheetTextButton(stringResource(Res.string.inspector_done), controller::sheetDismissed) },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(Res.string.inspector_search_options))
            Card {
                MatchOptionsRow(settings.searchOptions) { options ->
                    controller.updateSettings { it.copy(searchOptions = options) }
                }
            }
            SectionTitle(stringResource(Res.string.inspector_scopes))
            Card {
                SearchScope.entries.forEach { scope ->
                    val isChecked = scope in settings.searchScopes
                    FormRow(
                        onClick = {
                            controller.updateSettings {
                                it.copy(
                                    searchScopes = if (isChecked) it.searchScopes - scope else it.searchScopes + scope,
                                )
                            }
                        },
                    ) {
                        Checkbox(isChecked)
                        Label(scope.title, textStyle(size = 17, color = colors.primary))
                    }
                }
            }
        }
    }
}
