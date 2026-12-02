package app.dost.ledger

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Worked examples from the Helper v0.1 project documents. */
class ClosingTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val tea = Product("tea", "Tea", rupees(10))
    private var v = 0L

    private fun Ledger.put(e: Entry) = apply(Op.Upsert(e, ++v))

    private fun teaSale(id: String, qty: Int, bargained: List<PriceTier> = emptyList(), dayTotal: Boolean = false, includes: Boolean? = null) =
        SaleEntry(id, day, Source.MANUAL, tea.id, qty, tea.listPrice, bargained, dayTotal, includes)

    private fun cash(id: String, r: Long) = ReceiptEntry(id, day, Source.MANUAL, PayMethod.CASH, rupees(r))
    private fun digital(id: String, r: Long, ref: String? = null) =
        ReceiptEntry(id, day, Source.NOTIFICATION, PayMethod.DIGITAL, rupees(r), ref)

    @Test
    fun `box acceptance - ten teas, two at eight`() {
        val l = Ledger()
        l.put(teaSale("s1", 10, listOf(PriceTier(2, rupees(8)))))
        val r = Closing.close(l, day)
        assertEquals(rupees(96), r.sales)
        assertEquals(rupees(4), r.discount)
        assertEquals(10, r.lines.single().qty)
        assertTrue(r.questions.isEmpty(), "no receipts declared yet, so no gap question")
    }

    @Test
    fun `tea seller closes the day`() {
        val l = Ledger()
        l.put(teaSale("d1", 80, listOf(PriceTier(10, rupees(8))), dayTotal = true))
        l.put(digital("r1", 500))
        l.put(cash("r2", 260))
        val r = Closing.close(l, day)
        assertEquals(rupees(800), r.grossAtList)
        assertEquals(rupees(20), r.discount)
        assertEquals(rupees(780), r.sales)
        assertEquals(rupees(760), r.received)
        assertEquals(rupees(20), r.gap)
        assertEquals(listOf<CloseQuestion>(CloseQuestion.CollectionGap(rupees(20))), r.questions)
    }

    @Test
    fun `confirming an extra discount closes the gap`() {
        val l = Ledger()
        l.put(teaSale("d1", 80, listOf(PriceTier(10, rupees(8))), dayTotal = true))
        l.put(digital("r1", 500))
        l.put(cash("r2", 260))
        l.put(ExtraDiscountEntry("x1", day, Source.MANUAL, rupees(20)))
        val r = Closing.close(l, day)
        assertEquals(rupees(760), r.sales)
        assertEquals(rupees(40), r.discount)
        assertEquals(0, r.gap)
        assertTrue(r.questions.isEmpty())
    }

    @Test
    fun `milk purchase shows as expense and cash flow`() {
        val l = Ledger()
        l.put(teaSale("d1", 80, listOf(PriceTier(10, rupees(8))), dayTotal = true))
        l.put(digital("r1", 500))
        l.put(cash("r2", 260))
        l.put(ExpenseEntry("e1", day, Source.MANUAL, rupees(200), "milk"))
        val r = Closing.close(l, day)
        assertEquals(rupees(200), r.expenses)
        assertEquals(rupees(560), r.cashFlow)
    }

    @Test
    fun `day total with unknown overlap counts once and asks`() {
        val l = Ledger()
        l.put(teaSale("s1", 20))
        l.put(teaSale("d1", 80, dayTotal = true))
        val r = Closing.close(l, day)
        assertEquals(80, r.lines.single().qty)
        assertEquals(
            listOf<CloseQuestion>(CloseQuestion.DayTotalIncludesEarlier("d1", "tea", 80, 20)),
            r.questions,
        )
    }

    @Test
    fun `day total answered inclusive or exclusive`() {
        val inclusive = Ledger().apply {
            put(teaSale("s1", 20)); put(teaSale("d1", 80, dayTotal = true, includes = true))
        }
        assertEquals(80, Closing.close(inclusive, day).lines.single().qty)

        val exclusive = Ledger().apply {
            put(teaSale("s1", 20)); put(teaSale("d1", 80, dayTotal = true, includes = false))
        }
        assertEquals(100, Closing.close(exclusive, day).lines.single().qty)
    }

    @Test
    fun `other days are not mixed in`() {
        val l = Ledger()
        l.put(teaSale("s1", 5))
        l.put(SaleEntry("s2", day.minusDays(1), Source.MANUAL, tea.id, 7, tea.listPrice))
        assertEquals(5, Closing.close(l, day).lines.single().qty)
    }

    @Test
    fun `more bargained units than sold is rejected`() {
        assertFailsWith<IllegalArgumentException> { teaSale("bad", 2, listOf(PriceTier(3, rupees(8)))) }
    }
}
