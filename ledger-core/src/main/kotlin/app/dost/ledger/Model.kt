package app.dost.ledger

import java.time.LocalDate

/**
 * Money is always stored in paise (1 rupee = 100 paise) as a Long.
 * Never use floating point for money.
 */
typealias Paise = Long

fun rupees(r: Long): Paise = r * 100

/** A product the merchant sells, with its usual (list) price. */
data class Product(
    val id: String,
    val name: String,
    val listPrice: Paise,
    val aliases: Set<String> = emptySet(),
) {
    init {
        require(listPrice >= 0) { "listPrice must not be negative" }
    }
}

enum class PayMethod { CASH, DIGITAL }

/** Where an entry came from. Used for review and debugging, never for totals. */
enum class Source { MANUAL, VOICE, BOX, NOTIFICATION }

/** Some units of a sale that went for a non-list price, e.g. "two at eight". */
data class PriceTier(val qty: Int, val unitPrice: Paise) {
    init {
        require(qty > 0) { "tier qty must be positive" }
        require(unitPrice >= 0) { "tier price must not be negative" }
    }
}

/**
 * Every ledger record. [id] is stable for life: it is created once (on the phone
 * or the box) and is how sync recognises the same record arriving twice.
 */
sealed interface Entry {
    val id: String
    val day: LocalDate
    val source: Source
}

/**
 * A sale, a batch, or a whole-day total for one product.
 *
 * [listPrice] is a snapshot of the product's usual price at the time of the sale,
 * so later price changes don't rewrite history.
 * Units not covered by [bargained] were sold at [listPrice].
 */
data class SaleEntry(
    override val id: String,
    override val day: LocalDate,
    override val source: Source,
    val productId: String,
    val qty: Int,
    val listPrice: Paise,
    val bargained: List<PriceTier> = emptyList(),
    /** True when the merchant declared a total for the whole day ("80 teas today"). */
    val isDayTotal: Boolean = false,
    /**
     * For a day total only: does it include sales already entered that day?
     * null = not yet asked. The closing report raises a question when it matters.
     */
    val includesEarlier: Boolean? = null,
) : Entry {
    init {
        require(qty > 0) { "qty must be positive" }
        require(listPrice >= 0) { "listPrice must not be negative" }
        require(bargained.sumOf { it.qty } <= qty) { "bargained units exceed qty" }
        require(isDayTotal || includesEarlier == null) { "includesEarlier only applies to day totals" }
    }

    val grossAtList: Paise get() = qty * listPrice
    val actualValue: Paise
        get() {
            val bargainedQty = bargained.sumOf { it.qty }
            return bargained.sumOf { it.qty * it.unitPrice } + (qty - bargainedQty) * listPrice
        }
    val discount: Paise get() = grossAtList - actualValue
}

/** Money actually received, cash or digital. */
data class ReceiptEntry(
    override val id: String,
    override val day: LocalDate,
    override val source: Source,
    val method: PayMethod,
    val amount: Paise,
    /** Payment-app transaction reference, when known. Used to drop duplicate alerts. */
    val externalRef: String? = null,
) : Entry {
    init {
        require(amount > 0) { "receipt amount must be positive" }
    }
}

/** A business expense, e.g. a milk purchase. Supplier and item details are optional. */
data class ExpenseEntry(
    override val id: String,
    override val day: LocalDate,
    override val source: Source,
    val amount: Paise,
    val description: String = "",
    val method: PayMethod? = null,
    val supplier: String? = null,
    val productId: String? = null,
    val qty: Int? = null,
    val externalRef: String? = null,
) : Entry {
    init {
        require(amount > 0) { "expense amount must be positive" }
    }
}

/**
 * Bargaining the merchant confirms at closing but did not record per sale,
 * e.g. "Was there another ₹20 discount?" -> yes.
 */
data class ExtraDiscountEntry(
    override val id: String,
    override val day: LocalDate,
    override val source: Source,
    val amount: Paise,
) : Entry {
    init {
        require(amount > 0) { "extra discount must be positive" }
    }
}

/** A counted stock level for a product at some point in the day. */
data class StockCountEntry(
    override val id: String,
    override val day: LocalDate,
    override val source: Source,
    val productId: String,
    val qty: Int,
) : Entry {
    init {
        require(qty >= 0) { "stock count must not be negative" }
    }
}
