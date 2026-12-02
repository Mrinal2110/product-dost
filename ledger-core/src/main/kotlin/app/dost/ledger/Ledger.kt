package app.dost.ledger

import java.time.LocalDate

/**
 * A change to the ledger. Phone and box exchange these during sync.
 *
 * [version] must increase every time the same record is edited. A simple rule is
 * a per-device counter combined with the device id, but any monotonic value works.
 */
sealed interface Op {
    val entryId: String
    val version: Long

    data class Upsert(val entry: Entry, override val version: Long) : Op {
        override val entryId: String get() = entry.id
    }

    data class Delete(override val entryId: String, override val version: Long) : Op
}

enum class ApplyResult {
    /** The change was stored. */
    APPLIED,

    /** Same or older version already seen; nothing changed. Safe to acknowledge again. */
    ALREADY_HAD,

    /** A different record with the same payment reference exists; the alert was a duplicate. */
    DUPLICATE_PAYMENT,
}

/**
 * The merchant's business records. Pure logic: no storage, no Android.
 *
 * Rules enforced here:
 * - applying the same op twice never changes totals (sync retries are safe);
 * - an older version never overwrites a newer one, including after a delete;
 * - two receipts or expenses with the same payment reference count once.
 */
class Ledger {
    private data class Slot(val entry: Entry?, val version: Long) // entry == null means deleted

    private val slots = linkedMapOf<String, Slot>()

    fun apply(op: Op): ApplyResult {
        val existing = slots[op.entryId]
        if (existing != null && op.version <= existing.version) return ApplyResult.ALREADY_HAD

        if (op is Op.Upsert && isDuplicatePayment(op.entry)) return ApplyResult.DUPLICATE_PAYMENT

        slots[op.entryId] = when (op) {
            is Op.Upsert -> Slot(op.entry, op.version)
            is Op.Delete -> Slot(null, op.version)
        }
        return ApplyResult.APPLIED
    }

    fun entries(): List<Entry> = slots.values.mapNotNull { it.entry }

    fun entriesOn(day: LocalDate): List<Entry> = entries().filter { it.day == day }

    private fun isDuplicatePayment(entry: Entry): Boolean {
        val ref = when (entry) {
            is ReceiptEntry -> entry.externalRef
            is ExpenseEntry -> entry.externalRef
            else -> null
        } ?: return false
        return entries().any { other ->
            other.id != entry.id && when (other) {
                is ReceiptEntry -> entry is ReceiptEntry && other.externalRef == ref
                is ExpenseEntry -> entry is ExpenseEntry && other.externalRef == ref
                else -> false
            }
        }
    }
}
