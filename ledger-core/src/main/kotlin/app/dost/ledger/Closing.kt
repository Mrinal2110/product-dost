package app.dost.ledger

import java.time.LocalDate

/** Something the merchant should be asked before the close is final. Each can be skipped. */
sealed interface CloseQuestion {
    /** "Does your 80 include the 20 teas you entered earlier?" */
    data class DayTotalIncludesEarlier(
        val dayTotalEntryId: String,
        val productId: String,
        val dayTotalQty: Int,
        val earlierQty: Int,
    ) : CloseQuestion

    /** More than one day total for the same product; which one is right? */
    data class ConflictingDayTotals(val productId: String, val entryIds: List<String>) : CloseQuestion

    /**
     * Sales and money received don't match.
     * Positive [amount]: less money than sales (missing cash, unrecorded discount...).
     * Negative [amount]: more money than recorded sales.
     */
    data class CollectionGap(val amount: Paise) : CloseQuestion
}

data class ProductLine(
    val productId: String,
    val qty: Int,
    val grossAtList: Paise,
    val discount: Paise,
    val sales: Paise,
)

/**
 * The day's figures as data. How they are shown or spoken is decided elsewhere.
 * Profit is deliberately absent: it needs attributable costs we don't have yet.
 */
data class CloseReport(
    val day: LocalDate,
    val lines: List<ProductLine>,
    val grossAtList: Paise,
    /** Per-sale bargaining plus extra discounts confirmed at closing. */
    val discount: Paise,
    val sales: Paise,
    val receivedCash: Paise,
    val receivedDigital: Paise,
    val expenses: Paise,
    /** Last stock count seen for each product that day. */
    val stockCounts: Map<String, Int>,
    val questions: List<CloseQuestion>,
) {
    val received: Paise get() = receivedCash + receivedDigital

    /** Sales minus money received. 0 means everything is accounted for. */
    val gap: Paise get() = sales - received

    /** Money in minus money out, from recorded receipts and expenses only. */
    val cashFlow: Paise get() = received - expenses
}

object Closing {

    fun close(ledger: Ledger, day: LocalDate): CloseReport {
        val entries = ledger.entriesOn(day)
        val questions = mutableListOf<CloseQuestion>()

        val salesByProduct = entries.filterIsInstance<SaleEntry>().groupBy { it.productId }
        val lines = salesByProduct.map { (productId, sales) ->
            productLine(productId, countedSales(productId, sales, questions))
        }.sortedBy { it.productId }

        val extraDiscount = entries.filterIsInstance<ExtraDiscountEntry>().sumOf { it.amount }
        val receipts = entries.filterIsInstance<ReceiptEntry>()
        val expenses = entries.filterIsInstance<ExpenseEntry>().sumOf { it.amount }
        val stock = entries.filterIsInstance<StockCountEntry>()
            .groupBy { it.productId }
            .mapValues { (_, counts) -> counts.last().qty }

        val gross = lines.sumOf { it.grossAtList }
        val discount = lines.sumOf { it.discount } + extraDiscount
        val sales = gross - discount

        val report = CloseReport(
            day = day,
            lines = lines,
            grossAtList = gross,
            discount = discount,
            sales = sales,
            receivedCash = receipts.filter { it.method == PayMethod.CASH }.sumOf { it.amount },
            receivedDigital = receipts.filter { it.method == PayMethod.DIGITAL }.sumOf { it.amount },
            expenses = expenses,
            stockCounts = stock,
            questions = questions,
        )
        // Only ask about a gap once some money has been declared; otherwise there is nothing to compare.
        if (report.gap != 0L && receipts.isNotEmpty()) {
            questions += CloseQuestion.CollectionGap(report.gap)
        }
        return report
    }

    /**
     * Decide which sale entries count, so a day total never double-counts earlier entries.
     *
     * - No day total: every entry counts.
     * - Day total that includes earlier entries (or answer unknown): only the day total counts.
     *   Unknown is treated as inclusive because overcounting is worse than undercounting,
     *   and a question is raised.
     * - Day total that excludes earlier entries: everything counts.
     */
    private fun countedSales(
        productId: String,
        sales: List<SaleEntry>,
        questions: MutableList<CloseQuestion>,
    ): List<SaleEntry> {
        val dayTotals = sales.filter { it.isDayTotal }
        val others = sales.filterNot { it.isDayTotal }
        if (dayTotals.isEmpty()) return sales

        if (dayTotals.size > 1) {
            questions += CloseQuestion.ConflictingDayTotals(productId, dayTotals.map { it.id })
        }
        val total = dayTotals.last()
        if (others.isEmpty()) return listOf(total)

        return when (total.includesEarlier) {
            true -> listOf(total)
            false -> others + total
            null -> {
                questions += CloseQuestion.DayTotalIncludesEarlier(
                    dayTotalEntryId = total.id,
                    productId = productId,
                    dayTotalQty = total.qty,
                    earlierQty = others.sumOf { it.qty },
                )
                listOf(total)
            }
        }
    }

    private fun productLine(productId: String, counted: List<SaleEntry>) = ProductLine(
        productId = productId,
        qty = counted.sumOf { it.qty },
        grossAtList = counted.sumOf { it.grossAtList },
        discount = counted.sumOf { it.discount },
        sales = counted.sumOf { it.actualValue },
    )
}
