# product-dost — Helper v0.1

Helper is a quiet bookkeeping companion for Indian street vendors: a voice box at the counter plus an Android app. It records sales (including bargaining), money received, expenses and stock, then gives a short closing report.

This repo currently contains the **ledger core**: the records, the closing calculation, the no-double-counting rules, an English sentence parser for sales and closing-answer handling, as plain Kotlin with tests. The Android app and the box come next; `CLAUDE.md` has the build instructions for the app.

## Layout
```
ledger-core/          Pure Kotlin. No Android. Records, sync rules, closing report.
docs/LEDGER_RULES.md  The accounting rules the code implements.
docs/DECISIONS.md     What has been decided, and what is still open.
```

## Run the tests
Requires JDK 17+.
```
./gradlew :ledger-core:test
```
Or open the folder in Android Studio / IntelliJ and run the tests in `ledger-core/src/test`.

## Status
| Part | State |
|---|---|
| Ledger core | Written; 25 tests pass (verified with the Kotlin 2.0.21 compiler). Not yet run through `./gradlew` on a machine with internet. |
| Android app | Not started |
| Payment notification reading | Not started; waits for real alert samples |
| Box | Not started; speech bench test pending |
