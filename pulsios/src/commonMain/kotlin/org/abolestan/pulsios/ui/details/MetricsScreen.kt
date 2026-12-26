package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.format.statusDescription
import org.abolestan.pulsios.model.FetchType
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_cache_lookup
import org.abolestan.pulsios.resources.inspector_connection
import org.abolestan.pulsios.resources.inspector_dns
import org.abolestan.pulsios.resources.inspector_download
import org.abolestan.pulsios.resources.inspector_local_cache
import org.abolestan.pulsios.resources.inspector_lookup
import org.abolestan.pulsios.resources.inspector_metrics
import org.abolestan.pulsios.resources.inspector_network_load
import org.abolestan.pulsios.resources.inspector_no_response
import org.abolestan.pulsios.resources.inspector_queued
import org.abolestan.pulsios.resources.inspector_request
import org.abolestan.pulsios.resources.inspector_response
import org.abolestan.pulsios.resources.inspector_scheduling
import org.abolestan.pulsios.resources.inspector_secure
import org.abolestan.pulsios.resources.inspector_server_push
import org.abolestan.pulsios.resources.inspector_tcp
import org.abolestan.pulsios.resources.inspector_total
import org.abolestan.pulsios.resources.inspector_waiting
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.TextSource
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val ERROR_STATUS = 400

@Composable
internal fun MetricsScreen(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    val colors = LocalInspectorColors.current
    val metrics = task.metrics
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        NavigationBar(
            title = stringResource(Res.string.inspector_metrics),
            onBack = { controller.backButtonClicked() },
            background = colors.groupedBackground,
        )
        if (metrics == null) return
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            items(metrics.transactions.size) { index ->
                val transaction = metrics.transactions[index]
                Box(modifier = Modifier.padding(top = if (index == 0) 20.dp else 0.dp)) {
                    Card {
                        TransactionStatus(task, transaction)
                        CardSeparator()
                        TimingChart(transaction, metrics.taskStart, metrics.transactions.size > 1)
                        CardSeparator()
                        TransactionSummary(transaction) {
                            controller.open(InspectorRoute.Transaction(task.id, index))
                        }
                        CardSeparator()
                        RequestInfoRow(task) {
                            controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_DETAILS))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionStatus(
    task: NetworkTaskRecord,
    transaction: TransactionRecord,
) {
    val colors = LocalInspectorColors.current
    val code = transaction.response?.statusCode
    val isSuccess = code != null && code < ERROR_STATUS
    val color = if (isSuccess) colors.green else colors.red
    val timing = transaction.timing
    val start = timing.fetchStart
    val end = timing.responseEnd
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Symbol(
            icon = if (isSuccess) InspectorIcons.checkCircleFill else InspectorIcons.errorOctagonFill,
            tint = color,
            size = 20.dp,
        )
        Label(
            text = code?.let(::statusDescription) ?: stringResource(Res.string.inspector_no_response),
            style = textStyle(
                size = 18,
                color = color,
                weight = FontWeight.Medium,
            ),
            modifier = Modifier.weight(1f),
        )
        Label(
            text = formatDuration(
                if (start != null && end != null) end - start else task.durationMillis,
            ),
            style = textStyle(size = 16, color = colors.secondary).copy(fontFamily = FontFamily.Monospace),
        )
    }
}

@Composable
private fun TimingChart(
    transaction: TransactionRecord,
    taskStart: Long,
    isTotalShown: Boolean,
) {
    val colors = LocalInspectorColors.current
    val timing = transaction.timing
    fun bar(
        title: String,
        start: Long?,
        end: Long?,
        color: Color,
    ): TimingBar? = if (start == null || end == null || end < start) null else TimingBar(title, start, end, color)

    val firstActivity = timing.domainLookupStart ?: timing.connectStart ?: timing.requestStart
    val sections = if (transaction.fetchType == FetchType.LOCAL_CACHE) {
        listOf(
            stringResource(Res.string.inspector_local_cache) to listOfNotNull(
                bar(
                    title = stringResource(Res.string.inspector_lookup),
                    start = timing.fetchStart ?: timing.requestStart,
                    end = timing.responseEnd,
                    color = colors.teal,
                ),
            ),
        )
    } else {
        listOf(
            stringResource(Res.string.inspector_scheduling) to listOfNotNull(
                bar(stringResource(Res.string.inspector_queued), taskStart, firstActivity, colors.gray4),
            ),
            stringResource(Res.string.inspector_connection) to listOfNotNull(
                bar(
                    title = stringResource(Res.string.inspector_dns),
                    start = timing.domainLookupStart,
                    end = timing.domainLookupEnd,
                    color = colors.purple,
                ),
                bar(stringResource(Res.string.inspector_tcp), timing.connectStart, timing.connectEnd, colors.yellow),
                bar(
                    title = stringResource(Res.string.inspector_secure),
                    start = timing.secureConnectionStart,
                    end = timing.secureConnectionEnd,
                    color = colors.red,
                ),
            ),
            stringResource(Res.string.inspector_response) to listOfNotNull(
                bar(stringResource(Res.string.inspector_request), timing.requestStart, timing.requestEnd, colors.green),
                bar(stringResource(Res.string.inspector_waiting), timing.requestEnd, timing.responseStart, colors.gray3),
                bar(
                    title = stringResource(Res.string.inspector_download),
                    start = timing.responseStart,
                    end = timing.responseEnd,
                    color = colors.accent,
                ),
            ),
        )
    }.filter { it.second.isNotEmpty() }
    val bars = sections.flatMap { it.second }
    if (bars.isEmpty()) return
    val origin = bars.minOf { it.start }
    val span = (bars.maxOf { it.end } - origin).coerceAtLeast(1)
    val total = stringResource(Res.string.inspector_total)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val totals = if (isTotalShown) {
            listOf(total to listOf(TimingBar(total, origin, origin + span, colors.gray2)))
        } else {
            emptyList()
        }
        (sections + totals).forEach { section ->
            Label(
                text = section.first,
                style = textStyle(
                    size = 17,
                    color = colors.primary,
                    weight = FontWeight.Medium,
                ),
                modifier = Modifier.padding(top = 6.dp),
            )
            section.second.forEach { TimingRow(it, origin, span) }
        }
    }
}

@Composable
private fun TimingRow(
    bar: TimingBar,
    origin: Long,
    span: Long,
) {
    val colors = LocalInspectorColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Label(
            text = bar.title,
            style = textStyle(size = 13, color = colors.secondary),
            modifier = Modifier.width(76.dp),
            maxLines = 1,
        )
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(14.dp),
        ) {
            val width = (maxWidth * ((bar.end - bar.start).toFloat() / span)).coerceAtLeast(2.dp)
            val offset = (maxWidth * ((bar.start - origin).toFloat() / span)).coerceAtMost(maxWidth - width)
            Box(
                modifier = Modifier
                    .offset(x = offset)
                    .width(width)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(bar.color),
            )
        }
        Label(
            text = formatDuration(bar.end - bar.start, true),
            style = textStyle(size = 12, color = colors.secondary)
                .copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.End),
            modifier = Modifier.width(62.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun TransactionSummary(
    transaction: TransactionRecord,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val title = stringResource(
        when (transaction.fetchType) {
            FetchType.LOCAL_CACHE -> Res.string.inspector_cache_lookup
            FetchType.SERVER_PUSH -> Res.string.inspector_server_push
            else -> Res.string.inspector_network_load
        },
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Label(title, textStyle(size = 17, color = colors.primary))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val style = textStyle(size = 13, color = colors.secondary)
                Symbol(InspectorIcons.arrowUpCircle, colors.secondary, 13.dp)
                Label(formatBytes(transaction.transferSize.totalBytesSent), style)
                Spacer(Modifier.width(6.dp))
                Symbol(InspectorIcons.arrowDownCircle, colors.secondary, 13.dp)
                Label(formatBytes(transaction.transferSize.totalBytesReceived), style)
            }
        }
        Disclosure()
    }
}
