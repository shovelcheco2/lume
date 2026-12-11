package io.github.shovelcheco2.lume.core.designsystem.icons

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.ScreenshotTest
import io.github.shovelcheco2.lume.core.designsystem.catalog.IconGrid
import org.junit.Test

class IconsScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("icons") { IconGrid(Modifier.padding(vertical = 16.dp)) }

    @Test fun dark() = snap("icons", dark = true) { IconGrid(Modifier.padding(vertical = 16.dp)) }
}
