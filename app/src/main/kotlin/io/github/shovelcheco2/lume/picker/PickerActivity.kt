package io.github.shovelcheco2.lume.picker

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.collections.MediaPickerRoute
import io.github.shovelcheco2.lume.launch.PickerIntents

@AndroidEntryPoint
class PickerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val request = PickerIntents.request(
            action = intent.action,
            type = intent.resolveType(this),
            extraMimeTypes = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList(),
            allowMultiple = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false),
            dataPath = intent.data?.path,
        )
        if (request == null) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        setContent {
            LumeTheme {
                MediaPickerRoute(
                    request = request,
                    onCancel = {
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    },
                    onPicked = { items ->
                        setResult(Activity.RESULT_OK, resultIntent(items))
                        finish()
                    },
                )
            }
        }
    }

    private fun resultIntent(items: List<MediaItem>): Intent {
        val description = ClipDescription(null, PickerIntents.clipMimeTypes(items.map { it.mimeType }).toTypedArray())
        val clip = ClipData(description, ClipData.Item(items.first().uri))
        items.drop(1).forEach { clip.addItem(ClipData.Item(it.uri)) }
        return Intent()
            .setDataAndType(items.first().uri, items.first().mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .also { it.clipData = clip }
    }
}
