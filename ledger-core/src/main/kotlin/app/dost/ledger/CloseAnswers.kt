package app.dost.ledger

/**
 * Turns the merchant's answers to closing questions into ledger changes.
 * A "no" or a skip produces nothing: the gap or question simply stays open.
 */
object CloseAnswers {

    /**
     * "Was the ₹20 difference a discount?" -> yes.
     * Only a shortfall (positive gap) can be a discount.
     */
    fun gapWasDiscount(report: CloseReport, newEntryId: String, source: Source = Source.MANUAL): ExtraDiscountEntry? {
        if (report.gap <= 0) return null
        return ExtraDiscountEntry(newEntryId, report.day, source, report.gap)
    }

    /**
     * "Was the rest cash?" -> yes. Records the shortfall as cash received.
     * Used after a rush when digital payments were tracked and the remainder is likely cash.
     */
    fun gapWasCash(report: CloseReport, newEntryId: String, source: Source = Source.MANUAL): ReceiptEntry? {
        if (report.gap <= 0) return null
        return ReceiptEntry(newEntryId, report.day, source, PayMethod.CASH, report.gap)
    }

    /** "Does your 80 include the 20 you entered earlier?" */
    fun dayTotalIncludesEarlier(dayTotal: SaleEntry, includes: Boolean): SaleEntry {
        require(dayTotal.isDayTotal) { "not a day total" }
        return dayTotal.copy(includesEarlier = includes)
    }
}
