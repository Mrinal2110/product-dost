# Helper (product-dost) — instructions for building the app

Helper is a quiet bookkeeping companion for Indian street vendors (tea stalls etc.). An Android app, later paired with a voice box. Read `docs/LEDGER_RULES.md` and `docs/DECISIONS.md` before changing anything.

## Ground rules
- **`ledger-core/` is the source of truth** for records, totals, duplicate handling and closing questions. The app must not re-implement any accounting. If a rule needs to change, change `ledger-core` and its tests first.
- Money is `Long` paise everywhere. Never `Double`.
- **No hard-coded user-facing text.** Every label, message, error, notification and spoken line goes in `strings.xml` (English for the prototype). Telugu and Hindi come later without code changes.
- Prototype language: English. Minimum: Android 8.0 (API 26) unless the founder decides otherwise; test on a low-end phone.
- Records stay **on the phone only**. No cloud, no backup, no analytics, no crash reporting that includes business data. Backup is an open decision.
- **Personal payments**: when the merchant marks a payment notification "personal", drop it immediately. No storage, log, sync or analysis, ever. Unanswered candidates are never counted as confirmed.
- Don't add features outside `docs/DECISIONS.md` without asking the founder (scope discipline).

## Suggested stack
Kotlin, Jetpack Compose, Room with SQLCipher (or Android Keystore–backed encryption) for local encrypted storage, `:app` module depending on `:ledger-core`. Keep it simple; no backend.

## Build order (each step must pass before the next)
1. **Local close.** Language strings, product setup (name, price, optional aliases), manual entry of sales / batches / day totals / receipts / expenses / stock, corrections, encrypted storage, a Today screen, and the closing report from `Closing.close`.
   *Pass:* on a real phone with internet, microphone and notification access unused, enter the worked example (80 teas today, 10 at ₹8; ₹500 digital, ₹260 cash; ₹200 milk), close, restart the phone, and get the same totals: sales ₹780, discount ₹20, received ₹760, gap ₹20, cash flow ₹560.
2. **Typed or spoken entry.** Use `SaleParser` for sentences like "sold ten teas, two at eight". Always show or speak back the interpretation before saving. On `NeedsClarification`, ask, don't guess. Tap-to-speak uses Android's on-device recognizer (English).
3. **Closing questions.** Show each `CloseQuestion` as a short yes / no / skip. Apply answers with `CloseAnswers`. Skip leaves things open.
4. **Payment notifications** (only after real alert samples exist). `NotificationListenerService` filtered to the two chosen UPI business apps; parse locally; ask business vs personal; personal → discard. Use the payment reference as `externalRef` so repeats count once. Manual closing must still work with permission denied or revoked.

## Testing
- `./gradlew :ledger-core:test` must stay green.
- Add a test to `ledger-core` for any new accounting case before using it in the app.
