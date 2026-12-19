package io.github.shovelcheco2.lume.core.media.settings

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LumeSettings @Inject constructor(@param:ApplicationContext context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val viewerPrefs: SharedPreferences = context.getSharedPreferences(VIEWER_PREFS, Context.MODE_PRIVATE)

    private val _name = MutableStateFlow(prefs.getString(KEY_NAME, "").orEmpty())
    val name: StateFlow<String> = _name.asStateFlow()

    private val _autoPlayMotion = MutableStateFlow(prefs.getBoolean(KEY_AUTOPLAY_MOTION, true))
    val autoPlayMotion: StateFlow<Boolean> = _autoPlayMotion.asStateFlow()

    private val _loopVideos = MutableStateFlow(viewerPrefs.getBoolean(KEY_LOOP, false))
    val loopVideos: StateFlow<Boolean> = _loopVideos.asStateFlow()

    private val _fullHdr = MutableStateFlow(prefs.getBoolean(KEY_FULL_HDR, true))
    val fullHdr: StateFlow<Boolean> = _fullHdr.asStateFlow()

    private val _showFeatured = MutableStateFlow(prefs.getBoolean(KEY_SHOW_FEATURED, true))
    val showFeatured: StateFlow<Boolean> = _showFeatured.asStateFlow()

    private val _showHolidays = MutableStateFlow(prefs.getBoolean(KEY_SHOW_HOLIDAYS, true))
    val showHolidays: StateFlow<Boolean> = _showHolidays.asStateFlow()

    private val _hideWhatsApp = MutableStateFlow(prefs.getBoolean(KEY_HIDE_WHATSAPP, false))
    val hideWhatsApp: StateFlow<Boolean> = _hideWhatsApp.asStateFlow()

    fun setName(name: String) {
        val clean = name.trim()
        _name.value = clean
        prefs.edit().putString(KEY_NAME, clean).apply()
    }

    fun setAutoPlayMotion(on: Boolean) = put(_autoPlayMotion, KEY_AUTOPLAY_MOTION, on)
    fun setFullHdr(on: Boolean) = put(_fullHdr, KEY_FULL_HDR, on)
    fun setShowFeatured(on: Boolean) = put(_showFeatured, KEY_SHOW_FEATURED, on)
    fun setShowHolidays(on: Boolean) = put(_showHolidays, KEY_SHOW_HOLIDAYS, on)
    fun setHideWhatsApp(on: Boolean) = put(_hideWhatsApp, KEY_HIDE_WHATSAPP, on)

    fun setLoopVideos(on: Boolean) {
        _loopVideos.value = on
        viewerPrefs.edit().putBoolean(KEY_LOOP, on).apply()
    }

    private fun put(state: MutableStateFlow<Boolean>, key: String, on: Boolean) {
        state.value = on
        prefs.edit().putBoolean(key, on).apply()
    }

    companion object {
        private const val PREFS = "settings"
        private const val VIEWER_PREFS = "viewer"
        private const val KEY_NAME = "name"
        private const val KEY_AUTOPLAY_MOTION = "autoplay_motion"
        private const val KEY_LOOP = "loop"
        private const val KEY_FULL_HDR = "full_hdr"
        private const val KEY_SHOW_FEATURED = "show_featured"
        private const val KEY_SHOW_HOLIDAYS = "show_holidays"
        private const val KEY_HIDE_WHATSAPP = "hide_whatsapp"

        fun initials(name: String): String {
            val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return ""
            val first = words.first().first()
            val last = if (words.size > 1) words.last().first() else null
            return buildString {
                append(first.uppercaseChar())
                if (last != null) append(last.uppercaseChar())
            }
        }
    }
}
