package io.github.shovelcheco2.lume.core.media.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SearchQueryTest {
    private val today = LocalDate.of(2026, 12, 9)

    private fun parse(text: String) = SearchQuery.parse(text, today)

    @Test
    fun foldsCaseAndAccents() {
        assertEquals("sao paulo cafe", SearchText.fold("  São PAULO — Café! "))
        assertEquals(listOf("ferias", "2024"), SearchText.tokens("Férias_2024"))
        assertEquals("", SearchText.fold(null))
    }

    @Test
    fun fileNamesSplitBetweenLettersAndDigits() {
        val name = SearchText.fileName("IMG_3533.HEIC")
        assertTrue(name.split(' ').containsAll(listOf("img", "3533", "img3533")))
        assertTrue(SearchText.fileName("PXL20240101_1230.jpg").split(' ').containsAll(listOf("pxl", "20240101", "1230")))
        assertTrue(SearchText.fileName("WhatsAppImage.jpeg").split(' ').containsAll(listOf("whats", "app", "image")))
    }

    @Test
    fun prefixMatchingNeedsEveryToken() {
        assertTrue(SearchText.matchesAll("rio de janeiro brasil", listOf("jan", "bra")))
        assertFalse(SearchText.matchesAll("rio de janeiro brasil", listOf("jan", "sp")))
        assertFalse(SearchText.matchesAll("rio", emptyList()))
    }

    @Test
    fun plainWordsBecomeStemmedTerms() {
        val q = parse("Praias com cachorros")
        assertEquals(listOf("praia", "cachorro"), q.terms)
        assertEquals(listOf("flor"), parse("flores").terms)
        assertEquals(listOf("img", "3533"), parse("IMG_3533").terms)
        assertTrue(parse("de da do").isEmpty)
    }

    @Test
    fun wordsForTheUserSurviveParsing() {
        val me = SearchQueryParser.ME_TERM
        assertEquals(listOf(me), parse("eu mesmo").terms)
        assertEquals(listOf(me), parse("mim").terms)
        assertEquals(listOf(me), parse("Me").terms)
        assertEquals(listOf(me, "praia"), parse("myself praia").terms)
        assertEquals("only the whole word", listOf("europa"), parse("Europa").terms)
        assertEquals(listOf("mesa"), parse("mesa").terms)
        assertEquals(listOf("ana", "praia"), parse("Ana na praia").terms)
    }

    @Test
    fun relativeDays() {
        assertEquals(listOf(DateSpec(fromDay = 20261208, toDay = 20261208)), parse("ontem").dates)
        assertEquals(listOf(DateSpec(fromDay = 20261209, toDay = 20261209)), parse("Hoje").dates)
        assertEquals(listOf(DateSpec(fromDay = 20261207, toDay = 20261207)), parse("anteontem").dates)
        assertEquals("Monday to Sunday of the week before", listOf(DateSpec(fromDay = 20261130, toDay = 20261206)), parse("semana passada").dates)
        assertEquals(listOf(DateSpec(fromDay = 20261101, toDay = 20261130)), parse("mês passado").dates)
        assertEquals(listOf(DateSpec(year = 2025)), parse("ano passado").dates)
        assertEquals(listOf(DateSpec(fromDay = 20261208, toDay = 20261208)), parse("yesterday").dates)
    }

    @Test
    fun monthsYearsAndDays() {
        assertEquals(listOf(DateSpec(month = 12, year = 2024)), parse("dezembro de 2024").dates)
        assertEquals(listOf(DateSpec(month = 3)), parse("Março").dates)
        assertEquals(listOf(DateSpec(month = 12, dayOfMonth = 25)), parse("25 de dezembro").dates)
        assertEquals(listOf(DateSpec(month = 12, dayOfMonth = 25)), parse("natal").dates)
        assertEquals(listOf(DateSpec(year = 2019)), parse("2019").dates)
        val q = parse("praia julho 2023")
        assertEquals(listOf("praia"), q.terms)
        assertEquals(listOf(DateSpec(month = 7, year = 2023)), q.dates)
        assertEquals("a lone small number is a term", listOf("25"), parse("25").terms)
    }

    @Test
    fun weekdaysUseSqliteNumbering() {
        assertEquals(listOf(DateSpec(weekday = 6)), parse("sábado").dates)
        assertEquals(listOf(DateSpec(weekday = 0)), parse("domingo").dates)
        assertEquals("feira is ignored", listOf(DateSpec(weekday = 1)), parse("segunda-feira").dates)
    }

    @Test
    fun mediaTypesIncludingPhrases() {
        assertEquals(setOf(SearchType.SCREENSHOTS), parse("capturas de tela").types)
        assertTrue(parse("capturas de tela").terms.isEmpty())
        assertEquals(setOf(SearchType.VIDEOS), parse("Vídeos").types)
        val q = parse("selfies favoritas na praia")
        assertEquals(setOf(SearchType.SELFIES, SearchType.FAVORITES), q.types)
        assertEquals(listOf("praia"), q.terms)
        assertEquals(setOf(SearchType.LIVE), parse("live photos").types)
        assertEquals(setOf(SearchType.PORTRAITS), parse("retratos").types)
        assertEquals(setOf(SearchType.SCREEN_RECORDINGS), parse("Gravações de tela").types)
    }

    @Test
    fun ftsExpression() {
        assertEquals("praia* sol*", SearchSql.match(parse("praia sol")))
        assertEquals("ocr:recibo*", SearchSql.match(parse("recibo").copy(ocrOnly = true)))
        assertEquals("labels:retrato", SearchSql.match(parse("retratos")))
        assertEquals(null, SearchSql.match(parse("ontem")))
        assertEquals("0", SearchSql.where(parse(""), { "1" to emptyArray() }).first)
    }

    @Test
    fun labelsGetPortugueseTerms() {
        assertEquals("praia beach cachorro cao dog", LabelVocabulary.terms(listOf("Beach", "Dog")))
        assertEquals("unknown labels stay in English", "pinata", LabelVocabulary.terms(listOf("Piñata")))
    }

    @Test
    fun portraitMarkers() {
        val head = "....urn:com:apple:photo:2018:aux:portraiteffectsmatte....".toByteArray()
        assertTrue(io.github.shovelcheco2.lume.core.media.search.ml.PortraitSniffer.isPortrait(head))
        assertFalse(io.github.shovelcheco2.lume.core.media.search.ml.PortraitSniffer.isPortrait("plain jpeg".toByteArray()))
        assertFalse("only the read part counts", io.github.shovelcheco2.lume.core.media.search.ml.PortraitSniffer.isPortrait(head, 10))
    }
}
