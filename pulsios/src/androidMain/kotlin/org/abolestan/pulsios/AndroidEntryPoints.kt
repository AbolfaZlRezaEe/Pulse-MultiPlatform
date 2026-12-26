package org.abolestan.pulsios

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.model.NetworkTaskRecord

internal class AndroidEntryPoints(
    private val context: Context,
) {
    private companion object {
        const val CHANNEL_ID = "pulsios"
        const val SHORTCUT_ID = "pulsios"
        const val NOTIFICATION_ID = 4117
        const val NOTIFICATION_LINES = 5
        const val UPDATE_INTERVAL = 800L
    }

    fun register() {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            runCatching(::addShortcut)
            createChannel()
            var shownLines = emptyList<String>()
            Pulsios.store.snapshot.collect { snapshot ->
                val lines = snapshot.tasks
                    .takeLast(NOTIFICATION_LINES)
                    .filter { it.sessionId == snapshot.currentSessionId }
                    .reversed()
                    .map(::line)
                if (lines.isNotEmpty() && lines != shownLines) {
                    shownLines = lines
                    runCatching { show(lines) }
                }
                delay(UPDATE_INTERVAL)
            }
        }
    }

    private fun line(task: NetworkTaskRecord): String {
        val status = task.response?.statusCode?.toString() ?: "…"
        return "$status ${task.method} ${UrlParts(task.url).path}"
    }

    private fun launchIntent(): Intent = Intent(context, PulsiosActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun addShortcut() {
        val label = context.getString(R.string.pulsios_label)
        val shortcut = ShortcutInfoCompat.Builder(context, SHORTCUT_ID)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, R.drawable.svg_ic_pulsios_shortcut))
            .setIntent(launchIntent())
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.pulsios_label),
            NotificationManager.IMPORTANCE_LOW,
        )
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun show(lines: List<String>) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val style = NotificationCompat.InboxStyle()
        lines.forEach(style::addLine)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.svg_ic_inspector_notification)
            .setContentTitle(context.getString(R.string.pulsios_notification))
            .setStyle(style)
            .setOnlyAlertOnce(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent(),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
