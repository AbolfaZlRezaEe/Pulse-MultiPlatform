package org.abolestan.pulse.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.ui.theme.InspectorIcon
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle

@Composable
internal fun Label(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun Symbol(
    icon: InspectorIcon,
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Spacer(
        modifier = modifier
            .size(size)
            .then(
                if (description == null) {
                    Modifier
                } else {
                    Modifier.semantics {
                        contentDescription = description
                        role = Role.Image
                    }
                },
            )
            .drawBehind { with(icon) { draw(tint) } },
    )
}

@Composable
internal fun Separator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalInspectorColors.current.separator),
    )
}

@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(LocalInspectorColors.current.card),
        content = content,
    )
}

@Composable
internal fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 32.dp,
                end = 28.dp,
                top = 16.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(
            text = title,
            style = textStyle(
                size = 17,
                color = LocalInspectorColors.current.secondary,
                weight = FontWeight.SemiBold,
            ),
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
internal fun FormRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick))
            .heightIn(min = 52.dp)
            .padding(padding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
internal fun Disclosure(modifier: Modifier = Modifier) {
    Symbol(
        icon = InspectorIcons.chevronRight,
        tint = LocalInspectorColors.current.tertiary,
        size = 11.dp,
        modifier = modifier,
    )
}

@Composable
internal fun GlassGroup(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalInspectorColors.current
    Row(
        modifier = modifier
            .shadow(6.dp, CircleShape, ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
            .clip(CircleShape)
            .background(colors.glass)
            .border(1.dp, colors.glassBorder, CircleShape)
            .heightIn(min = 40.dp)
            .widthIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
internal fun GlassButton(
    icon: InspectorIcon,
    description: String,
    iconSize: Dp = 20.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(
            icon = icon,
            tint = LocalInspectorColors.current.primary,
            size = iconSize,
            description = description,
        )
    }
}

@Composable
internal fun Placeholder(
    icon: InspectorIcon,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Symbol(
            icon = icon,
            tint = colors.secondary,
            size = 64.dp,
        )
        Label(
            text = title,
            style = textStyle(
                size = 22,
                color = colors.secondary,
                weight = FontWeight.SemiBold,
            ).copy(textAlign = TextAlign.Center),
        )
        subtitle?.let {
            Label(
                text = it,
                style = textStyle(size = 15, color = colors.secondary)
                    .copy(textAlign = TextAlign.Center),
                modifier = Modifier.widthIn(max = 280.dp),
            )
        }
    }
}
