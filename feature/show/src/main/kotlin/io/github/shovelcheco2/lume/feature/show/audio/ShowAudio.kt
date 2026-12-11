package io.github.shovelcheco2.lume.feature.show.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.shovelcheco2.lume.feature.show.R
import io.github.shovelcheco2.lume.feature.show.engine.BuiltInTrack
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource
import io.github.shovelcheco2.lume.feature.show.engine.ShowMusic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.media3.common.AudioAttributes as Media3Attributes

@get:RawRes
val BuiltInTrack.rawRes: Int
    get() = when (this) {
        BuiltInTrack.MusicBox -> R.raw.show_track_merfolk
        BuiltInTrack.Beach -> R.raw.show_track_beach
        BuiltInTrack.Softly -> R.raw.show_track_softly
    }

@get:StringRes
val BuiltInTrack.titleRes: Int
    get() = when (this) {
        BuiltInTrack.MusicBox -> R.string.show_track_music_box
        BuiltInTrack.Beach -> R.string.show_track_beach
        BuiltInTrack.Softly -> R.string.show_track_softly
    }

/**
 * Music of a show, in its own player. The show takes audio focus here once for music and video together: video
 * players run without focus so that starting one does not pause the music, which is lowered instead.
 */
class ShowAudio(private val context: Context) : ShowMusic {
    override var onInterrupted: (() -> Unit)? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            Media3Attributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            false,
        )
        .build()
        .apply { repeatMode = Player.REPEAT_MODE_ONE }

    private var source: MusicSource = MusicSource.None
    private var wantPlaying = false
    private var ducked = false
    private var fade: Job? = null
    private var hasFocus = false
    private var noisyRegistered = false

    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build(),
        )
        .setOnAudioFocusChangeListener { change ->
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    hasFocus = false
                    onInterrupted?.invoke()
                }
                // Another app took audio: the show waits paused for the user rather than resuming on its own.
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> onInterrupted?.invoke()
                AudioManager.AUDIOFOCUS_GAIN -> hasFocus = true
            }
        }
        .build()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onInterrupted?.invoke()
        }
    }

    override fun setSource(source: MusicSource) {
        if (source == this.source) return
        this.source = source
        val uri = uriOf(source)
        if (uri == null) {
            player.stop()
            player.clearMediaItems()
            return
        }
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = wantPlaying
    }

    override fun play() {
        wantPlaying = true
        requestFocus()
        registerNoisy(true)
        player.volume = targetVolume()
        player.play()
    }

    override fun pause() {
        wantPlaying = false
        fade?.cancel()
        registerNoisy(false)
        player.pause()
    }

    override fun duck(ducked: Boolean) {
        if (ducked == this.ducked) return
        this.ducked = ducked
        val from = player.volume
        val to = targetVolume()
        fade?.cancel()
        fade = scope.launch {
            val steps = (DUCK_FADE_MS / FRAME_MS).toInt()
            for (i in 1..steps) {
                delay(FRAME_MS)
                player.volume = from + (to - from) * i / steps
            }
        }
    }

    override fun release() {
        wantPlaying = false
        scope.cancel()
        registerNoisy(false)
        if (hasFocus) audioManager.abandonAudioFocusRequest(focusRequest)
        hasFocus = false
        player.release()
    }

    private fun targetVolume() = if (ducked) DUCKED_VOLUME else 1f

    private fun requestFocus() {
        if (hasFocus) return
        hasFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun registerNoisy(on: Boolean) {
        if (on == noisyRegistered) return
        noisyRegistered = on
        if (on) {
            context.registerReceiver(
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                Context.RECEIVER_NOT_EXPORTED,
            )
        } else {
            context.unregisterReceiver(noisyReceiver)
        }
    }

    private fun uriOf(source: MusicSource): Uri? = when (source) {
        MusicSource.None -> null
        is MusicSource.BuiltIn -> Uri.parse("android.resource://${context.packageName}/${source.track.rawRes}")
        is MusicSource.Device -> source.uri
    }

    companion object {
        const val DUCKED_VOLUME = 0.15f
        const val DUCK_FADE_MS = 300L
        private const val FRAME_MS = 16L
    }
}
