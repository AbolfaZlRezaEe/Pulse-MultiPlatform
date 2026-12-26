package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.requestCookies
import org.abolestan.pulsios.format.responseCookies
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_cookie_domain
import org.abolestan.pulsios.resources.inspector_cookie_expires
import org.abolestan.pulsios.resources.inspector_cookie_http_only
import org.abolestan.pulsios.resources.inspector_cookie_name
import org.abolestan.pulsios.resources.inspector_cookie_path
import org.abolestan.pulsios.resources.inspector_cookie_secure
import org.abolestan.pulsios.resources.inspector_cookie_session_only
import org.abolestan.pulsios.resources.inspector_cookie_value
import org.abolestan.pulsios.resources.inspector_empty
import org.abolestan.pulsios.resources.inspector_no
import org.abolestan.pulsios.resources.inspector_request_cookies
import org.abolestan.pulsios.resources.inspector_response_cookies
import org.abolestan.pulsios.resources.inspector_yes
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.monoStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CookiesScreen(
    controller: InspectorController,
    task: NetworkTaskRecord,
    isRequest: Boolean,
) {
    val colors = LocalInspectorColors.current
    val cookies = if (isRequest) {
        requestCookies((task.currentRequest ?: task.originalRequest).headers)
    } else {
        responseCookies(task.response?.headers.orEmpty())
    }
    val tints = listOf(colors.accent, colors.purple, colors.orange, colors.red, colors.indigo, colors.green)
    val yes = stringResource(Res.string.inspector_yes)
    val no = stringResource(Res.string.inspector_no)
    val keys = listOf(
        Res.string.inspector_cookie_name,
        Res.string.inspector_cookie_value,
        Res.string.inspector_cookie_domain,
        Res.string.inspector_cookie_path,
        Res.string.inspector_cookie_expires,
        Res.string.inspector_cookie_secure,
        Res.string.inspector_cookie_http_only,
        Res.string.inspector_cookie_session_only,
    ).map { stringResource(it) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        NavigationBar(
            title = stringResource(
                if (isRequest) Res.string.inspector_request_cookies else Res.string.inspector_response_cookies,
            ),
            onBack = { controller.backButtonClicked() },
        )
        if (cookies.isEmpty()) {
            Placeholder(
                icon = InspectorIcons.lock,
                title = stringResource(Res.string.inspector_empty),
            )
        }
        SelectionContainer {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(cookies.size) { index ->
                    val cookie = cookies[index]
                    val values = listOf(
                        cookie.name,
                        cookie.value,
                        cookie.domain,
                        cookie.path,
                        cookie.expires,
                        if (cookie.isSecure) yes else no,
                        if (cookie.isHttpOnly) yes else no,
                        if (cookie.expires.isEmpty()) yes else no,
                    )
                    val text = buildAnnotatedString {
                        keys.zip(values).forEachIndexed { line, (key, value) ->
                            if (line > 0) append('\n')
                            withStyle(
                                SpanStyle(
                                    color = tints[index % tints.size],
                                    fontWeight = FontWeight.Medium,
                                ),
                            ) { append(key) }
                            append(": $value")
                        }
                    }
                    BasicText(
                        text = text,
                        style = monoStyle(size = 13, color = colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
