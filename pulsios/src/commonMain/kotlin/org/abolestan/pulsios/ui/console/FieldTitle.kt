package org.abolestan.pulsios.ui.console

import androidx.compose.runtime.Composable
import org.abolestan.pulsios.display.TaskField
import org.abolestan.pulsios.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun fieldTitle(field: TaskField): String = when (field) {
    TaskField.Method -> stringResource(Res.string.inspector_field_method)
    TaskField.RequestSize -> stringResource(Res.string.inspector_field_request_size)
    TaskField.ResponseSize -> stringResource(Res.string.inspector_field_response_size)
    TaskField.ResponseContentType -> stringResource(Res.string.inspector_field_response_type)
    TaskField.Duration -> stringResource(Res.string.inspector_field_duration)
    TaskField.Host -> stringResource(Res.string.inspector_field_host)
    TaskField.StatusCode -> stringResource(Res.string.inspector_field_status_code)
    TaskField.TaskType -> stringResource(Res.string.inspector_field_task_type)
    TaskField.TaskDescription -> stringResource(Res.string.inspector_field_task_description)
    is TaskField.RequestHeader -> field.name
    is TaskField.ResponseHeader -> field.name
    is TaskField.Url -> stringResource(Res.string.inspector_field_url)
    is TaskField.Custom -> field.title
}
