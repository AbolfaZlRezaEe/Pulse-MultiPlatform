package org.abolestan.pulsios.ui.link

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle

@Composable
internal fun CodeDialog(
    title: String,
    text: String,
    code: String = "",
    dismissTitle: String,
    onDismiss: () -> Unit,
    confirmTitle: String? = null,
    onConfirm: () -> Unit = {},
) {
    val colors = LocalInspectorColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(colors.sheet)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Label(title, textStyle(size = 17, color = colors.primary, weight = FontWeight.SemiBold))
            if (code.isNotEmpty()) {
                Label(
                    text = code.chunked(3).joinToString(" "),
                    style = textStyle(size = 40, color = colors.accent, weight = FontWeight.Bold)
                        .copy(fontFamily = FontFamily.Monospace, letterSpacing = 2.sp),
                    maxLines = 1,
                )
            }
            Label(text, textStyle(size = 15, color = colors.secondary).copy(textAlign = TextAlign.Center))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionButton(
                    text = dismissTitle,
                    modifier = Modifier.weight(1f),
                    isProminent = false,
                    onClick = onDismiss,
                )
                if (confirmTitle != null) {
                    ActionButton(
                        text = confirmTitle,
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm,
                    )
                }
            }
        }
    }
}
