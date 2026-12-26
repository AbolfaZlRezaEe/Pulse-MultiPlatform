package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.query.filter.MatchKind
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Picker
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MatchOptionsRow(
    options: StringOptions,
    onChange: (StringOptions) -> Unit,
) {
    val colors = LocalInspectorColors.current
    FormRow {
        Picker(options.kind, MatchKind.entries, { kindTitle(it) }) { onChange(options.copy(kind = it)) }
        if (options.kind != MatchKind.REGEX) {
            Picker(options.rule, MatchRule.entries, { ruleTitle(it) }) { onChange(options.copy(rule = it)) }
        }
        Spacer(Modifier.weight(1f))
        val description = stringResource(
            if (options.isCaseSensitive) Res.string.inspector_case_sensitive else Res.string.inspector_case_insensitive,
        )
        Box(
            modifier = Modifier
                .clickable { onChange(options.copy(isCaseSensitive = !options.isCaseSensitive)) }
                .padding(4.dp),
        ) {
            Symbol(
                icon = InspectorIcons.textCase,
                tint = if (options.isCaseSensitive) colors.accent else colors.tertiary,
                size = 24.dp,
                description = description,
            )
        }
    }
}
