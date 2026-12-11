package io.github.shovelcheco2.lume.feature.search

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.search.AlbumHit
import io.github.shovelcheco2.lume.core.media.search.IndexProgress
import io.github.shovelcheco2.lume.core.media.search.PlaceGroup
import io.github.shovelcheco2.lume.core.media.search.SearchQuery
import io.github.shovelcheco2.lume.core.media.search.SearchResults
import io.github.shovelcheco2.lume.core.media.search.SearchSuggestion
import io.github.shovelcheco2.lume.core.media.search.SearchType
import io.github.shovelcheco2.lume.core.media.search.TypeHit
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.library.MediaImageRenderer
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class SearchScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean, ui: SearchUi, panel: CompletionPanelState = CompletionPanelState(), segment: Int = 0) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                CompositionLocalProvider(LocalMediaImage provides FakeImage) {
                    val photos = flowOf(PagingData.from(Items)).collectAsLazyPagingItems()
                    val text = flowOf(PagingData.from(Items.take(4))).collectAsLazyPagingItems()
                    SearchScreen(
                        ui = ui,
                        photos = photos,
                        textPhotos = text,
                        callbacks = object : SearchCallbacks {},
                        onClose = {},
                        onNavigate = {},
                        onPlayMemory = {},
                        onOpen = { _, _, _ -> },
                        autoFocus = false,
                        panel = panel,
                        initialSegment = segment,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/search_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun empty() = snap("empty", false, SearchUi())
    @Test fun emptyDark() = snap("empty", true, SearchUi())

    @Test fun suggestions() = snap("suggestions", false, Suggestions)
    @Test fun suggestionsDark() = snap("suggestions", true, Suggestions)

    @Test fun results() = snap("results", false, Results)
    @Test fun resultsDark() = snap("results", true, Results)

    @Test fun completions() = snap("completions", false, Results.copy(text = "pra"), Typing)
    @Test fun completionsDark() = snap("completions", true, Results.copy(text = "pra"), Typing)

    @Test fun typing() = snap("typing", false, November, Typing)
    @Test fun typingDark() = snap("typing", true, November, Typing)

    @Test fun submitted() = snap("submitted", false, November, Submitted)
    @Test fun submittedDark() = snap("submitted", true, November, Submitted)

    @Test fun refocused() = snap("refocused", false, November, Refocused)
    @Test fun refocusedDark() = snap("refocused", true, November, Refocused)

    @Test fun collections() = snap("collections", false, Results, Submitted, segment = 1)
    @Test fun collectionsDark() = snap("collections", true, Results, Submitted, segment = 1)

    @Test fun noResults() = snap("no_results", false, NoResults)
    @Test fun noResultsDark() = snap("no_results", true, NoResults)
}

private val palette = listOf(
    Color(0xFF6FA8DC) to Color(0xFF2E5C8A),
    Color(0xFFF6B26B) to Color(0xFFB45F06),
    Color(0xFF93C47D) to Color(0xFF38761D),
    Color(0xFFE06666) to Color(0xFF85200C),
    Color(0xFFB4A7D6) to Color(0xFF4C3B8A),
    Color(0xFFFFD966) to Color(0xFFBF9000),
    Color(0xFF76A5AF) to Color(0xFF134F5C),
)

private val FakeImage: MediaImageRenderer = { item, _, modifier ->
    val (light, dark) = palette[(item.id % palette.size).toInt()]
    Box(
        modifier.drawBehind {
            drawRect(Brush.verticalGradient(listOf(light, dark)))
            val s = (item.id % 5).toFloat()
            drawCircle(Color.White.copy(alpha = 0.55f), size.minDimension * (0.1f + 0.03f * s), Offset(size.width * (0.25f + 0.12f * s), size.height * 0.3f))
            drawRect(Color.Black.copy(alpha = 0.25f), topLeft = Offset(0f, size.height * (0.62f + 0.04f * s)))
        },
    )
}

private fun item(id: Long, video: Boolean = id % 7 == 3L) = MediaItem(
    id = id,
    volume = "external_primary",
    uri = Uri.parse("content://media/external/images/media/$id"),
    displayName = "IMG_$id.jpg",
    mimeType = if (video) "video/mp4" else "image/jpeg",
    type = if (video) MediaType.VIDEO else MediaType.IMAGE,
    dateTaken = 1_764_000_000_000 - id * 86_400_000,
    localDay = 20251124,
    dateModified = 0,
    width = 4032,
    height = 3024,
    orientation = 0,
    durationMs = if (video) 14_000 else 0,
    sizeBytes = 1,
    bucketId = 1,
    bucketName = "Camera",
    relativePath = "DCIM/Camera/",
    isFavorite = id % 5 == 1L,
    isTrashed = false,
    isHidden = false,
    motionPhoto = null,
    livePhotoVideo = null,
)

private val Items = (1L..24L).map { item(it) }

private val Places = listOf(
    PlaceGroup("BR", "Rio de Janeiro", "Rio de Janeiro", 412, item(2)),
    PlaceGroup("BR", "São Paulo", "São Paulo", 230, item(5)),
    PlaceGroup("BR", "Santa Catarina", "Florianópolis", 96, item(9)),
    PlaceGroup("PT", "Lisboa", "Lisboa", 54, item(12)),
)

private val Suggestions = SearchUi(
    recent = listOf("Praia", "Natal 2024", "recibo"),
    places = Places,
    memories = listOf(
        SearchMemory(1, "Rio de Janeiro", "JULHO DE 2025", item(3)),
        SearchMemory(2, "Neste Dia", "9 DE DEZEMBRO", item(6)),
    ),
    types = listOf(
        TypeCount(SmartCollection.VIDEOS, 120),
        TypeCount(SmartCollection.SELFIES, 40),
        TypeCount(SmartCollection.LIVE_PHOTOS, 18),
        TypeCount(SmartCollection.SCREENSHOTS, 300),
        TypeCount(SmartCollection.PANORAMAS, 4),
        TypeCount(SmartCollection.FAVORITES, 52),
    ),
    progress = IndexProgress(done = 1200, total = 5815, running = true),
)

private val Results = SearchUi(
    text = "praia",
    results = SearchResults(
        query = SearchQuery.parse("praia"),
        photoCount = 86,
        textCount = 4,
        places = listOf(PlaceGroup("BR", "São Paulo", "Praia Grande", 31, item(8))),
        albums = listOf(
            AlbumHit("album:1", "Férias na Praia", 64, item(4)),
            AlbumHit("album:2", "Praia 2024", 22, item(10)),
            AlbumHit("album:3", "Praias do Nordeste", 140, item(11)),
            AlbumHit("album:4", "Praia com a família", 9, item(13)),
        ),
        types = emptyList(),
    ),
    memories = listOf(SearchMemory(5, "Dia de Praia", "12 DE JANEIRO DE 2025", item(7))),
    suggestions = listOf(
        SearchSuggestion(SearchSuggestion.Kind.PLACE, "Praia Grande ", 31, title = "Praia Grande"),
        SearchSuggestion(SearchSuggestion.Kind.LABEL, "praia ", 80, title = "praia"),
        SearchSuggestion(SearchSuggestion.Kind.ALBUM, "Férias na Praia ", 64, title = "Férias na Praia"),
        SearchSuggestion(SearchSuggestion.Kind.TEXT, "pra ", 92, title = "pra"),
    ),
)

private val Typing get() = CompletionPanelState(focused = true)
private val Submitted get() = CompletionPanelState(dismissed = true)
private val Refocused get() = CompletionPanelState(focused = true, dismissed = true)

private val November = SearchUi(
    text = "Novembro",
    results = SearchResults(
        query = SearchQuery.parse("novembro"),
        photoCount = 454,
        textCount = 41,
        places = listOf(PlaceGroup("BR", "Pernambuco", "Rua Trinta de Novembro", 56, item(8))),
        albums = emptyList(),
        types = emptyList(),
    ),
    suggestions = listOf(
        SearchSuggestion(SearchSuggestion.Kind.DATE, "novembro ", 439, title = "novembro"),
        SearchSuggestion(SearchSuggestion.Kind.PLACE, "Rua Trinta de Novembro ", 56, title = "Rua Trinta de Novembro"),
        SearchSuggestion(SearchSuggestion.Kind.TEXT, "novembro ", 41, title = "novembro"),
    ),
)

private val NoResults = SearchUi(
    text = "zzz",
    results = SearchResults(SearchQuery.parse("zzz"), 0, 0, emptyList(), emptyList(), listOf<TypeHit>().filter { it.type == SearchType.VIDEOS }),
)
