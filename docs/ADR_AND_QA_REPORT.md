# Architecture Decision Records (ADR) & QA Acceptance Report — Accountix v2.0

## 1. Architecture Decision Records (§15, §24.6, §25.5)

| ID | Date | Topic | Decision | Rationale |
|---|---|---|---|---|
| ADR-0001 | 2026-11-30 | Financial Storage & Double-Entry Engine (§5.1, §6) | All amounts are stored as exact 64-bit integer minor-units (`Long` in Rials) and posted atomically through `LedgerEngine` (`documents` + `journal_entries`). Account balances are strictly derived from `SUM(debitMinor - creditMinor)` on `1001` asset sub-accounts. | Prevents floating-point rounding drift and ensures `Σ Debit == Σ Credit` on every mutation. |
| ADR-0002 | 2026-11-30 | Immutable Corrections & Append-Only Audit Trail (§6.3) | Finalized documents are never silently updated or deleted. Voiding/correcting a transaction generates a reversing `correction` document and appends an immutable row to `audit_log`. | Preserves complete financial auditability per §6.3 Invariants #2 and #3. |
| ADR-0003 | 2026-11-30 | SMS Intelligence v2.0 & Google Play Creator Program Compliance (§19.2, §19.3, §21.3) | Implemented full `SmsIntelligenceEngine` v2.0 with all 59 reference banks, exact sender resolution, ambiguity reporting (`20004002`, `300058`), neutralizers, and false-positive guards (`S01–S18`, `L01–L58`) using zero-permission Manual Paste, Preset Scenarios, and `Intent.ACTION_SEND` Share integration without adding prohibited `READ_SMS`/`RECEIVE_SMS` permissions to `AndroidManifest.xml`. | Complies with §21.3 ("هیچ مجوز SMS در Manifest صرفاً به‌عنوان placeholder اضافه نشود") and Google Play Creator Program policy. |
| ADR-0004 | 2026-11-30 | Design System, Soft Glassmorphism & Performance Profiles (§18, §23) | Bundled local `Vazirmatn` font (`R.font.vazirmatn`), centralized Light/Dark tokens (`#5267D8` / `#91A0FF`), restricted glassmorphic surfaces to the Hero Balance Card and Floating Navigation Bar, and provided 4 selectable `VisualPerformanceProfile` modes (`HIGH`, `BALANCED`, `LOW_END`, `REDUCED_MOTION`). | Guarantees 60fps smoothness and high contrast across flagship and low-end devices. |

## 2. Verification Matrix (§25.6)

- **SMS Lookup Tests (`L01–L58`)**: 58/58 Automated Unit Tests Passing
- **SMS Semantic Tests (`S01–S18`)**: 18/18 Automated Unit Tests Passing
- **Double-Entry Property-Based Invariant Test**: 1,000 random operations (`Σ Debit == Σ Credit`) Passing
- **Jalali Calendar Leap Year (`1403` vs `1404` / `30 Esfand`) & Money Conversion (`×10` Toman/Rial)**: Passing
- **Robolectric End-to-End Integration Test**: Room DB seeding, double-entry posting, reversing correction document, SMS confirmation gate, and AES-GCM encrypted backup round-trip Passing
