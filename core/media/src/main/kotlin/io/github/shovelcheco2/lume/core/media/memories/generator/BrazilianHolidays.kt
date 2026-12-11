package io.github.shovelcheco2.lume.core.media.memories.generator

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

enum class Holiday {
    NewYear,
    Carnival,
    GoodFriday,
    Easter,
    Tiradentes,
    LabourDay,
    CorpusChristi,
    Independence,
    Aparecida,
    AllSouls,
    Republic,
    BlackConsciousness,
    Christmas,
}

data class HolidayWindow(val holiday: Holiday, val year: Int, val date: LocalDate, val from: LocalDate, val to: LocalDate)

object BrazilianHolidays {

    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    fun carnival(year: Int): LocalDate = easter(year).minusDays(47)

    fun goodFriday(year: Int): LocalDate = easter(year).minusDays(2)

    fun corpusChristi(year: Int): LocalDate = easter(year).plusDays(60)

    fun date(holiday: Holiday, year: Int): LocalDate = when (holiday) {
        Holiday.NewYear -> LocalDate.of(year, Month.JANUARY, 1)
        Holiday.Carnival -> carnival(year)
        Holiday.GoodFriday -> goodFriday(year)
        Holiday.Easter -> easter(year)
        Holiday.Tiradentes -> LocalDate.of(year, Month.APRIL, 21)
        Holiday.LabourDay -> LocalDate.of(year, Month.MAY, 1)
        Holiday.CorpusChristi -> corpusChristi(year)
        Holiday.Independence -> LocalDate.of(year, Month.SEPTEMBER, 7)
        Holiday.Aparecida -> LocalDate.of(year, Month.OCTOBER, 12)
        Holiday.AllSouls -> LocalDate.of(year, Month.NOVEMBER, 2)
        Holiday.Republic -> LocalDate.of(year, Month.NOVEMBER, 15)
        Holiday.BlackConsciousness -> LocalDate.of(year, Month.NOVEMBER, 20)
        Holiday.Christmas -> LocalDate.of(year, Month.DECEMBER, 25)
    }

    fun of(year: Int): List<Pair<Holiday, LocalDate>> = Holiday.entries
        .filter { it != Holiday.BlackConsciousness || year >= 2024 }
        .map { it to date(it, year) }
        .sortedBy { it.second }

    /**
     * Windows memories are made from. Good Friday and Easter make one Easter window; Carnival runs Saturday to Ash
     * Wednesday; New Year starts on the 31st; Christmas includes the eve; a holiday on a Friday, Monday or Thursday
     * (Corpus Christi) takes the weekend with it.
     */
    fun windows(year: Int): List<HolidayWindow> = of(year).mapNotNull { (holiday, date) ->
        when (holiday) {
            Holiday.GoodFriday -> null
            Holiday.Easter -> HolidayWindow(holiday, year, date, date.minusDays(2), date)
            Holiday.Carnival -> HolidayWindow(holiday, year, date, date.minusDays(3), date.plusDays(1))
            Holiday.NewYear -> HolidayWindow(holiday, year, date, date.minusDays(1), date)
            Holiday.Christmas -> HolidayWindow(holiday, year, date, date.minusDays(1), date)
            else -> when (date.dayOfWeek) {
                DayOfWeek.FRIDAY -> HolidayWindow(holiday, year, date, date, date.plusDays(2))
                DayOfWeek.THURSDAY -> HolidayWindow(holiday, year, date, date, date.plusDays(3))
                DayOfWeek.MONDAY -> HolidayWindow(holiday, year, date, date.minusDays(2), date)
                DayOfWeek.TUESDAY -> HolidayWindow(holiday, year, date, date.minusDays(3), date)
                else -> HolidayWindow(holiday, year, date, date, date)
            }
        }
    }
}
