package io.github.shovelcheco2.lume.core.designsystem.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.performSemanticsAction
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabs
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassViewerToolbar
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSlider
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggle
import io.github.shovelcheco2.lume.core.designsystem.components.MediaCell
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-w402dp-h874dp-xxhdpi")
class SemanticsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun hasRole(role: Role) = SemanticsMatcher("role = $role") {
        it.config.getOrNull(SemanticsProperties.Role) == role
    }

    @Test
    fun viewerToolbarButtonsHaveDescriptionsAndRole() {
        val labels = listOf("Share", "Favorite", "Info", "Edit", "Delete")
        compose.setContent {
            LumeTheme {
                GlassViewerToolbar(
                    leading = GlassAction(LumeIcons.Share, "Share", {}),
                    actions = listOf(
                        GlassAction(LumeIcons.Heart, "Favorite", {}),
                        GlassAction(LumeIcons.Info, "Info", {}),
                        GlassAction(LumeIcons.Adjust, "Edit", {}),
                    ),
                    trailing = GlassAction(LumeIcons.Trash, "Delete", {}),
                )
            }
        }
        labels.forEach { label ->
            compose.onNodeWithContentDescription(label).assert(hasClickAction()).assert(hasRole(Role.Button))
        }
    }

    @Test
    fun circleButtonExposesDescription() {
        compose.setContent {
            LumeTheme { GlassCircleButton(LumeIcons.ChevronLeft, "Back", onClick = {}) }
        }
        compose.onNodeWithContentDescription("Back").assert(hasClickAction()).assert(hasRole(Role.Button))
    }

    @Test
    fun capsuleButtonIsReadFromItsText() {
        compose.setContent { LumeTheme { GlassCapsuleButton("Select", onClick = {}) } }
        compose.onNodeWithText("Select").assert(hasClickAction())
    }

    @Test
    fun tabsExposeSelectedState() {
        compose.setContent {
            LumeTheme {
                GlassTabs(
                    items = listOf(
                        GlassTabItem("Library", LumeIcons.LibraryFill),
                        GlassTabItem("Collections", LumeIcons.Heart),
                    ),
                    selectedIndex = 1,
                    onSelect = {},
                )
            }
        }
        compose.onNode(hasRole(Role.Tab) and androidx.compose.ui.test.hasText("Library", substring = true)).assertIsNotSelected()
        compose.onNode(hasRole(Role.Tab) and androidx.compose.ui.test.hasText("Collections", substring = true)).assertIsSelected()
    }

    @Test
    fun gridCellReadsDateKindDurationAndFavorite() {
        compose.setContent {
            LumeTheme {
                MediaCell(
                    contentDescription = "Video, 10 Dec 2026",
                    duration = "0:32",
                    isFavorite = true,
                    onClick = {},
                    image = { Box(Modifier.fillMaxSize()) },
                )
            }
        }
        compose.onNodeWithContentDescription("Video, 10 Dec 2026, 0:32, Favorite")
            .assert(hasClickAction())
            .assert(hasRole(Role.Image))
    }

    @Test
    fun gridCellExposesSelectionInSelectionMode() {
        compose.setContent {
            LumeTheme {
                MediaCell(
                    contentDescription = "Photo, 10 Dec 2026",
                    selectionMode = true,
                    selected = true,
                    onClick = {},
                    image = { Box(Modifier.fillMaxSize()) },
                )
            }
        }
        val cell = compose.onNodeWithContentDescription("Photo, 10 Dec 2026")
        cell.assertIsSelected()
        cell.assert(hasRole(Role.Checkbox))
        cell.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
    }

    @Test
    fun sliderExposesRangeAndSetProgress() {
        var value = 0.25f
        compose.setContent {
            LumeTheme { LumeSlider(value, onValueChange = { value = it }, stateDescription = "25%") }
        }
        val node = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        node.assert(SemanticsMatcher("range current = 0.25") {
            it.config[SemanticsProperties.ProgressBarRangeInfo].current == 0.25f
        })
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(0.75f) }
        assertEquals(0.75f, value, 0.001f)
    }

    @Test
    fun toggleExposesSwitchState() {
        var checked = false
        compose.setContent { LumeTheme { LumeToggle(checked, onCheckedChange = { checked = it }) } }
        val node = compose.onNode(hasRole(Role.Switch))
        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off"))
        node.performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(checked)
    }
}
