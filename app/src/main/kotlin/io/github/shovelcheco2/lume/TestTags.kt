package io.github.shovelcheco2.lume

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

object LumeTestTags {
    const val LIBRARY_GRID = "library_grid"
    const val TAB_LIBRARY = "tab_library"
    const val TAB_COLLECTIONS = "tab_collections"
    const val SEGMENT_YEARS = "segment_years"
    const val SEGMENT_MONTHS = "segment_months"
    const val SEGMENT_ALL = "segment_all"
}

/**
 * Apply once on the root composable of the activity: UiAutomator only sees `Modifier.testTag`
 * values as resource ids when an ancestor sets this flag.
 */
fun Modifier.testTagsAsResourceIds(): Modifier = semantics { testTagsAsResourceId = true }
