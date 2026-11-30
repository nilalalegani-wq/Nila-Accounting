package com.example.core.common

/**
 * Money representation in minor units (Long) per Section 5.1 of Accountix Spec v2.0.
 * Never uses Float or Double for financial amounts.
 * Canonical storage in minor units (Rials for IRR).
 * Display supports both Toman (IRR / 10) and Rial (IRR) with Persian digit formatting.
 */
enum class CurrencyUnit(val code: String, val labelFa: String, val rialFactor: Long) {
    TOMAN("TOMAN", "تومان", 10L),
    RIAL("IRR", "ریال", 1L);

    companion object {
        fun fromCode(code: String): CurrencyUnit =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: TOMAN
    }
}

data class Money(
    val amountRial: Long,
    val currencyCode: String = "IRR"
) {
    init {
        require(amountRial >= 0L || amountRial > -10_000_000_000_000L) {
            "Invalid financial amount"
        }
    }

    operator fun plus(other: Money): Money = copy(amountRial = this.amountRial + other.amountRial)
    operator fun minus(other: Money): Money = copy(amountRial = this.amountRial - other.amountRial)

    fun toDisplayValue(unit: CurrencyUnit): Long {
        return amountRial / unit.rialFactor
    }

    fun format(
        unit: CurrencyUnit = CurrencyUnit.TOMAN,
        usePersianDigits: Boolean = true,
        includeUnit: Boolean = true,
        showSign: Boolean = false
    ): String {
        val displayVal = toDisplayValue(unit)
        val absVal = kotlin.math.abs(displayVal)
        val grouped = formatThreeDigits(absVal, if (usePersianDigits) '٬' else ',')
        val localized = if (usePersianDigits) PersianDigits.toPersian(grouped) else grouped
        val signPrefix = when {
            displayVal < 0 -> "− "
            showSign && displayVal > 0 -> "+ "
            else -> ""
        }
        return if (includeUnit) "$signPrefix$localized ${unit.labelFa}" else "$signPrefix$localized"
    }

    companion object {
        val ZERO = Money(0L)

        fun fromDisplayUnit(value: Long, unit: CurrencyUnit): Money {
            return Money(value * unit.rialFactor)
        }

        fun formatThreeDigits(number: Long, separator: Char = '٬'): String {
            val s = kotlin.math.abs(number).toString()
            if (s.length <= 3) return s
            val sb = StringBuilder()
            var count = 0
            for (i in s.length - 1 downTo 0) {
                sb.append(s[i])
                count++
                if (count % 3 == 0 && i != 0) {
                    sb.append(separator)
                }
            }
            return sb.reverse().toString()
        }
    }
}

object PersianDigits {
    private val persianChars = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicChars = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun toPersian(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '0'..'9' -> sb.append(persianChars[ch - '0'])
                in '٠'..'٩' -> sb.append(persianChars[ch - '٠'])
                ',' -> sb.append('٬')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglish(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val pIdx = persianChars.indexOf(ch)
            val aIdx = arabicChars.indexOf(ch)
            when {
                pIdx >= 0 -> sb.append(('0'.code + pIdx).toChar())
                aIdx >= 0 -> sb.append(('0'.code + aIdx).toChar())
                ch == '٬' || ch == '،' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseCleanLong(input: String): Long? {
        val eng = toEnglish(input).replace(",", "").replace(".", "").replace(" ", "").trim()
        return eng.toLongOrNull()
    }
}
