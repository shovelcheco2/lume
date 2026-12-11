package io.github.shovelcheco2.lume.feature.show.engine

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.core.net.toUri

class ShowSettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): ShowSettings {
        val d = ShowSettings()
        if (!prefs.contains(KEY_THEME)) return d
        return ShowSettings(
            theme = enumOr(prefs.getString(KEY_THEME, null), d.theme),
            photoSeconds = prefs.getFloat(KEY_PHOTO_SECONDS, d.photoSeconds)
                .coerceIn(ShowSettings.MIN_PHOTO_SECONDS, ShowSettings.MAX_PHOTO_SECONDS),
            transition = enumOr(prefs.getString(KEY_TRANSITION, null), d.transition),
            videoMode = enumOr(prefs.getString(KEY_VIDEO_MODE, null), d.videoMode),
            videoLimitSeconds = prefs.getInt(KEY_VIDEO_LIMIT, d.videoLimitSeconds),
            musicSource = music(),
            loop = prefs.getBoolean(KEY_LOOP, d.loop),
            shuffle = prefs.getBoolean(KEY_SHUFFLE, d.shuffle),
            playVideoSound = prefs.getBoolean(KEY_VIDEO_SOUND, d.playVideoSound),
            includeVideos = prefs.getBoolean(KEY_INCLUDE_VIDEOS, d.includeVideos),
        )
    }

    fun save(s: ShowSettings) = prefs.edit {
        putString(KEY_THEME, s.theme.name)
        putFloat(KEY_PHOTO_SECONDS, s.photoSeconds)
        putString(KEY_TRANSITION, s.transition.name)
        putString(KEY_VIDEO_MODE, s.videoMode.name)
        putInt(KEY_VIDEO_LIMIT, s.videoLimitSeconds)
        putBoolean(KEY_LOOP, s.loop)
        putBoolean(KEY_SHUFFLE, s.shuffle)
        putBoolean(KEY_VIDEO_SOUND, s.playVideoSound)
        putBoolean(KEY_INCLUDE_VIDEOS, s.includeVideos)
        when (val m = s.musicSource) {
            MusicSource.None -> putString(KEY_MUSIC, NONE).remove(KEY_MUSIC_URI).remove(KEY_MUSIC_TITLE)
            is MusicSource.BuiltIn -> putString(KEY_MUSIC, m.track.name)
            is MusicSource.Device -> putString(KEY_MUSIC, DEVICE)
                .putString(KEY_MUSIC_URI, m.uri.toString())
                .putString(KEY_MUSIC_TITLE, m.title)
        }
    }

    private fun music(): MusicSource = when (val kind = prefs.getString(KEY_MUSIC, NONE)) {
        NONE, null -> MusicSource.None
        DEVICE -> prefs.getString(KEY_MUSIC_URI, null)
            ?.let { MusicSource.Device(it.toUri(), prefs.getString(KEY_MUSIC_TITLE, null)) }
            ?: MusicSource.None
        else -> BuiltInTrack.entries.firstOrNull { it.name == kind }?.let { MusicSource.BuiltIn(it) } ?: MusicSource.None
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    private companion object {
        const val PREFS = "show_settings"
        const val KEY_THEME = "theme"
        const val KEY_PHOTO_SECONDS = "photo_seconds"
        const val KEY_TRANSITION = "transition"
        const val KEY_VIDEO_MODE = "video_mode"
        const val KEY_VIDEO_LIMIT = "video_limit"
        const val KEY_MUSIC = "music"
        const val KEY_MUSIC_URI = "music_uri"
        const val KEY_MUSIC_TITLE = "music_title"
        const val KEY_LOOP = "loop"
        const val KEY_SHUFFLE = "shuffle"
        const val KEY_VIDEO_SOUND = "video_sound"
        const val KEY_INCLUDE_VIDEOS = "include_videos"
        const val NONE = "none"
        const val DEVICE = "device"
    }
}
