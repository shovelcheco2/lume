package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** An album grid under a hero image: the top padding is half the screen, the bar left on screen is much shorter. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class HeroGridSelectTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var screen: LibraryScreenState

    private fun setGrid(callbacks: LibraryCallbacks) {
        compose.setContent {
            LumeTheme {
                CompositionLocalProvider(LocalMediaImage provides FakeImage) {
                    val items = remember { flowOf(PagingData.from(fakeItems(300))) }.collectAsLazyPagingItems()
                    screen = rememberLibraryScreenState(LibraryView.ALL, 0)
                    MediaGrid(
                        items = items,
                        positionKey = "hero",
                        selection = SelectionState(active = true),
                        screen = screen,
                        callbacks = callbacks,
                        contentPadding = PaddingValues(top = 480.dp, bottom = 120.dp),
                        onOpen = {},
                        openAtTop = true,
                        chromeTop = 100.dp,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.runOnIdle { screen.gridState.requestScrollToItem(120) }
        compose.waitForIdle()
    }

    @Test
    fun dragInTheUpperHalfDoesNotScrollUp() {
        setGrid(object : LibraryCallbacks {})
        val before = screen.gridState.firstVisibleItemIndex
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("library_grid").performTouchInput {
            val y = height * 0.35f
            down(Offset(width * 0.1f, y))
            repeat(10) { i -> moveTo(Offset(width * (0.1f + 0.05f * (i + 1)), y)) }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("library_grid").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(100)
        assertEquals(before, screen.gridState.firstVisibleItemIndex)
    }
}
