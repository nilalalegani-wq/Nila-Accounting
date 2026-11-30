package com.example.core.common

import java.util.Calendar
import java.util.TimeZone

/**
 * Jalali (Solar Hijri) & Gregorian Calendar conversion engine per Section 10 of Accountix Spec v2.0.
 * Handles leap years, 29-31 day months (Esfand 29/30), ISO date_local (yyyy-MM-dd) <-> Jalali conversion.
 */
data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<JalaliDate> {

    init {
        require(month in 1..12) { "Invalid Jalali month: $month" }
        require(day in 1..monthLength(year, month)) { "Invalid Jalali day: $day for month $month in year $year" }
    }

    val monthNameFa: String
        get() = MONTH_NAMES_FA[month - 1]

    fun formatSlash(usePersianDigits: Boolean = true): String {
        val raw = "%04d/%02d/%02d".format(year, month, day)
        return if (usePersianDigits) PersianDigits.toPersian(raw) else raw
    }

    fun formatReadable(usePersianDigits: Boolean = true): String {
        val dStr = if (usePersianDigits) PersianDigits.toPersian(day.toString()) else day.toString()
        val yStr = if (usePersianDigits) PersianDigits.toPersian(year.toString()) else year.toString()
        return "$dStr $monthNameFa $yStr"
    }

    fun formatMonthYear(usePersianDigits: Boolean = true): String {
        val yStr = if (usePersianDigits) PersianDigits.toPersian(year.toString()) else year.toString()
        return "$monthNameFa $yStr"
    }

    fun toIsoLocalString(): String {
        val (gy, gm, gd) = jalaliToGregorian(year, month, day)
        return "%04d-%02d-%02d".format(gy, gm, gd)
    }

    fun plusMonths(monthsToAdd: Int): JalaliDate {
        val totalMonths = (year * 12 + (month - 1)) + monthsToAdd
        val targetYear = totalMonths / 12
        val targetMonth = (totalMonths % 12) + 1
        val maxDay = monthLength(targetYear, targetMonth)
        return JalaliDate(targetYear, targetMonth, minOf(day, maxDay))
    }

    fun plusDays(daysToAdd: Int): JalaliDate {
        val (gy, gm, gd) = jalaliToGregorian(year, month, day)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(gy, gm - 1, gd, 12, 0, 0)
            add(Calendar.DAY_OF_MONTH, daysToAdd)
        }
        return fromGregorian(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    companion object {
        val MONTH_NAMES_FA = listOf(
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
        )

        fun isLeapYear(jalaliYear: Int): Boolean {
            val jy1 = jalaliYear + 1595
            return (((jy1 % 33) + 3) % 4) == 3
        }

        fun monthLength(jalaliYear: Int, jalaliMonth: Int): Int {
            return when {
                jalaliMonth in 1..6 -> 31
                jalaliMonth in 7..11 -> 30
                jalaliMonth == 12 -> if (isLeapYear(jalaliYear)) 30 else 29
                else -> 30
            }
        }

        fun today(): JalaliDate {
            val cal = Calendar.getInstance()
            return fromGregorian(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromIsoLocalString(iso: String): JalaliDate {
            val parts = iso.trim().split("-")
            if (parts.size != 3) return today()
            val gy = parts[0].toIntOrNull() ?: return today()
            val gm = parts[1].toIntOrNull() ?: return today()
            val gd = parts[2].toIntOrNull() ?: return today()
            return fromGregorian(gy, gm, gd)
        }

        fun fromEpochMillis(epochMillis: Long): JalaliDate {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
            return fromGregorian(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun fromGregorian(gy: Int, gm: Int, gd: Int): JalaliDate {
            val g_d_m = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
            val gy2 = if (gm > 2) (gy + 1) else gy
            var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + g_d_m[gm - 1]
            var jy = -1595 + (33 * (days / 12053))
            days %= 12053
            jy += 4 * (days / 1461)
            days %= 1461
            if (days > 365) {
                jy += (days - 1) / 365
                days = (days - 1) % 365
            }
            val jm: Int
            val jd: Int
            if (days < 186) {
                jm = 1 + (days / 31)
                jd = 1 + (days % 31)
            } else {
                val remDays = days - 186
                jm = (7 + (remDays / 30)).coerceAtMost(12)
                jd = if (jm == 12 && remDays >= 150) {
                    1 + (remDays - 150)
                } else {
                    1 + (remDays % 30)
                }
            }
            val safeDay = jd.coerceIn(1, monthLength(jy, jm))
            return JalaliDate(jy, jm, safeDay)
        }

        fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
            val jy1 = jy + 1595
            var days = -355668 + (365 * jy1) + ((jy1 / 33) * 8) + (((jy1 % 33) + 3) / 4) + jd + (if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186)
            var gy = 400 * (days / 146097)
            days %= 146097
            if (days > 36524) {
                gy += 100 * (--days / 36524)
                days %= 36524
                if (days >= 365) days++
            }
            gy += 4 * (days / 1461)
            days %= 1461
            if (days > 365) {
                gy += (days - 1) / 365
                days = (days - 1) % 365
            }
            var gd = days + 1
            val sal_a = intArrayOf(0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
            var gm = 1
            while (gm <= 12 && gd > sal_a[gm]) {
                gd -= sal_a[gm]
                gm++
            }
            return Triple(gy, gm, gd)
        }
    }
}
