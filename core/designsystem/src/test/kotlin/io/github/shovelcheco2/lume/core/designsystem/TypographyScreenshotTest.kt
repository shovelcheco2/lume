package io.github.shovelcheco2.lume.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test

class TypographyScreenshotTest : ScreenshotTest() {
    @Test fun light() = snap("typography") { Scale() }

    @Test fun dark() = snap("typography", dark = true) { Scale() }

    @Composable
    private fun Scale() {
        val t = LumeTheme.typography
        val c = LumeTheme.colors.label
        Column(Modifier.padding(16.dp)) {
            listOf(
                "Large Title" to t.largeTitle, "Title 1" to t.title1, "Title 2" to t.title2,
                "Title 3" to t.title3, "Headline" to t.headline, "Body" to t.body,
                "Callout" to t.callout, "Subheadline" to t.subheadline, "Footnote" to t.footnote,
                "Caption 1" to t.caption1, "Caption 2" to t.caption2,
            ).forEach { (n, s) -> BasicText(n, style = s.copy(color = c)) }
        }
    }
}
