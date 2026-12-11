package io.github.shovelcheco2.lume.feature.library

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class DragSelectTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun holdingACellDoesNotToggleIt() {
        val toggled = mutableListOf<Long>()
        val callbacks = object : LibraryCallbacks {
            override fun toggle(id: Long) {
                toggled += id
            }
        }
        compose.setContent {
            LumeTheme { FakeLibraryScreen(selection = SelectionState(active = true), callbacks = callbacks) }
        }
        compose.waitForIdle()
        val grid = compose.onNodeWithTag("library_grid")
        grid.performTouchInput { longClick(Offset(width * 0.5f, height * 0.55f), durationMillis = 1_500) }
        compose.waitForIdle()
        assertTrue("a hold toggled $toggled", toggled.isEmpty())

        grid.performTouchInput { click(Offset(width * 0.5f, height * 0.55f)) }
        compose.waitForIdle()
        assertEquals("a tap should still toggle", 1, toggled.size)
    }

    @Test
    fun sidewaysDragSelectsARange() {
        val ranges = mutableListOf<Pair<Int, Int>>()
        val callbacks = object : LibraryCallbacks {
            override fun selectRange(base: Set<Long>, from: Int, to: Int, select: Boolean) {
                ranges += from to to
            }
        }
        compose.setContent {
            LumeTheme { FakeLibraryScreen(selection = SelectionState(active = true), callbacks = callbacks) }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("library_grid").performTouchInput {
            val y = height * 0.55f
            down(Offset(width * 0.1f, y))
            repeat(20) { i -> moveTo(Offset(width * (0.1f + 0.04f * (i + 1)), y)) }
            up()
        }
        compose.waitForIdle()
        assertTrue("no range selected", ranges.isNotEmpty())
        val (from, to) = ranges.last()
        assertTrue("range $from..$to should span a row", to - from >= 2)
    }
}
