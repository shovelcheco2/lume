package io.github.shovelcheco2.lume.launch

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.net.toUri
import io.github.shovelcheco2.lume.MainActivity
import io.github.shovelcheco2.lume.R

/**
 * Long-press shortcuts of the launcher icon. Published from code rather than XML because static shortcuts name a
 * fixed package and activity, which the debug suffix and the launcher-name aliases would both break; the system drops
 * dynamic shortcuts when the alias they hang on is switched off, so they are set again on every start.
 */
object AppShortcuts {

    fun publish(context: Context) {
        val shortcuts = AppShortcut.entries.mapIndexed { rank, shortcut ->
            val (label, icon) = when (shortcut) {
                AppShortcut.SEARCH -> R.string.shortcut_search to R.drawable.ic_shortcut_search
                AppShortcut.FAVORITES -> R.string.shortcut_favorites to R.drawable.ic_shortcut_favorites
                AppShortcut.RECENTS -> R.string.shortcut_recents to R.drawable.ic_shortcut_recents
                AppShortcut.MEMORIES -> R.string.shortcut_memories to R.drawable.ic_shortcut_memories
            }
            ShortcutInfoCompat.Builder(context, shortcut.id)
                .setShortLabel(context.getString(label))
                .setIcon(IconCompat.createWithResource(context, icon))
                .setRank(rank)
                .setIntent(
                    Intent(Intent.ACTION_VIEW, LaunchLinks.shortcut(shortcut).toUri())
                        .setClass(context, MainActivity::class.java),
                )
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}
