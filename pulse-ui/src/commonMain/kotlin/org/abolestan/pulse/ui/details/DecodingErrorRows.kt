package org.abolestan.pulse.ui.details

import androidx.compose.runtime.Composable
import org.abolestan.pulse.model.DecodingErrorKind
import org.abolestan.pulse.model.DecodingErrorRecord
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_coding_path
import org.abolestan.pulse.resources.inspector_debug_description
import org.abolestan.pulse.resources.inspector_decoding_error
import org.abolestan.pulse.resources.inspector_expected_type
import org.abolestan.pulse.resources.inspector_missing_key
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun decodingErrorRows(error: DecodingErrorRecord): List<Pair<String, String>> = listOf(
    stringResource(Res.string.inspector_decoding_error) to error.kind.label,
    stringResource(Res.string.inspector_expected_type) to error.type,
    stringResource(Res.string.inspector_missing_key) to
        error.key.takeIf { error.kind == DecodingErrorKind.KEY_NOT_FOUND }.orEmpty(),
    stringResource(Res.string.inspector_coding_path) to error.formattedPath,
    stringResource(Res.string.inspector_debug_description) to error.description,
).filter { (_, value) -> value.isNotEmpty() }

@Composable
internal fun decodingErrorSummary(error: DecodingErrorRecord): String =
    decodingErrorRows(error).joinToString("\n") { (title, value) -> "$title: $value" }
