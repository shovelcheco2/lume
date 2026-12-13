package io.github.shovelcheco2.lume.feature.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GridLevelPersistTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun zoomLevelSurvivesLeavingTheScreen() {
        var shown by mutableStateOf(true)
        var screen: LibraryScreenState? = null
        compose.setContent {
            if (shown) screen = rememberLibraryScreenState(levelKey = CollectionLevelKey)
        }
        compose.runOnIdle { screen!!.columnsLevel = 2 }
        compose.runOnIdle { shown = false }
        compose.runOnIdle { screen = null; shown = true }
        compose.runOnIdle { assertEquals(2, screen!!.columnsLevel) }
    }

    @Test
    fun withoutKeyTheLevelStartsFresh() {
        var shown by mutableStateOf(true)
        var screen: LibraryScreenState? = null
        compose.setContent {
            if (shown) screen = rememberLibraryScreenState()
        }
        compose.runOnIdle { screen!!.columnsLevel = 3 }
        compose.runOnIdle { shown = false }
        compose.runOnIdle { screen = null; shown = true }
        compose.runOnIdle { assertEquals(0, screen!!.columnsLevel) }
    }
}
