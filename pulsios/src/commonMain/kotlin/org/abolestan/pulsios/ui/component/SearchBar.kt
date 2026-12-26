package org.abolestan.pulsios.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_close
import org.abolestan.pulsios.resources.inspector_search
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val SEARCH_FIELD_TAG = "inspectorSearchField"

@Composable
internal fun SearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    isActive: Boolean = false,
    onFocused: () -> Unit = {},
    onSubmit: () -> Unit = {},
    onClose: () -> Unit = {},
) {
    val colors = LocalInspectorColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.field)
                .height(38.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(
                icon = InspectorIcons.search,
                tint = colors.secondary,
                size = 16.dp,
            )
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Label(
                        text = stringResource(Res.string.inspector_search),
                        style = textStyle(size = 16, color = colors.secondary),
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = textStyle(size = 16, color = colors.primary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(SEARCH_FIELD_TAG)
                        .then(if (focusRequester == null) Modifier else Modifier.focusRequester(focusRequester))
                        .onFocusChanged { if (it.isFocused) onFocused() },
                )
            }
        }
        AnimatedVisibility(
            visible = isActive,
            enter = expandHorizontally(controlSpec()) + fadeIn(controlSpec()) + scaleIn(controlSpec()),
            exit = shrinkHorizontally(controlSpec()) + fadeOut(controlSpec()) + scaleOut(controlSpec()),
        ) {
            val close = stringResource(Res.string.inspector_close)
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.field)
                    .clickable(onClick = onClose)
                    .padding(11.dp),
            ) {
                Symbol(
                    icon = InspectorIcons.close,
                    tint = colors.primary,
                    size = 16.dp,
                    description = close,
                )
            }
        }
    }
}
