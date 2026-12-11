package io.github.shovelcheco2.lume.core.media.edit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkupCodecTest {
    private val stroke = MarkupStroke(
        MarkupTool.HIGHLIGHTER,
        0xCCFFD60A.toInt(),
        0.026f,
        MarkupPath.simplify(floatArrayOf(0.1f, 0.2f, 0.35f, 0.21f, 0.5f, 0.6f, 0.9999f, 0f), 0f),
    )
    private val markup = Markup(
        listOf(
            stroke,
            MarkupShape(ShapeKind.ARROW, 0xFF0A84FF.toInt(), 0.0055f, 0.2f, 0.8f, 0.7f, 0.25f),
            MarkupShape(ShapeKind.ELLIPSE, 0xFF000000.toInt(), 0.004f, -0.1f, 0.3f, 0.4f, 1.2f),
            MarkupText("Olá; a|b, c=d 100%", 0x80FF3B30.toInt(), 0.5f, 0.45f, 0.045f),
        ),
    )

    @Test
    fun markupRoundTrips() {
        assertEquals(markup, MarkupCodec.decode(MarkupCodec.encode(markup)))
    }

    @Test
    fun recipeWithMarkupRoundTripsAndIsNotIdentity() {
        val recipe = EditRecipe.of(crop = CropState(left = 0.1f), markup = markup)
        val text = EditRecipeCodec.encode(recipe)
        assertEquals(recipe, EditRecipeCodec.decode(text))
        assertFalse(recipe.isIdentity)
        assertTrue(recipe.hasMarkup)
    }

    @Test
    fun strokePointsAreStoredAsSteps() {
        val encoded = MarkupCodec.encode(Markup(listOf(stroke)))
        assertEquals("1:s,h,ccffd60a,0.026,1000,2000,2500,100,1500,3900,4999,-6000", encoded)
    }

    @Test
    fun unknownFormatOrGarbageDecodesToNothingWrong() {
        assertEquals(Markup.Empty, MarkupCodec.decode("9:s,p,ff000000,0.01,1,2"))
        assertEquals(Markup.Empty, MarkupCodec.decode("garbage"))
        val partial = MarkupCodec.decode("1:s,p,ff000000,0.01,1,2|x,1|g,r,ff000000,0.01,0,0")
        assertEquals(1, partial.items.size)
    }

    @Test
    fun recipeWithoutMarkupKeepsOldEncoding() {
        assertEquals("v=1", EditRecipeCodec.encode(EditRecipe.Empty))
        assertEquals(Markup.Empty, EditRecipeCodec.decode("v=1;mu=").markup)
    }

    @Test
    fun escapingRoundTrips() {
        val s = "a;b|c,d=e%f\ng"
        assertFalse(MarkupCodec.escape(s).any { it in ";|,=\n" })
        assertEquals(s, MarkupCodec.unescape(MarkupCodec.escape(s)))
    }

    @Test
    fun simplifyDropsCollinearPointsAndKeepsCorners() {
        val line = FloatArray(200) { i -> if (i % 2 == 0) i / 200f else 0.5f }
        assertArrayEquals(floatArrayOf(0f, 0.5f, 0.99f, 0.5f), MarkupPath.simplify(line, 0.0004f), 0f)
        val corner = floatArrayOf(0f, 0f, 0.25f, 0f, 0.5f, 0f, 0.5f, 0.25f, 0.5f, 0.5f)
        assertArrayEquals(floatArrayOf(0f, 0f, 0.5f, 0f, 0.5f, 0.5f), MarkupPath.simplify(corner, 0.0004f), 0f)
    }

    @Test
    fun simplifiedPointsSitOnTheGrid() {
        val out = MarkupPath.simplify(floatArrayOf(0.123456f, 0.654321f, 0.9f, 0.1f), 0f)
        assertArrayEquals(floatArrayOf(0.1235f, 0.6543f, 0.9f, 0.1f), out, 0f)
    }

    @Test
    fun eraserTouchesOnlyNearTheLine() {
        val s = MarkupStroke(MarkupTool.PEN, 0, 0.01f, floatArrayOf(0.1f, 0.5f, 0.9f, 0.5f))
        // 1000×500 frame: line at y=250, half width 5 px.
        assertTrue(MarkupPath.touches(s, 500f, 258f, 4f, 1000f, 500f))
        assertFalse(MarkupPath.touches(s, 500f, 262f, 4f, 1000f, 500f))
        assertFalse(MarkupPath.touches(s, 950f, 250f, 4f, 1000f, 500f))
    }
}
