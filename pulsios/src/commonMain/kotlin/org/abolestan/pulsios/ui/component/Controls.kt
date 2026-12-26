package org.abolestan.pulsios.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle

@Composable
internal fun Switch(
    isOn: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val colors = LocalInspectorColors.current
    val track by animateColorAsState(if (isOn) colors.accent else colors.gray3, controlSpec())
    val position by animateFloatAsState(if (isOn) 1f else 0f, controlSpec())
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 28.dp)
            .clip(CircleShape)
            .drawBehind { drawRect(track) }
            .clickable { onToggle(!isOn) }
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = 16.dp.toPx() * position }
                .size(width = 32.dp, height = 24.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
internal fun Checkbox(isChecked: Boolean) {
    val colors = LocalInspectorColors.current
    val fill by animateFloatAsState(if (isChecked) 1f else 0f, controlSpec())
    Box {
        Symbol(
            icon = InspectorIcons.circle,
            tint = colors.gray3,
            size = 24.dp,
            modifier = Modifier.graphicsLayer { alpha = 1f - fill },
        )
        Symbol(
            icon = InspectorIcons.checkCircleFill,
            tint = colors.accent,
            size = 24.dp,
            modifier = Modifier.graphicsLayer {
                alpha = fill
                scaleX = 0.6f + 0.4f * fill
                scaleY = scaleX
            },
        )
    }
}

@Composable
internal fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
) {
    val colors = LocalInspectorColors.current
    val position by animateFloatAsState(selected.toFloat(), controlSpec())
    var bounds by remember(options.size) { mutableStateOf(List(options.size) { Rect.Zero }) }
    Row(
        modifier = modifier
            .then(if (isExpanded) Modifier.fillMaxWidth() else Modifier)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.field)
            .padding(3.dp)
            .drawBehind {
                val from = bounds.getOrNull(floor(position).toInt()) ?: return@drawBehind
                val to = bounds.getOrNull(ceil(position).toInt()) ?: from
                val current = lerp(from, to, position - floor(position))
                drawRoundRect(
                    color = colors.accent,
                    topLeft = current.topLeft,
                    size = current.size,
                    cornerRadius = CornerRadius(8.dp.toPx()),
                )
            },
    ) {
        options.forEachIndexed { index, title ->
            Box(
                modifier = Modifier
                    .then(if (isExpanded) Modifier.weight(1f) else Modifier)
                    .onPlaced { placed ->
                        val current = placed.boundsInParent()
                        if (bounds[index] != current) {
                            bounds = bounds.toMutableList().also { it[index] = current }
                        }
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    text = title,
                    style = textStyle(
                        size = 13,
                        color = if (index == selected) colors.onAccent else colors.primary,
                        weight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun FormField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = true,
) {
    val colors = LocalInspectorColors.current
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.fill)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (value.isEmpty()) {
            Label(
                text = placeholder,
                style = textStyle(size = 17, color = colors.tertiary),
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = textStyle(size = 17, color = colors.primary),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isNumeric) KeyboardType.Decimal else KeyboardType.Text,
            ),
        )
    }
}

@Composable
internal fun <T> Picker(
    selected: T,
    options: List<T>,
    title: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = LocalInspectorColors.current
    var isExpanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { isExpanded = true }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Label(
                text = title(selected),
                style = textStyle(size = 17, color = colors.secondary),
                maxLines = 1,
            )
            Symbol(InspectorIcons.chevronUpDown, colors.secondary, 14.dp)
        }
        if (isExpanded) {
            val entries = options.map { option ->
                MenuEntry.Action(
                    title = title(option),
                    isChecked = option == selected,
                    onClick = { onSelect(option) },
                )
            }
            PopupMenu(entries) { isExpanded = false }
        }
    }
}

@Composable
internal fun DashedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    Box(
        modifier = modifier
            .drawBehind {
                drawRoundRect(
                    color = colors.gray3,
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    ),
                )
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .widthIn(min = 36.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(
            text = text,
            style = textStyle(size = 15, color = colors.primary.copy(alpha = 0.7f)),
            maxLines = 1,
        )
    }
}
