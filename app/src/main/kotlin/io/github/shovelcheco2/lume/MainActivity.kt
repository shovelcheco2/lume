package io.github.shovelcheco2.lume

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.feature.library.LocalPeekPlayers
import io.github.shovelcheco2.lume.launch.LaunchLinks
import io.github.shovelcheco2.lume.launch.LaunchTarget
import io.github.shovelcheco2.lume.widget.FeaturedWidget
import javax.inject.Inject

// A FragmentActivity so the biometric prompt that guards Itens Ocultos and Apagados can attach to it.
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var permissions: MediaPermissions
    @Inject lateinit var mediaSync: MediaSync
    @Inject lateinit var playerPool: LumePlayerPool

    private var launch by mutableStateOf<LaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity already acted on its intent.
        if (savedInstanceState == null) launch = targetOf(intent)
        setContent {
            LumeTheme {
                CompositionLocalProvider(LocalPeekPlayers provides playerPool) {
                    LumeApp(
                        launch = launch,
                        onLaunchHandled = { launch = null },
                        // Opened to show another app's file: closing the viewer goes back to that app.
                        onExternalClosed = { target -> if (target is LaunchTarget.External) finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        targetOf(intent)?.let { launch = it }
    }

    override fun onResume() {
        super.onResume()
        // Grants (especially partial selections) can change while the app is in the background.
        permissions.refresh()
        mediaSync.requestSync()
    }

    override fun onStop() {
        super.onStop()
        // Items may have been hidden or deleted while the app was open; the widget must not keep showing them.
        FeaturedWidget.refresh(applicationContext)
    }

    private fun targetOf(intent: Intent?): LaunchTarget? {
        val data = intent?.data ?: return null
        return LaunchLinks.parse(
            action = intent.action,
            uri = data.toString(),
            scheme = data.scheme,
            host = data.host,
            pathSegments = data.pathSegments,
            mimeType = intent.type ?: runCatching { intent.resolveType(this) }.getOrNull(),
        )
    }
}
