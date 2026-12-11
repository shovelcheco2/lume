package io.github.shovelcheco2.lume.feature.collections

import android.net.Uri
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionSection
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.feature.collections.map.CollectionsMapRoute
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesRoutes
import io.github.shovelcheco2.lume.feature.memories.ui.playMovie

object CollectionsRoutes {
    const val SELECT = "select"
    const val DETAIL = "collection/{key}?$SELECT={$SELECT}"
    const val SECTION = "collections/section/{section}"
    const val FOLDER = "collections/folder/{id}"
    const val PLACES = "collections/places"
    const val DUPLICATES = "collections/duplicates"
    const val MAP = "collections/map"

    fun detail(key: String) = "collection/" + Uri.encode(key)

    fun place(latitude: Double, longitude: Double, city: String? = null): String {
        val box = MediaFilter.Area(latitude - PLACE_RADIUS, latitude + PLACE_RADIUS, longitude - PLACE_RADIUS, longitude + PLACE_RADIUS)
        return detail(DetailKeys.area(box, city))
    }

    fun person(id: Long) = detail(CollectionRef.PersonRef(id).key)

    private const val PLACE_RADIUS = 0.03

    fun selecting(key: String) = detail(key) + "?$SELECT=true"

    fun section(section: CollectionSection): String = when (section) {
        CollectionSection.FEATURED -> detail(DetailKeys.FEATURED)
        CollectionSection.MEMORIES -> MemoriesRoutes.LIST
        else -> "collections/section/${section.name}"
    }

    fun folder(id: Long) = "collections/folder/$id"

    fun forKey(key: String): String = when {
        key.startsWith(CollectionsViewModel.FOLDER_PREFIX) -> folder(key.removePrefix(CollectionsViewModel.FOLDER_PREFIX).toLong())
        key == CollectionsViewModel.MAP_KEY -> MAP
        key == CollectionsViewModel.DUPLICATES_KEY -> DUPLICATES
        else -> detail(key)
    }

    fun isCollectionsRoute(route: String?): Boolean =
        route == DETAIL || route == SECTION || route == FOLDER || route == PLACES || route == MAP || route == DUPLICATES
}

fun NavGraphBuilder.collectionsGraph(nav: NavController, onSearch: () -> Unit = {}) {
    val navigate: (String) -> Unit = { nav.navigate(it) }
    // Pops only while the entry is still on top: a second request from the same screen (a delete reported twice, a
    // tap during the exit animation) would otherwise pop the screen under it and leave the NavHost empty.
    val backFrom: (NavBackStackEntry) -> () -> Unit = { entry ->
        { if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack() }
    }
    composable(
        CollectionsRoutes.DETAIL,
        arguments = listOf(
            navArgument("key") { type = NavType.StringType },
            navArgument(CollectionsRoutes.SELECT) {
                type = NavType.BoolType
                defaultValue = false
            },
        ),
    ) { entry ->
        CollectionDetailRoute(
            onBack = remember(entry) { backFrom(entry) },
            onSearch = onSearch,
            onPlayMovie = { nav.playMovie(it) },
            onNavigate = { nav.navigate(it) },
        )
    }
    composable(CollectionsRoutes.SECTION, arguments = listOf(navArgument("section") { type = NavType.StringType })) { entry ->
        val section = CollectionSection.entries.firstOrNull { it.name == entry.arguments?.getString("section") }
            ?: CollectionSection.ALBUMS
        CollectionsSectionRoute(section, onBack = remember(entry) { backFrom(entry) }, onNavigate = navigate)
    }
    composable(CollectionsRoutes.PLACES) { entry ->
        CollectionsPlacesRoute(onBack = remember(entry) { backFrom(entry) }, onNavigate = navigate)
    }
    composable(CollectionsRoutes.DUPLICATES) { entry ->
        DuplicatesRoute(onBack = remember(entry) { backFrom(entry) })
    }
    composable(CollectionsRoutes.MAP) { entry ->
        CollectionsMapRoute(onBack = remember(entry) { backFrom(entry) }, onNavigate = navigate)
    }
    composable(CollectionsRoutes.FOLDER, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
        CollectionsFolderRoute(entry.arguments?.getLong("id") ?: 0L, onBack = remember(entry) { backFrom(entry) }, onNavigate = navigate)
    }
}
