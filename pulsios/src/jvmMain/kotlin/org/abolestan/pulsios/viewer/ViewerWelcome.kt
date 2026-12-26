package org.abolestan.pulsios.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ViewerWelcome() {
    val colors = LocalInspectorColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(Res.drawable.svg_ic_pulsios_mark_small),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
        )
        Label(
            text = stringResource(Res.string.inspector_viewer_welcome),
            style = textStyle(size = 22, color = colors.primary, weight = FontWeight.Bold),
        )
        listOf(
            Res.string.inspector_viewer_step_one,
            Res.string.inspector_viewer_step_two,
            Res.string.inspector_viewer_step_three,
            Res.string.inspector_viewer_open_hint,
        ).forEach {
            Label(
                text = stringResource(it),
                style = textStyle(size = 15, color = colors.secondary).copy(textAlign = TextAlign.Center),
                modifier = Modifier.widthIn(max = 460.dp),
            )
        }
    }
}
