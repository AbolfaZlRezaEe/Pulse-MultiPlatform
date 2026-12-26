package org.abolestan.pulse.ui.sheet

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.query.ConsoleMode
import org.abolestan.pulse.query.filter.CustomField
import org.abolestan.pulse.query.filter.CustomFilter
import org.abolestan.pulse.query.filter.MatchKind
import org.abolestan.pulse.query.filter.TextMatcher
import org.abolestan.pulse.resources.*
import org.abolestan.pulse.ui.component.BottomSheet
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.FormField
import org.abolestan.pulse.ui.component.FormRow
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.Picker
import org.abolestan.pulse.ui.component.SheetConfirmButton
import org.abolestan.pulse.ui.component.SheetTextButton
import org.abolestan.pulse.ui.component.Switch
import org.abolestan.pulse.ui.details.CardSeparator
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FilterEditorSheet(
    controller: InspectorController,
    initial: CustomFilter,
) {
    val colors = LocalInspectorColors.current
    var filter by remember(initial.id) { mutableStateOf(initial) }
    val isExisting = controller.filters.customFilters.any { it.id == initial.id }
    val isInvalid = filter.options.kind == MatchKind.REGEX && !TextMatcher(filter.value, filter.options).isValid
    val fields = if (controller.settings.mode == ConsoleMode.LOGS) {
        listOf(CustomField.LEVEL, CustomField.LABEL, CustomField.MESSAGE)
    } else {
        CustomField.entries.toList() - setOf(CustomField.LEVEL, CustomField.LABEL, CustomField.MESSAGE)
    }
    BottomSheet(
        title = stringResource(
            if (isExisting) Res.string.inspector_edit_filter else Res.string.inspector_add_filter,
        ),
        onDismiss = { controller.editedFilter = null },
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_cancel),
                onClick = { controller.editedFilter = null },
            )
        },
        trailing = {
            SheetConfirmButton(stringResource(Res.string.inspector_done)) {
                if (!isInvalid) {
                    val list = controller.filters.customFilters
                    controller.filters = controller.filters.copy(
                        customFilters = if (isExisting) {
                            list.map { if (it.id == filter.id) filter else it }
                        } else {
                            list + filter
                        },
                    )
                    controller.editedFilter = null
                }
            }
        },
    ) {
        Card {
            MatchOptionsRow(filter.options) { filter = filter.copy(options = it) }
            CardSeparator()
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_field),
                    style = textStyle(size = 17, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                Picker(filter.field, fields, { fieldTitle(it) }) { filter = filter.copy(field = it) }
            }
            CardSeparator()
            FormRow {
                FormField(
                    value = filter.value,
                    placeholder = stringResource(Res.string.inspector_value),
                    onValueChange = { filter = filter.copy(value = it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    isNumeric = false,
                )
            }
            CardSeparator()
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_inverted),
                    style = textStyle(size = 17, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                Switch(filter.isInverted) { filter = filter.copy(isInverted = it) }
            }
        }
        if (isInvalid) {
            Label(
                text = stringResource(Res.string.inspector_invalid_regex),
                style = textStyle(size = 13, color = colors.red),
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
            )
        }
    }
}
