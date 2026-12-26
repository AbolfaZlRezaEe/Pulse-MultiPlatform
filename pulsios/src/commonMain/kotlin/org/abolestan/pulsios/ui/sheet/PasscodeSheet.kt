package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_cancel
import org.abolestan.pulsios.resources.inspector_remote_connect
import org.abolestan.pulsios.resources.inspector_remote_enter_password
import org.abolestan.pulsios.resources.inspector_remote_password
import org.abolestan.pulsios.resources.inspector_remote_password_hint
import org.abolestan.pulsios.ui.component.BottomSheet
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val PASSCODE_FIELD_TAG = "passcode_field"

@Composable
internal fun PasscodeSheet(
    controller: InspectorController,
    server: RemoteServer,
) {
    val colors = LocalInspectorColors.current
    val focus = remember { FocusRequester() }
    var passcode by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun connect() = controller.passcodeEntered(server, passcode)

    BottomSheet(
        title = stringResource(Res.string.inspector_remote_enter_password),
        onDismiss = { controller.passcodeServer = null },
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_cancel),
                onClick = { controller.passcodeServer = null },
            )
        },
        trailing = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_remote_connect),
                onClick = ::connect,
            )
        },
    ) {
        Card {
            FormRow {
                Box(modifier = Modifier.weight(1f)) {
                    if (passcode.isEmpty()) {
                        Label(
                            text = stringResource(Res.string.inspector_remote_password),
                            style = textStyle(size = 17, color = colors.tertiary),
                        )
                    }
                    BasicTextField(
                        value = passcode,
                        onValueChange = { passcode = it },
                        singleLine = true,
                        textStyle = textStyle(size = 17, color = colors.primary),
                        cursorBrush = SolidColor(colors.accent),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { connect() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(PASSCODE_FIELD_TAG)
                            .focusRequester(focus),
                    )
                }
            }
        }
        Label(
            text = stringResource(Res.string.inspector_remote_password_hint, server.name),
            style = textStyle(size = 13, color = colors.secondary),
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
    }
}
