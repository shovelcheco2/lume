package io.github.shovelcheco2.lume.feature.show.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource

/**
 * Opens the system document picker for an audio file. The read grant is persisted so the same track still plays
 * in later shows. Call the returned function to launch.
 */
@Composable
fun rememberMusicPicker(onPicked: (MusicSource.Device) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPicked(deviceMusic(context, uri))
    }
    return { launcher.launch(arrayOf("audio/*")) }
}

internal fun deviceMusic(context: Context, uri: Uri): MusicSource.Device {
    runCatching {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    return MusicSource.Device(uri, name?.substringBeforeLast('.'))
}

fun MusicSource.Device.isReadable(context: Context): Boolean =
    runCatching { context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)
