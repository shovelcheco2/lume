package io.github.shovelcheco2.lume.core.media.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class MediaPermissionState {
    Full,

    Partial,
    Denied,
    ;

    val canRead: Boolean get() = this != Denied
}

interface MediaPermissions {
    val state: StateFlow<MediaPermissionState>

    fun refresh(): MediaPermissionState

    companion object {
        /**
         * Requesting all three again while in [MediaPermissionState.Partial] makes the system show the
         * photo selector, which is how the user adds or removes selected items.
         */
        val REQUESTED = arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )

        fun currentState(context: Context): MediaPermissionState {
            fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
            return when {
                granted(Manifest.permission.READ_MEDIA_IMAGES) && granted(Manifest.permission.READ_MEDIA_VIDEO) ->
                    MediaPermissionState.Full
                granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> MediaPermissionState.Partial
                // Images only (videos refused) still gives a readable library.
                granted(Manifest.permission.READ_MEDIA_IMAGES) -> MediaPermissionState.Full
                else -> MediaPermissionState.Denied
            }
        }
    }
}

@Singleton
class AndroidMediaPermissions @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : MediaPermissions {
    private val _state = MutableStateFlow(MediaPermissions.currentState(context))
    override val state: StateFlow<MediaPermissionState> = _state.asStateFlow()

    override fun refresh(): MediaPermissionState =
        MediaPermissions.currentState(context).also { _state.value = it }
}

class RequestMediaPermission : ActivityResultContract<Unit, MediaPermissionState>() {
    private val delegate = ActivityResultContracts.RequestMultiplePermissions()
    private var appContext: Context? = null

    override fun createIntent(context: Context, input: Unit): Intent {
        appContext = context.applicationContext
        return delegate.createIntent(context, MediaPermissions.REQUESTED)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): MediaPermissionState {
        appContext?.let { return MediaPermissions.currentState(it) }
        val result = delegate.parseResult(resultCode, intent)
        return when {
            result[Manifest.permission.READ_MEDIA_IMAGES] == true -> MediaPermissionState.Full
            result[Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] == true -> MediaPermissionState.Partial
            else -> MediaPermissionState.Denied
        }
    }
}
