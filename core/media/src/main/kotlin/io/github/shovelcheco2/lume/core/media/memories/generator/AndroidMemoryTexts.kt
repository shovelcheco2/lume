package io.github.shovelcheco2.lume.core.media.memories.generator

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import io.github.shovelcheco2.lume.core.media.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class AndroidMemoryTexts(private val context: Context) : MemoryTexts {
    private val locale: Locale get() = context.resources.configuration.locales[0] ?: Locale.getDefault()

    override fun onThisDayTitle(): String = context.getString(R.string.memory_on_this_day)

    override fun dayOfMonth(date: LocalDate): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(date)

    override fun dateRange(from: LocalDate, to: LocalDate): String {
        val start = from.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        // formatDateRange treats the end as exclusive at midnight; noon keeps the last day in.
        val end = to.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH or
            DateUtils.FORMAT_UTC
        return DateUtils.formatDateRange(context, start, end, flags)
    }

    override fun tripTitleFallback(): String = context.getString(R.string.memory_trip)

    override fun tripSubtitle(year: Int): String = context.getString(R.string.memory_trip_subtitle, year)

    override fun weekendTitle(city: String?): String =
        if (city == null) context.getString(R.string.memory_weekend) else context.getString(R.string.memory_weekend_in, city)

    override fun monthTitle(month: YearMonth): String {
        val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            .replaceFirstChar { it.titlecase(locale) }
        return context.getString(R.string.memory_month, name, month.year)
    }

    override fun yearTitle(year: Int): String = context.getString(R.string.memory_year, year)

    override fun yearSpan(from: Int, to: Int): String = if (from == to) "$from" else "$from–$to"

    override fun holidayTitle(holiday: Holiday, year: Int): String =
        context.getString(R.string.memory_holiday, context.getString(holiday.nameRes), year)

    override fun countryName(code: String): String? =
        Locale.of("", code).getDisplayCountry(locale).takeIf { it.isNotEmpty() && it != code }

    private val Holiday.nameRes: Int
        get() = when (this) {
            Holiday.NewYear -> R.string.memory_holiday_new_year
            Holiday.Carnival -> R.string.memory_holiday_carnival
            Holiday.GoodFriday -> R.string.memory_holiday_good_friday
            Holiday.Easter -> R.string.memory_holiday_easter
            Holiday.Tiradentes -> R.string.memory_holiday_tiradentes
            Holiday.LabourDay -> R.string.memory_holiday_labour
            Holiday.CorpusChristi -> R.string.memory_holiday_corpus_christi
            Holiday.Independence -> R.string.memory_holiday_independence
            Holiday.Aparecida -> R.string.memory_holiday_aparecida
            Holiday.AllSouls -> R.string.memory_holiday_all_souls
            Holiday.Republic -> R.string.memory_holiday_republic
            Holiday.BlackConsciousness -> R.string.memory_holiday_black_consciousness
            Holiday.Christmas -> R.string.memory_holiday_christmas
        }
}
