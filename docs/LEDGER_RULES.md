# Ledger and closing rules (v0.1)

These rules are implemented in `ledger-core/` and checked by its tests. If a rule changes, change the test first.

## Money
- All amounts are stored in **paise** (`Long`). ₹10 = 1000. Never floating point.
- A sale stores a **snapshot of the list price** at the time of sale, so later price changes don't rewrite history.

## Records
| Record | Meaning |
|---|---|
| `SaleEntry` | A sale, a batch, or a whole-day total for one product. Bargained units are listed as `PriceTier`s ("2 at ₹8"); the rest sold at list price. |
| `ReceiptEntry` | Money received, cash or digital. Optional payment reference. |
| `ExpenseEntry` | Business spending, e.g. milk. Supplier, item and quantity are optional. |
| `ExtraDiscountEntry` | Bargaining confirmed at closing but not recorded per sale. |
| `StockCountEntry` | A counted stock level. |

Every record has a **stable ID** created once on the phone or box. That ID is how sync recognises the same record twice.

## Discounts
- Discount = (quantity × list price) − actual value. "Ten teas, two at eight" at ₹10 list = ₹96 sales, ₹4 discount.
- Routine bargaining is recorded, never questioned or flagged.
- A sale with more bargained units than its quantity is rejected as invalid.

## No double counting
1. **Day totals.** If a day total exists for a product alongside earlier entries:
   - merchant says it *includes* them → count only the day total;
   - merchant says it *doesn't* → count everything;
   - not yet asked → count only the day total (overcounting is worse) and raise a question.
2. **Two day totals** for the same product → use the latest and raise a question.
3. **Payment alerts.** Two receipts (or two expenses) with the same payment reference count once. Alerts with no reference are not merged; the merchant reconciles them.
4. **Sync.** Each change carries a version. Same or older version → ignored. A deleted record cannot come back from an old copy.

## Closing report (data only; presentation decided later)
- Per product: quantity, value at list price, discount, sales.
- Day: gross at list, discount (per-sale + extra), sales, cash received, digital received, expenses, last stock counts.
- `gap` = sales − received. `cashFlow` = received − expenses.
- **Profit is not reported** until attributable costs are known.

## Questions raised at closing (all skippable)
| Question | When |
|---|---|
| `DayTotalIncludesEarlier` | A day total exists alongside earlier entries and overlap is unknown. |
| `ConflictingDayTotals` | More than one day total for a product. |
| `CollectionGap` | Sales ≠ money received, and at least one receipt was declared. A "yes, it was discount" answer is recorded as an `ExtraDiscountEntry`; "no" or skip leaves the gap open. |

## Not in the core (app layer)
- Parsing speech or payment notifications into records.
- Discarding personal payments: they must be dropped **before** reaching the ledger and never stored, logged or synced.
- Storage, encryption, UI, language.
