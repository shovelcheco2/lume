package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import io.github.shovelcheco2.lume.feature.show.ui.ShowLauncher
import io.github.shovelcheco2.lume.feature.show.ui.ShowRequest

object MemoriesRoutes {
    const val LIST = "memories"
    const val ARG_ID = "id"
    const val PLAYER = "memories/play/{$ARG_ID}"

    const val AD_HOC = -1L

    fun player(id: Long) = "memories/play/$id"

    fun isPlayerRoute(route: String?): Boolean = route == PLAYER
}

fun NavController.playMemory(id: Long) {
    ShowLauncher.prepare(ShowRequest.Memory(id))
    navigate(MemoriesRoutes.player(id)) { launchSingleTop = true }
}

fun NavController.playMovie(request: ShowRequest.Movie) {
    ShowLauncher.prepare(request)
    navigate(MemoriesRoutes.player(MemoriesRoutes.AD_HOC)) { launchSingleTop = true }
}

fun NavGraphBuilder.memoriesGraph(nav: NavController) {
    composable(MemoriesRoutes.LIST) {
        MemoriesRoute(onBack = { nav.popBackStack() }, onPlay = { nav.playMemory(it) })
    }
    composable(MemoriesRoutes.PLAYER, arguments = listOf(navArgument(MemoriesRoutes.ARG_ID) { type = NavType.LongType })) {
        MemoryPlayerRoute(onClose = { nav.popBackStack() })
    }
}
