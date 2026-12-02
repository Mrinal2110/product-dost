# Decisions

Status key: **Approved** (founder agreed) · **Proposed** (awaiting founder) · **Open**.

| Date | Decision | Status |
|---|---|---|
| 2026-12-02 | Build the Android app before the box. The ledger and closing logic is the product core. | Approved |
| 2026-12-02 | Prototype in **English**. All user-facing text goes through language resources so Telugu/Hindi can be added without code changes. Field trials still need the real language. | Approved |
| 2026-12-02 | Payment notifications: support only the two apps most vendors use; learn formats from real alerts collected once the prototype exists. Manual closing must always work without alerts. | Approved |
| 2026-12-02 | Report is **data only**, produced when the merchant asks. Picture vs text presentation decided later. | Approved |
| 2026-12-02 | Phone compatibility will be tested; pick a minimum Android version and a low-end reference phone. | Approved |
| 2026-12-02 | Language: Kotlin (native Android). Ledger logic lives in a pure Kotlin module (`ledger-core`) with no Android dependency. | Proposed |
| 2026-12-02 | Records stored on the phone only for now. | Proposed (interim) |
| — | Backup: Helper's server vs merchant's own account (e.g. Google Drive). Server backup needs explicit consent, encryption, deletion and DPDP Act compliance. | Open |
| — | Box compute: ESP32 cannot do free-sentence speech (fixed English/Chinese command lists only). Bench-test on a Raspberry Pi first. | Open |
