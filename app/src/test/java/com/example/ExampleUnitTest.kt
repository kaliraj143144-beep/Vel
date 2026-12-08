package com.example

import com.example.data.BindingOption
import com.example.data.PaperSize
import com.example.data.PrintColorMode
import com.example.data.PrintPriceCalculator
import com.example.data.PrintSide
import com.example.data.ShopConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun pageRangeParser_parsesSingleRangesAndCommas() {
        val result = PrintPriceCalculator.parsePageRange("1-5, 8", 20)
        assertTrue(result.valid)
        assertEquals(6, result.pageCount)

        val allResult = PrintPriceCalculator.parsePageRange("ALL", 14)
        assertTrue(allResult.valid)
        assertEquals(14, allResult.pageCount)

        val invalidResult = PrintPriceCalculator.parsePageRange("1-25", 10)
        assertFalse(invalidResult.valid)
    }

    @Test
    fun priceCalculator_computesAccurateInrPaiseBreakdown() {
        val config = ShopConfig()
        val breakdown = PrintPriceCalculator.calculate(
            config = config,
            effectivePages = 10,
            colorMode = PrintColorMode.BW,
            printSide = PrintSide.DOUBLE,
            paperSize = PaperSize.A4,
            copies = 2,
            bindingOption = BindingOption.SPIRAL,
            laminated = false
        )
        // 10 pages * 2 copies * Rs. 1.50 (150 paise) = 3000 paise
        // Spiral binding: 2 copies * Rs. 40 (4000 paise) = 8000 paise
        // Delivery: Rs. 50 (5000 paise)
        assertEquals(3000L, breakdown.printCostPaise)
        assertEquals(8000L, breakdown.finishingCostPaise)
        assertEquals(5000L, breakdown.deliveryCostPaise)
        assertEquals(16000L, breakdown.totalAmountPaise)
    }

    @Test
    fun tamilNaduValidators_validatePinAndMobile() {
        assertTrue(PrintPriceCalculator.isValidTamilNaduPin("600017"))
        assertTrue(PrintPriceCalculator.isValidTamilNaduPin("625001"))
        assertFalse(PrintPriceCalculator.isValidTamilNaduPin("110001"))
        assertTrue(PrintPriceCalculator.isValidIndianMobile("7825878523"))
        assertFalse(PrintPriceCalculator.isValidIndianMobile("12345"))
    }
}
