package app.dost.ledger

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Sync retries, edits and duplicate payment alerts must never inflate totals. */
class SyncTest {
    private val day = LocalDate.of(2026, 12, 2)

    private fun sale(qty: Int) = SaleEntry("s1", day, Source.BOX, "tea", qty, rupees(10))
    private fun digital(id: String, ref: String?) =
        ReceiptEntry(id, day, Source.NOTIFICATION, PayMethod.DIGITAL, rupees(50), ref)

    @Test
    fun `same op delivered twice is stored once`() {
        val l = Ledger()
        val op = Op.Upsert(sale(10), version = 1)
        assertEquals(ApplyResult.APPLIED, l.apply(op))
        assertEquals(ApplyResult.ALREADY_HAD, l.apply(op)) // lost acknowledgement, box retries
        assertEquals(10, Closing.close(l, day).lines.single().qty)
    }

    @Test
    fun `edit wins and stale copy is ignored`() {
        val l = Ledger()
        l.apply(Op.Upsert(sale(10), 1))
        l.apply(Op.Upsert(sale(12), 2)) // merchant corrects on the phone
        assertEquals(ApplyResult.ALREADY_HAD, l.apply(Op.Upsert(sale(10), 1))) // box resends old copy
        assertEquals(12, Closing.close(l, day).lines.single().qty)
    }

    @Test
    fun `deleted entry does not come back from an old copy`() {
        val l = Ledger()
        l.apply(Op.Upsert(sale(10), 1))
        l.apply(Op.Delete("s1", 2))
        l.apply(Op.Upsert(sale(10), 1))
        assertEquals(0, Closing.close(l, day).lines.size)
    }

    @Test
    fun `repeated payment alert with same reference counts once`() {
        val l = Ledger()
        assertEquals(ApplyResult.APPLIED, l.apply(Op.Upsert(digital("n1", "UPI123"), 1)))
        assertEquals(ApplyResult.DUPLICATE_PAYMENT, l.apply(Op.Upsert(digital("n2", "UPI123"), 1)))
        assertEquals(rupees(50), Closing.close(l, day).receivedDigital)
    }

    @Test
    fun `alerts without a reference are not merged`() {
        val l = Ledger()
        l.apply(Op.Upsert(digital("n1", null), 1))
        l.apply(Op.Upsert(digital("n2", null), 1))
        assertEquals(rupees(100), Closing.close(l, day).receivedDigital)
    }
}
