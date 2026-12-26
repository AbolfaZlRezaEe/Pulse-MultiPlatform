package org.abolestan.pulsios.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.abolestan.pulsios.ui.motion.blockInput
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle

private const val MINIMUM_SCALE = 0.6f

private val menuPosition = object : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val below = anchorBounds.top
        val y = below.coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
        return IntOffset(x, y)
    }
}

@Composable
internal fun PopupMenu(
    entries: List<MenuEntry>,
    onDismiss: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    var submenu by remember { mutableStateOf<MenuEntry.Submenu?>(null) }
    val shape = RoundedCornerShape(28.dp)
    val spec = controlSpec<Float>()
    val sizeSpec = controlSpec<IntSize>()
    val progress = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }
    var shownEntries by remember { mutableStateOf(entries) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    if (!isClosing) SideEffect { shownEntries = entries }
    LaunchedEffect(isClosing) {
        progress.animateTo(if (isClosing) 0f else 1f, spec)
        if (isClosing) currentOnDismiss()
    }
    DisposableEffect(Unit) {
        onDispose { if (isClosing) currentOnDismiss() }
    }
    val close = { isClosing = true }
    Popup(
        popupPositionProvider = menuPosition,
        onDismissRequest = close,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .blockInput { isClosing }
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = progress.value.coerceIn(0f, 1f)
                    val scale = MINIMUM_SCALE + (1f - MINIMUM_SCALE) * progress.value
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .padding(8.dp)
                .shadow(24.dp, shape)
                .clip(shape)
                .background(if (colors.isDark) colors.card else colors.background)
                .border(1.dp, colors.glassBorder, shape)
                .width(250.dp)
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 10.dp),
        ) {
            AnimatedContent(
                targetState = submenu,
                transitionSpec = { fadeIn(spec) togetherWith fadeOut(spec) using SizeTransform { _, _ -> sizeSpec } },
            ) { open ->
                Column {
                    if (open == null) {
                        shownEntries.forEach { MenuRow(it, close) { child -> submenu = child } }
                    } else {
                        MenuRow(MenuEntry.Submenu(open.title, InspectorIcons.chevronLeft, emptyList()), close) {
                            submenu = null
                        }
                        MenuRow(MenuEntry.Divider, close) {}
                        open.entries.forEach { MenuRow(it, close) { child -> submenu = child } }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    entry: MenuEntry,
    onDismiss: () -> Unit,
    onSubmenu: (MenuEntry.Submenu) -> Unit,
) {
    val colors = LocalInspectorColors.current
    val rowModifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
    when (entry) {
        MenuEntry.Divider -> Separator(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        is MenuEntry.Header -> Label(
            text = entry.title,
            style = textStyle(size = 13, color = colors.secondary),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )
        is MenuEntry.Submenu -> Row(
            modifier = rowModifier
                .clickable { onSubmenu(entry) }
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            entry.icon?.let { Symbol(it, colors.primary, 18.dp) }
            Label(
                text = entry.title,
                style = textStyle(size = 17, color = colors.primary),
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (entry.entries.isNotEmpty()) Symbol(InspectorIcons.chevronRight, colors.primary, 13.dp)
        }
        is MenuEntry.Action -> {
            val tint = when {
                !entry.isEnabled -> colors.tertiary
                entry.isDestructive -> colors.red
                else -> colors.primary
            }
            Row(
                modifier = rowModifier
                    .clickable(enabled = entry.isEnabled) {
                        onDismiss()
                        entry.onClick()
                    }
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (entry.isChecked) {
                    Symbol(InspectorIcons.checkmark, tint, 16.dp)
                } else {
                    entry.icon?.let { Symbol(it, tint, 18.dp) }
                        ?: Spacer(Modifier.size(16.dp))
                }
                Label(
                    text = entry.title,
                    style = textStyle(size = 17, color = tint),
                    maxLines = 1,
                )
            }
        }
    }
}
