package com.fangjet.weather.util

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Locale

/**
 * A rain amount as the card writes it: the shared rules round it, and this writes it with exactly its
 * decimals in the [locale]'s digits and decimal separator ("2.5", "2,5", "12", "0.25").
 */
fun RainAmount.formatted(locale: Locale = Locale.getDefault()): String =
    (NumberFormat.getNumberInstance(locale) as DecimalFormat)
        .apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
            isGroupingUsed = false
        }.format(BigDecimal.valueOf(value))
