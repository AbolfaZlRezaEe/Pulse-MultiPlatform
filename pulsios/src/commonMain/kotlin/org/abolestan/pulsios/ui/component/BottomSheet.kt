package org.abolestan.pulsios.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import org.abolestan.pulsios.ui.motion.LocalPresentation
import org.abolestan.pulsios.ui.motion.LocalReducedMotion
import org.abolestan.pulsios.ui.motion.screenSpec
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle

private const val DISMISS_PROGRESS = 0.7f
private val DISMISS_VELOCITY = 1_000.dp

@Composable
internal fun BottomSheet(
    title: String,
    onDismiss: () -> Unit,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalInspectorColors.current
    val presentation = LocalPresentation.current
    val isReduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    var height by remember { mutableIntStateOf(1) }
    val contentAlpha = remember { Animatable(if (presentation.progress == 0f) 1f else 0f) }
    LaunchedEffect(Unit) { contentAlpha.animateTo(1f, screenSpec(isReduced)) }
    val dismissVelocity = with(LocalDensity.current) { DISMISS_VELOCITY.toPx() }
    val drag = rememberDraggableState { delta ->
        val target = (presentation.progress - delta / height).coerceIn(0f, 1f)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { presentation.animatable.snapTo(target) }
    }
    Scrim(onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    if (isReduced) {
                        alpha = presentation.progress
                    } else {
                        translationY = (1f - presentation.progress) * size.height
                    }
                }
                .padding(top = 24.dp)
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .onSizeChanged { height = it.height.coerceAtLeast(1) }
                .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                .background(colors.sheet)
                .pointerInput(Unit) {}
                .draggable(
                    state = drag,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (presentation.progress < DISMISS_PROGRESS || velocity > dismissVelocity) {
                            currentOnDismiss()
                        } else {
                            scope.launch { presentation.animatable.animateTo(1f, screenSpec(isReduced)) }
                        }
                    },
                )
                .graphicsLayer { alpha = contentAlpha.value }
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(colors.gray3),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) { leading() }
                Label(
                    text = title,
                    style = textStyle(
                        size = 17,
                        color = colors.primary,
                        weight = FontWeight.SemiBold,
                    ),
                    modifier = Modifier.align(Alignment.Center),
                    maxLines = 1,
                )
                Box(modifier = Modifier.align(Alignment.CenterEnd)) { trailing() }
            }
            content()
        }
    }
}

@Composable
internal fun SheetTextButton(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) {
    val colors = LocalInspectorColors.current
    GlassGroup(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.button)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(10.dp)),
    ) {
        Label(
            text = text,
            style = textStyle(
                size = 17,
                color = if (isEnabled) colors.accent else colors.tertiary,
                weight = FontWeight.Medium,
            ),
            modifier = Modifier
                .clickable(enabled = isEnabled, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@Composable
internal fun SheetConfirmButton(
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(LocalInspectorColors.current.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(
            icon = InspectorIcons.checkmark,
            tint = LocalInspectorColors.current.onAccent,
            size = 22.dp,
            description = description,
        )
    }
}
