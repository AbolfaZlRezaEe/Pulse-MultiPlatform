package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.BottomSheet
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.link.ViewerSection
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val LICENSE_FILE = "files/pulse_license.txt"

@Composable
internal fun SettingsSheet(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val license by produceState("") { value = Res.readBytes(LICENSE_FILE).decodeToString() }
    BottomSheet(
        title = stringResource(Res.string.inspector_settings),
        onDismiss = controller::sheetDismissed,
        trailing = { SheetTextButton(stringResource(Res.string.inspector_done), controller::sheetDismissed) },
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            ViewerSection(controller)
            SessionFileSection(controller)
            RemoteLoggingSection(controller)
            SectionTitle(stringResource(Res.string.inspector_other))
            Card {
                FormRow(
                    onClick = {
                        controller.sheetDismissed()
                        controller.open(InspectorRoute.StoreDetails)
                    },
                ) {
                    Label(
                        text = stringResource(Res.string.inspector_store_info),
                        style = textStyle(size = 17, color = colors.primary),
                        modifier = Modifier.weight(1f),
                    )
                    Disclosure()
                }
            }
            Label(
                text = stringResource(Res.string.inspector_license_notice),
                style = textStyle(size = 13, color = colors.secondary),
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
            )
            Label(
                text = license,
                style = textStyle(size = 11, color = colors.secondary),
                modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 24.dp),
            )
        }
    }
}
