package app.dost.ledger

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class CloseAnswersTest {
    private val day = LocalDate.of(2026, 12, 2)
    private var v = 0L
    private fun Ledger.put(e: Entry) = apply(Op.Upsert(e, ++v))

    private fun rushDay() = Ledger().apply {
        put(SaleEntry("s1", day, Source.BOX, "tea", 15, rupees(10)))
        put(SaleEntry("s2", day, Source.BOX, "biscuit", 30, rupees(5)))
        put(ReceiptEntry("r1", day, Source.NOTIFICATION, PayMethod.DIGITAL, rupees(180), "UPI1"))
    }

    @Test
    fun `after the rush - was the rest cash - yes`() {
        val l = rushDay()
        val before = Closing.close(l, day)
        assertEquals(rupees(120), before.gap) // 150 + 150 sales, 180 digital
        l.put(CloseAnswers.gapWasCash(before, "r2")!!)
        val after = Closing.close(l, day)
        assertEquals(rupees(120), after.receivedCash)
        assertEquals(0, after.gap)
        assertEquals(emptyList(), after.questions)
    }

    @Test
    fun `gap answered as discount`() {
        val l = rushDay()
        l.put(CloseAnswers.gapWasDiscount(Closing.close(l, day), "x1")!!)
        val r = Closing.close(l, day)
        assertEquals(rupees(180), r.sales)
        assertEquals(rupees(120), r.discount)
    }

    @Test
    fun `surplus cannot become discount or cash`() {
        val l = Ledger().apply {
            put(SaleEntry("s1", day, Source.BOX, "tea", 1, rupees(10)))
            put(ReceiptEntry("r1", day, Source.MANUAL, PayMethod.CASH, rupees(20)))
        }
        val r = Closing.close(l, day)
        assertEquals(null, CloseAnswers.gapWasDiscount(r, "x"))
        assertEquals(null, CloseAnswers.gapWasCash(r, "x"))
    }

    @Test
    fun `answering the overlap question`() {
        val l = Ledger().apply {
            put(SaleEntry("s1", day, Source.BOX, "tea", 20, rupees(10)))
            put(SaleEntry("d1", day, Source.MANUAL, "tea", 80, rupees(10), isDayTotal = true))
        }
        val total = l.entries().first { it.id == "d1" } as SaleEntry
        l.put(CloseAnswers.dayTotalIncludesEarlier(total, includes = false))
        val r = Closing.close(l, day)
        assertEquals(100, r.lines.single().qty)
        assertEquals(emptyList(), r.questions)
    }
}
