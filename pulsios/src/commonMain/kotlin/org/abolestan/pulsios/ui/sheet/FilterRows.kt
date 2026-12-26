package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import org.abolestan.pulsios.query.filter.FilterSection
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Checkbox
import org.abolestan.pulsios.ui.component.FormField
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Picker
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FilterHeader(
    controller: InspectorController,
    section: FilterSection,
    title: StringResource,
) {
    val colors = LocalInspectorColors.current
    val filters = controller.filters
    SectionTitle(stringResource(title)) {
        if (!filters.isDefault(section)) {
            val reset = stringResource(Res.string.inspector_reset)
            Box(
                modifier = Modifier
                    .clickable { controller.filters = filters.reset(section) }
                    .padding(horizontal = 8.dp),
            ) {
                Symbol(
                    icon = InspectorIcons.arrowReset,
                    tint = colors.accent,
                    size = 18.dp,
                    description = reset,
                )
            }
            val isEnabled = section !in filters.disabledSections
            Box(
                modifier = Modifier.clickable {
                    controller.filters = filters.copy(
                        disabledSections = if (isEnabled) {
                            filters.disabledSections + section
                        } else {
                            filters.disabledSections - section
                        },
                    )
                },
            ) { Checkbox(isEnabled) }
        }
    }
}

@Composable
internal fun RangeRow(
    title: StringResource,
    minimum: String,
    maximum: String,
    onChange: (String, String) -> Unit,
    unit: @Composable () -> Unit = {},
) {
    val colors = LocalInspectorColors.current
    FormRow {
        Label(
            text = stringResource(title),
            style = textStyle(size = 17, color = colors.primary),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        unit()
        FormField(
            value = minimum,
            placeholder = stringResource(Res.string.inspector_min),
            onValueChange = { onChange(it, maximum) },
            modifier = Modifier.width(64.dp),
        )
        FormField(
            value = maximum,
            placeholder = stringResource(Res.string.inspector_max),
            onValueChange = { onChange(minimum, it) },
            modifier = Modifier.width(64.dp),
        )
    }
}

@Composable
internal fun <T> PickerRow(
    title: StringResource,
    selected: T,
    options: List<T>,
    optionTitle: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    FormRow {
        Label(
            text = stringResource(title),
            style = textStyle(size = 17, color = LocalInspectorColors.current.primary),
            modifier = Modifier.weight(1f),
        )
        Picker(selected, options, optionTitle, onSelect)
    }
}

@Composable
internal fun CheckRow(
    title: String,
    isChecked: Boolean,
    onClick: () -> Unit,
    dot: Color? = null,
) {
    FormRow(onClick = onClick) {
        Checkbox(isChecked)
        dot?.let { Symbol(InspectorIcons.dot, it, 10.dp) }
        Label(
            text = title,
            style = textStyle(size = 17, color = LocalInspectorColors.current.primary),
            maxLines = 1,
        )
    }
}

@Composable
internal fun DateRow(
    title: StringResource,
    button: StringResource,
    value: Long?,
    onChange: (Long?) -> Unit,
) {
    val colors = LocalInspectorColors.current
    var text by remember(value) { mutableStateOf(value?.let(::filterDateText).orEmpty()) }
    FormRow {
        Label(
            text = stringResource(title),
            style = textStyle(size = 17, color = colors.primary),
            modifier = Modifier.weight(1f),
        )
        if (value == null) {
            Label(
                text = stringResource(button),
                style = textStyle(size = 17, color = colors.accent),
                modifier = Modifier.clickable { onChange(Clock.System.now().toEpochMilliseconds()) },
            )
        } else {
            FormField(
                value = text,
                placeholder = stringResource(Res.string.inspector_date_hint),
                onValueChange = { entered ->
                    text = entered
                    parseFilterDate(entered)?.let(onChange)
                },
                modifier = Modifier.width(170.dp),
                isNumeric = false,
            )
            val remove = stringResource(Res.string.inspector_remove)
            Box(modifier = Modifier.clickable { onChange(null) }) {
                Symbol(
                    icon = InspectorIcons.minusCircleFill,
                    tint = colors.red,
                    size = 22.dp,
                    description = remove,
                )
            }
        }
    }
}
