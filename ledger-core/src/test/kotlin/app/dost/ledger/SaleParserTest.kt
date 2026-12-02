package app.dost.ledger

import app.dost.ledger.SaleParser.ParseResult
import app.dost.ledger.SaleParser.Reason
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class SaleParserTest {
    private val tea = Product("tea", "tea", rupees(10), setOf("chai"))
    private val samosa = Product("samosa", "samosa", rupees(15))
    private val biscuit = Product("biscuit", "biscuit", rupees(5))
    private val parser = SaleParser(listOf(tea, samosa, biscuit))

    private fun draft(text: String) = (parser.parse(text) as? ParseResult.Parsed)?.draft
        ?: error("expected a parse for: $text, got ${parser.parse(text)}")

    private fun reason(text: String) = (parser.parse(text) as? ParseResult.NeedsClarification)?.reason

    @Test
    fun `box acceptance sentence`() {
        val d = draft("Sold ten teas, two at eight rupees each.")
        assertEquals(tea, d.product)
        assertEquals(10, d.qty)
        assertEquals(listOf(PriceTier(2, rupees(8))), d.bargained)
        assertEquals(false, d.isDayTotal)
        val e = d.toEntry("s1", LocalDate.of(2026, 12, 2), Source.VOICE)
        assertEquals(rupees(96), e.actualValue)
    }

    @Test
    fun `day total with bargaining`() {
        val d = draft("I sold 80 cups of tea today. Ten went for ₹8 instead of ₹10.")
        assertEquals(80, d.qty)
        assertEquals(listOf(PriceTier(10, rupees(8))), d.bargained)
        assertEquals(true, d.isDayTotal)
    }

    @Test
    fun `plain sale at list price`() {
        val d = draft("three samosas")
        assertEquals(samosa, d.product)
        assertEquals(3, d.qty)
        assertEquals(emptyList(), d.bargained)
    }

    @Test
    fun `whole sale at one price`() {
        assertEquals(listOf(PriceTier(4, rupees(12))), draft("4 samosa at 12").bargained)
        assertEquals(listOf(PriceTier(4, rupees(12))), draft("four samosas 12 each").bargained)
    }

    @Test
    fun `alias and compound numbers`() {
        val d = draft("twenty five chai")
        assertEquals(tea, d.product)
        assertEquals(25, d.qty)
        assertEquals(120, draft("a hundred and twenty teas in total").qty)
        assertEquals(24, draft("two dozen biscuits").qty)
        assertEquals(1, draft("sold a tea").qty)
    }

    @Test
    fun `list price tier is not a discount`() {
        assertEquals(emptyList(), draft("5 teas, 2 at 10").bargained)
    }

    @Test
    fun `unclear sentences ask instead of guessing`() {
        assertEquals(Reason.NO_PRODUCT, reason("sold ten coffees"))
        assertEquals(Reason.MANY_PRODUCTS, reason("ten teas and five samosas"))
        assertEquals(Reason.NO_QUANTITY, reason("tea at eight"))
        assertEquals(Reason.AMBIGUOUS_PRICE, reason("2 samosas for 25"))
        assertEquals(Reason.TOO_MANY_BARGAINED, reason("5 teas, 7 at 8"))
    }

    @Test
    fun `adjacent numbers are not merged`() {
        assertEquals("10 tea 2 at 8", SaleParser.normalize("ten tea two at eight"))
    }
}
