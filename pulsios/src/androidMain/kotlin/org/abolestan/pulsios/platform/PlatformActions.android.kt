package org.abolestan.pulsios.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.remote.LocalNetworkAccess

private const val PICKED_PREFIX = "picked"
private const val PICKED_SUFFIX = ".pulsios"
private const val DEFAULT_ANIMATOR_SCALE = 1f
private const val ANY_TYPE = "*/*"
private const val PICKED_LIMIT = 512L * 1_048_576

@Composable
internal actual fun rememberArchivePicker(onPicked: (PickedArchive) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { copy(context, uri) }.getOrNull() }?.let(onPicked)
            }
        }
    }
    return { launcher.launch(arrayOf(ANY_TYPE)) }
}

@Composable
internal actual fun rememberLocalNetworkRequest(onFinished: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onFinished() }
    return {
        if (LocalNetworkAccess.isGranted(context)) onFinished() else launcher.launch(LocalNetworkAccess.PERMISSION)
    }
}

@Composable
internal actual fun isMotionReduced(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, DEFAULT_ANIMATOR_SCALE) == 0f
    }
}

@Composable
internal actual fun rememberSettingsOpener(): (() -> Unit)? {
    val context = LocalContext.current
    return {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }
}

private fun copy(
    context: Context,
    uri: Uri,
): PickedArchive {
    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
        .orEmpty()
    val file = File.createTempFile(PICKED_PREFIX, PICKED_SUFFIX, context.cacheDir)
    try {
        checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            file.outputStream().use { output -> copyLimited(input, output) }
        }
    } catch (error: Exception) {
        file.delete()
        throw error
    }
    return PickedArchive(
        file = file.toOkioPath(),
        name = name,
        isTemporary = true,
    )
}

private fun copyLimited(
    input: InputStream,
    output: OutputStream,
) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var copied = 0L
    var count = input.read(buffer)
    while (count >= 0) {
        copied += count
        require(copied <= PICKED_LIMIT) { "The archive is too large" }
        output.write(buffer, 0, count)
        count = input.read(buffer)
    }
}
