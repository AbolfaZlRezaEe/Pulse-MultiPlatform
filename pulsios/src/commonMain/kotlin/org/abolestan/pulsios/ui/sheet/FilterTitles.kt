package org.abolestan.pulsios.ui.sheet

import androidx.compose.runtime.Composable
import org.abolestan.pulsios.query.filter.CustomField
import org.abolestan.pulsios.query.filter.MatchKind
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun fieldTitle(field: CustomField): String = stringResource(
    when (field) {
        CustomField.URL -> Res.string.inspector_field_url
        CustomField.HOST -> Res.string.inspector_field_host
        CustomField.PATH -> Res.string.inspector_field_path
        CustomField.METHOD -> Res.string.inspector_field_method
        CustomField.STATUS_CODE -> Res.string.inspector_field_status_code
        CustomField.ERROR_CODE -> Res.string.inspector_field_error_code
        CustomField.ERROR_DOMAIN -> Res.string.inspector_field_error_domain
        CustomField.TASK_DESCRIPTION -> Res.string.inspector_field_task_description
        CustomField.REQUEST_HEADERS -> Res.string.inspector_field_request_headers
        CustomField.RESPONSE_HEADERS -> Res.string.inspector_field_response_headers
        CustomField.LEVEL -> Res.string.inspector_field_level
        CustomField.LABEL -> Res.string.inspector_field_label
        CustomField.MESSAGE -> Res.string.inspector_field_message
    },
)

@Composable
internal fun ruleTitle(rule: MatchRule): String = stringResource(
    when (rule) {
        MatchRule.CONTAINS -> Res.string.inspector_rule_contains
        MatchRule.MATCHES -> Res.string.inspector_rule_matches
        MatchRule.BEGINS -> Res.string.inspector_rule_begins
        MatchRule.ENDS -> Res.string.inspector_rule_ends
        MatchRule.WORD -> Res.string.inspector_rule_word
    },
)

@Composable
internal fun kindTitle(kind: MatchKind): String = stringResource(
    when (kind) {
        MatchKind.TEXT -> Res.string.inspector_match_text
        MatchKind.WORDS -> Res.string.inspector_match_words
        MatchKind.WILDCARD -> Res.string.inspector_match_wildcard
        MatchKind.REGEX -> Res.string.inspector_match_regex
    },
)
