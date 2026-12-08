package com.example.data

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

data class PageRangeResult(
    val valid: Boolean,
    val pageCount: Int,
    val normalizedSpec: String,
    val errorMessage: String? = null
)

data class PriceBreakdown(
    val effectivePagesPerCopy: Int,
    val sheetsPerCopy: Int,
    val ratePerPagePaise: Long,
    val printCostPaise: Long,
    val bindingCostPaise: Long,
    val laminationCostPaise: Long,
    val finishingCostPaise: Long,
    val deliveryCostPaise: Long,
    val freeDeliveryUnlocked: Boolean,
    val totalAmountPaise: Long
)

object PrintPriceCalculator {

    private val TN_PIN_REGEX = Regex("^6[0-4][0-9]{4}$")
    private val MOBILE_REGEX = Regex("^[6-9][0-9]{9}$")

    fun isValidTamilNaduPin(pin: String): Boolean = TN_PIN_REGEX.matches(pin.trim())

    fun isValidIndianMobile(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        return MOBILE_REGEX.matches(digits)
    }

    /**
     * Parses expressions such as "ALL", "1-5", "1-5, 8, 10-12" against [totalPages].
     */
    fun parsePageRange(rawInput: String, totalPages: Int): PageRangeResult {
        val safeTotal = totalPages.coerceIn(1, 5000)
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.equals("ALL", ignoreCase = true)) {
            return PageRangeResult(
                valid = true,
                pageCount = safeTotal,
                normalizedSpec = "ALL"
            )
        }

        val selectedPages = LinkedHashSet<Int>()
        val tokens = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return PageRangeResult(false, 0, trimmed, "Enter ALL or page numbers like 1-5, 8")
        }

        for (token in tokens) {
            if ("-" in token) {
                val parts = token.split("-")
                if (parts.size != 2) {
                    return PageRangeResult(false, 0, trimmed, "Invalid range \"$token\". Use e.g. 1-5.")
                }
                val start = parts[0].trim().toIntOrNull()
                val end = parts[1].trim().toIntOrNull()
                if (start == null || end == null) {
                    return PageRangeResult(false, 0, trimmed, "Range \"$token\" must contain numbers.")
                }
                if (start < 1 || end < start || end > safeTotal) {
                    return PageRangeResult(
                        false,
                        0,
                        trimmed,
                        "Range $start-$end must be within 1 to $safeTotal."
                    )
                }
                for (p in start..end) {
                    selectedPages.add(p)
                }
            } else {
                val page = token.toIntOrNull()
                if (page == null || page < 1 || page > safeTotal) {
                    return PageRangeResult(
                        false,
                        0,
                        trimmed,
                        "Page \"$token\" must be between 1 and $safeTotal."
                    )
                }
                selectedPages.add(page)
            }
        }

        if (selectedPages.isEmpty()) {
            return PageRangeResult(false, 0, trimmed, "Select at least 1 page.")
        }

        return PageRangeResult(
            valid = true,
            pageCount = selectedPages.size,
            normalizedSpec = tokens.joinToString(", ").take(80)
        )
    }

    fun calculate(
        config: ShopConfig,
        effectivePages: Int,
        colorMode: PrintColorMode,
        printSide: PrintSide,
        paperSize: PaperSize,
        copies: Int,
        bindingOption: BindingOption,
        laminated: Boolean
    ): PriceBreakdown {
        val safePages = effectivePages.coerceIn(1, 5000)
        val safeCopies = copies.coerceIn(1, 500)

        val baseA4RatePaise = when (colorMode) {
            PrintColorMode.BW -> if (printSide == PrintSide.DOUBLE) config.bwDoubleA4Paise else config.bwSingleA4Paise
            PrintColorMode.COLOR -> if (printSide == PrintSide.DOUBLE) config.colorDoubleA4Paise else config.colorSingleA4Paise
        }

        val sizeMultiplierPercent = when (paperSize) {
            PaperSize.A4 -> 100L
            PaperSize.A3 -> config.a3MultiplierPercent
            PaperSize.LEGAL -> config.legalMultiplierPercent
            PaperSize.A5 -> config.a5MultiplierPercent
            PaperSize.BOND -> config.bondMultiplierPercent
        }

        val ratePerPagePaise = ((baseA4RatePaise * sizeMultiplierPercent) / 100.0).roundToLong().coerceAtLeast(50L)
        val printCostPaise = ratePerPagePaise * safePages.toLong() * safeCopies.toLong()

        val sheetsPerCopy = if (printSide == PrintSide.DOUBLE) {
            ceil(safePages / 2.0).toInt().coerceAtLeast(1)
        } else {
            safePages
        }

        val bindingFeePerCopy = when (bindingOption) {
            BindingOption.NONE -> 0L
            BindingOption.STAPLE -> config.stapleFeePaise
            BindingOption.SPIRAL -> config.spiralFeePaise
            BindingOption.SOFT_BIND -> config.softBindFeePaise
            BindingOption.HARD_BIND -> config.hardBindFeePaise
        }
        val bindingCostPaise = bindingFeePerCopy * safeCopies.toLong()

        val laminationCostPaise = if (laminated) {
            config.laminationPerPagePaise * sheetsPerCopy.toLong() * safeCopies.toLong()
        } else {
            0L
        }

        val finishingCostPaise = bindingCostPaise + laminationCostPaise
        val subtotal = printCostPaise + finishingCostPaise
        val freeDeliveryUnlocked = config.freeDeliveryMinPaise > 0L && subtotal >= config.freeDeliveryMinPaise
        val deliveryCostPaise = if (freeDeliveryUnlocked) 0L else config.deliveryFeePaise
        val totalAmountPaise = (subtotal + deliveryCostPaise).coerceAtLeast(50L)

        return PriceBreakdown(
            effectivePagesPerCopy = safePages,
            sheetsPerCopy = sheetsPerCopy,
            ratePerPagePaise = ratePerPagePaise,
            printCostPaise = printCostPaise,
            bindingCostPaise = bindingCostPaise,
            laminationCostPaise = laminationCostPaise,
            finishingCostPaise = finishingCostPaise,
            deliveryCostPaise = deliveryCostPaise,
            freeDeliveryUnlocked = freeDeliveryUnlocked,
            totalAmountPaise = totalAmountPaise
        )
    }

    fun formatInr(paise: Long): String {
        val rupees = paise / 100L
        val remPaise = kotlin.math.abs(paise % 100L)
        return if (remPaise == 0L) {
            "₹$rupees"
        } else {
            String.format(Locale.US, "₹%d.%02d", rupees, remPaise)
        }
    }

    fun formatInrDecimal(paise: Long): String {
        return String.format(Locale.US, "%.2f", paise / 100.0)
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
