package io.github.shovelcheco2.lume.feature.collections

import io.github.shovelcheco2.lume.core.media.memories.SummaryTile
import io.github.shovelcheco2.lume.core.media.memories.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SummaryBlocksTest {
    private fun tiles(pattern: String) = pattern.mapIndexed { i, c ->
        SummaryTile(FakeItems[i], if (c == 'L') TileSize.Large else TileSize.Small)
    }

    @Test fun everyTileIsDrawnOnce() {
        val t = tiles("LSSSSSSLSSSSLSSSSSSSLSS")
        val blocks = summaryBlocks(t)
        assertEquals(t.map { it.item.id }.sorted(), blocks.orderedItems().map { it.id }.sorted())
    }

    @Test fun largeTilesAlternateSides() {
        val blocks = summaryBlocks(tiles("LSSSSSLSS")).filterIsInstance<SummaryBlock.Feature>()
        assertEquals(listOf(false, true), blocks.map { it.largeOnLeft })
    }

    @Test fun aLargeTileInTheMiddleOfARowMovesAhead() {
        val t = tiles("SLSSSS")
        val first = summaryBlocks(t).first()
        assertTrue(first is SummaryBlock.Feature)
        assertEquals(t[1].item, (first as SummaryBlock.Feature).large)
        assertEquals(listOf(t[0].item, t[2].item), first.small)
    }

    @Test fun aLargeTileWithoutTwoSmallOnesAfterItIsDrawnSmall() {
        val blocks = summaryBlocks(tiles("SSSSL"))
        assertTrue(blocks.all { it is SummaryBlock.Row })
        assertEquals(listOf(3, 2), blocks.map { (it as SummaryBlock.Row).items.size })
    }

    @Test fun onlyTheLastRowMayBeShort() {
        val blocks = summaryBlocks(tiles("SSSSSSSL" + "SSSSSSS"))
        blocks.dropLast(1).filterIsInstance<SummaryBlock.Row>().forEach { assertEquals(3, it.items.size) }
    }
}
