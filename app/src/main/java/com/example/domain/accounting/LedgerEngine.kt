package com.example.domain.accounting

import com.example.core.common.UuidV7
import com.example.core.database.DocumentEntity
import com.example.core.database.JournalEntryEntity
import com.example.core.database.LedgerAccountEntity

/**
 * Pure Double-Entry Accounting Engine (§6.1, §6.2, §6.3 of Accountix Spec v2.0).
 * Non-negotiable invariants enforced by LedgerEngine:
 * 1. Σ debitMinor == Σ creditMinor for every document (> 0).
 * 2. Every line has positive debit or credit (not both, not zero/negative).
 * 3. Uniform currencyCode across all lines in a document.
 * 4. Finalized documents cannot be silently mutated; corrections generate a reversing/correcting document.
 */
data class ProposedJournalLine(
    val ledgerAccountCode: String,
    val subAccountId: String? = null,
    val debitMinor: Long = 0L,
    val creditMinor: Long = 0L,
    val currencyCode: String = "IRR",
    val memo: String = ""
)

data class ProposedDocument(
    val id: String = UuidV7.generate(),
    val workspaceId: String,
    val docNo: Int,
    val docType: String, // "tx" | "opening" | "adjustment" | "correction" | "debt" | "settlement"
    val dateLocal: String,
    val memo: String,
    val sourceTransactionId: String? = null,
    val correctionOfDocId: String? = null,
    val lines: List<ProposedJournalLine>
)

sealed class LedgerValidationResult {
    data class Valid(
        val document: DocumentEntity,
        val entries: List<JournalEntryEntity>,
        val totalDebitMinor: Long,
        val totalCreditMinor: Long
    ) : LedgerValidationResult()

    data class Invalid(val reason: String) : LedgerValidationResult()
}

object LedgerEngine {

    const val CODE_CASH_AND_BANK = "1001"     // دارایی: موجودی حساب‌ها و کیف‌پول‌ها
    const val CODE_ACCOUNTS_RECEIVABLE = "1101" // دارایی: طلب از اشخاص (بدهکاران)
    const val CODE_ACCOUNTS_PAYABLE = "2101"    // بدهی: بدهی به اشخاص (بستانکاران)
    const val CODE_OPENING_EQUITY = "3001"      // سرمایه: سرمایه و موجودی افتتاحیه
    const val CODE_RECONCILIATION_EQUITY = "3002" // سرمایه: تعدیل مغایرت‌گیری موجودی
    const val CODE_DEFAULT_INCOME = "4001"      // درآمد عمومی / فروش
    const val CODE_DEFAULT_EXPENSE = "5001"     // هزینه عمومی

    fun defaultSystemLedgerAccounts(): List<LedgerAccountEntity> = listOf(
        LedgerAccountEntity(CODE_CASH_AND_BANK, "موجودی نقد و بانک", "asset"),
        LedgerAccountEntity(CODE_ACCOUNTS_RECEIVABLE, "حساب‌های دریافتنی (طلب از اشخاص)", "asset"),
        LedgerAccountEntity(CODE_ACCOUNTS_PAYABLE, "حساب‌های پرداختنی (بدهی به اشخاص)", "liability"),
        LedgerAccountEntity(CODE_OPENING_EQUITY, "سرمایه و موجودی افتتاحیه", "equity"),
        LedgerAccountEntity(CODE_RECONCILIATION_EQUITY, "تعدیلات مغایرت‌گیری", "equity"),
        LedgerAccountEntity("4001", "درآمد حقوق و دستمزد", "income"),
        LedgerAccountEntity("4002", "درآمد فروش و خدمات", "income"),
        LedgerAccountEntity("4003", "سود بانکی و سرمایه‌گذاری", "income"),
        LedgerAccountEntity("4004", "سایر درآمدها و هدیه", "income"),
        LedgerAccountEntity("5001", "خوراک، رستوران و سوپرمارکت", "expense"),
        LedgerAccountEntity("5002", "حمل‌ونقل، سوخت و تاکسی", "expense"),
        LedgerAccountEntity("5003", "مسکن، اجاره و شارژ", "expense"),
        LedgerAccountEntity("5004", "قبوض، اینترنت و موبایل", "expense"),
        LedgerAccountEntity("5005", "سلامت، درمان و دارو", "expense"),
        LedgerAccountEntity("5006", "خرید، پوشاک و لوازم", "expense"),
        LedgerAccountEntity("5007", "تفریح، سفر و فرهنگ", "expense"),
        LedgerAccountEntity("5008", "کارمزد بانکی و مالیات", "expense")
    )

    /**
     * Validates all hard invariants (§6.3) and builds ready-to-persist Room entities.
     */
    fun validateAndBuild(proposed: ProposedDocument): LedgerValidationResult {
        if (proposed.lines.size < 2) {
            return LedgerValidationResult.Invalid("سند دوبل باید حداقل شامل ۲ ردیف (بدهکار و بستانکار) باشد.")
        }

        val firstCurrency = proposed.lines.first().currencyCode
        var sumDebit = 0L
        var sumCredit = 0L

        for ((index, line) in proposed.lines.withIndex()) {
            if (line.currencyCode != firstCurrency) {
                return LedgerValidationResult.Invalid("عدم تطابق ارز در ردیف ${index + 1} سند دوبل.")
            }
            if (line.debitMinor < 0L || line.creditMinor < 0L) {
                return LedgerValidationResult.Invalid("مبلغ بدهکار یا بستانکار منفی در ردیف ${index + 1} غیرمجاز است.")
            }
            if ((line.debitMinor == 0L && line.creditMinor == 0L) ||
                (line.debitMinor > 0L && line.creditMinor > 0L)
            ) {
                return LedgerValidationResult.Invalid("هر ردیف سند دوبل باید دقیقاً بدهکار یا بستانکار مثبت باشد (ردیف ${index + 1}).")
            }
            sumDebit += line.debitMinor
            sumCredit += line.creditMinor
        }

        if (sumDebit <= 0L || sumDebit != sumCredit) {
            return LedgerValidationResult.Invalid(
                "عدم توازن سند دوبل: جمع بدهکار ($sumDebit) با جمع بستانکار ($sumCredit) برابر نیست."
            )
        }

        val docEntity = DocumentEntity(
            id = proposed.id,
            workspaceId = proposed.workspaceId,
            docNo = proposed.docNo,
            docType = proposed.docType,
            dateLocal = proposed.dateLocal,
            memo = proposed.memo,
            status = "final",
            sourceTransactionId = proposed.sourceTransactionId,
            correctionOfDocId = proposed.correctionOfDocId
        )

        val entryEntities = proposed.lines.mapIndexed { idx, line ->
            JournalEntryEntity(
                id = UuidV7.generate(),
                documentId = docEntity.id,
                ledgerAccountCode = line.ledgerAccountCode,
                subAccountId = line.subAccountId,
                debitMinor = line.debitMinor,
                creditMinor = line.creditMinor,
                currencyCode = line.currencyCode,
                lineNo = idx + 1,
                memo = line.memo.ifBlank { proposed.memo }
            )
        }

        return LedgerValidationResult.Valid(
            document = docEntity,
            entries = entryEntities,
            totalDebitMinor = sumDebit,
            totalCreditMinor = sumCredit
        )
    }

    // ==================== §6.2 MAPPING OPERATIONS TO DOUBLE-ENTRY ====================

    /**
     * 1. Income (درآمد به حساب بانکی/نقدی):
     *    Debit 1001 (Account) / Credit 400x (Income Category)
     */
    fun buildIncomeDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        accountId: String,
        incomeLedgerCode: String,
        amountMinor: Long,
        dateLocal: String,
        memo: String,
        currencyCode: String = "IRR"
    ): ProposedDocument = ProposedDocument(
        workspaceId = workspaceId,
        docNo = docNo,
        docType = "tx",
        dateLocal = dateLocal,
        memo = memo,
        sourceTransactionId = transactionId,
        lines = listOf(
            ProposedJournalLine(
                ledgerAccountCode = CODE_CASH_AND_BANK,
                subAccountId = accountId,
                debitMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "واریز به حساب: $memo"
            ),
            ProposedJournalLine(
                ledgerAccountCode = incomeLedgerCode.ifBlank { CODE_DEFAULT_INCOME },
                creditMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "شناسایی درآمد: $memo"
            )
        )
    )

    /**
     * 2. Expense (هزینه از حساب بانکی/نقدی):
     *    Debit 500x (Expense Category) / Credit 1001 (Account)
     */
    fun buildExpenseDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        accountId: String,
        expenseLedgerCode: String,
        amountMinor: Long,
        dateLocal: String,
        memo: String,
        currencyCode: String = "IRR"
    ): ProposedDocument = ProposedDocument(
        workspaceId = workspaceId,
        docNo = docNo,
        docType = "tx",
        dateLocal = dateLocal,
        memo = memo,
        sourceTransactionId = transactionId,
        lines = listOf(
            ProposedJournalLine(
                ledgerAccountCode = expenseLedgerCode.ifBlank { CODE_DEFAULT_EXPENSE },
                debitMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "ثبت هزینه: $memo"
            ),
            ProposedJournalLine(
                ledgerAccountCode = CODE_CASH_AND_BANK,
                subAccountId = accountId,
                creditMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "برداشت از حساب: $memo"
            )
        )
    )

    /**
     * 3. Internal Transfer (انتقال بین حساب‌ها - §4.2 AC2 & §6.2):
     *    Debit 1001 (Destination Account) / Credit 1001 (Source Account)
     *    Never touches 400x (Income) or 500x (Expense)!
     */
    fun buildTransferDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        sourceAccountId: String,
        destinationAccountId: String,
        amountMinor: Long,
        dateLocal: String,
        memo: String,
        currencyCode: String = "IRR"
    ): ProposedDocument = ProposedDocument(
        workspaceId = workspaceId,
        docNo = docNo,
        docType = "tx",
        dateLocal = dateLocal,
        memo = memo,
        sourceTransactionId = transactionId,
        lines = listOf(
            ProposedJournalLine(
                ledgerAccountCode = CODE_CASH_AND_BANK,
                subAccountId = destinationAccountId,
                debitMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "انتقال ورودی به حساب مقصد"
            ),
            ProposedJournalLine(
                ledgerAccountCode = CODE_CASH_AND_BANK,
                subAccountId = sourceAccountId,
                creditMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "انتقال خروجی از حساب مبدأ"
            )
        )
    )

    /**
     * 4. Opening Balance (موجودی افتتاحیه - §6.2):
     *    Debit 1001 (Account) / Credit 3001 (Opening Equity)
     */
    fun buildOpeningBalanceDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        accountId: String,
        amountMinor: Long,
        dateLocal: String,
        accountName: String,
        currencyCode: String = "IRR"
    ): ProposedDocument = ProposedDocument(
        workspaceId = workspaceId,
        docNo = docNo,
        docType = "opening",
        dateLocal = dateLocal,
        memo = "موجودی افتتاحیه $accountName",
        sourceTransactionId = transactionId,
        lines = listOf(
            ProposedJournalLine(
                ledgerAccountCode = CODE_CASH_AND_BANK,
                subAccountId = accountId,
                debitMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "موجودی افتتاحیه $accountName"
            ),
            ProposedJournalLine(
                ledgerAccountCode = CODE_OPENING_EQUITY,
                creditMinor = amountMinor,
                currencyCode = currencyCode,
                memo = "سرمایه اولیه $accountName"
            )
        )
    )

    /**
     * 5. Reconciliation Adjustment (مغایرت‌گیری موجودی - §4.3 AC3):
     *    If delta > 0: Debit 1001 (Account) / Credit 3002 (Reconciliation Equity)
     *    If delta < 0: Debit 3002 (Reconciliation Equity) / Credit 1001 (Account)
     */
    fun buildReconciliationDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        accountId: String,
        deltaMinor: Long,
        dateLocal: String,
        accountName: String
    ): ProposedDocument {
        val absDelta = kotlin.math.abs(deltaMinor)
        val lines = if (deltaMinor > 0) {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = CODE_CASH_AND_BANK,
                    subAccountId = accountId,
                    debitMinor = absDelta,
                    memo = "افزایش بابت مغایرت‌گیری $accountName"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = CODE_RECONCILIATION_EQUITY,
                    creditMinor = absDelta,
                    memo = "تعدیل مثبت مغایرت‌گیری $accountName"
                )
            )
        } else {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = CODE_RECONCILIATION_EQUITY,
                    debitMinor = absDelta,
                    memo = "تعدیل منفی مغایرت‌گیری $accountName"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = CODE_CASH_AND_BANK,
                    subAccountId = accountId,
                    creditMinor = absDelta,
                    memo = "کاهش بابت مغایرت‌گیری $accountName"
                )
            )
        }
        return ProposedDocument(
            workspaceId = workspaceId,
            docNo = docNo,
            docType = "adjustment",
            dateLocal = dateLocal,
            memo = "سند تعدیل مغایرت‌گیری حساب $accountName",
            sourceTransactionId = transactionId,
            lines = lines
        )
    }

    /**
     * 6. Recording Receivable or Payable Debt (§4.5 AC2 & §6.2):
     *    Receivable (طلب از شخص): Debit 1101-Contact / Credit 3001 (or 4002)
     *    Payable (بدهی به شخص): Debit 3001 (or 5001) / Credit 2101-Contact
     */
    fun buildDebtCreationDocument(
        workspaceId: String,
        docNo: Int,
        contactId: String,
        kind: String, // "receivable" | "payable"
        amountMinor: Long,
        dateLocal: String,
        title: String
    ): ProposedDocument {
        val lines = if (kind == "receivable") {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = CODE_ACCOUNTS_RECEIVABLE,
                    subAccountId = contactId,
                    debitMinor = amountMinor,
                    memo = "ثبت طلب: $title"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = "4002",
                    creditMinor = amountMinor,
                    memo = "طرف حساب طلب: $title"
                )
            )
        } else {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = "5006",
                    debitMinor = amountMinor,
                    memo = "طرف حساب بدهی: $title"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = CODE_ACCOUNTS_PAYABLE,
                    subAccountId = contactId,
                    creditMinor = amountMinor,
                    memo = "ثبت بدهی: $title"
                )
            )
        }
        return ProposedDocument(
            workspaceId = workspaceId,
            docNo = docNo,
            docType = "debt",
            dateLocal = dateLocal,
            memo = title,
            lines = lines
        )
    }

    /**
     * 7. Debt Settlement (§4.5 AC3 & §6.2):
     *    Settling Receivable (دریافت طلب به حساب بانکی/نقدی):
     *      Debit 1001 (Account) / Credit 1101 (Contact)
     *    Settling Payable (پرداخت بدهی از حساب بانکی/نقدی):
     *      Debit 2101 (Contact) / Credit 1001 (Account)
     */
    fun buildDebtSettlementDocument(
        workspaceId: String,
        docNo: Int,
        transactionId: String,
        contactId: String,
        accountId: String,
        debtKind: String, // "receivable" | "payable"
        amountMinor: Long,
        dateLocal: String,
        memo: String
    ): ProposedDocument {
        val lines = if (debtKind == "receivable") {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = CODE_CASH_AND_BANK,
                    subAccountId = accountId,
                    debitMinor = amountMinor,
                    memo = "وصول طلب به حساب: $memo"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = CODE_ACCOUNTS_RECEIVABLE,
                    subAccountId = contactId,
                    creditMinor = amountMinor,
                    memo = "تسویه طلب شخص: $memo"
                )
            )
        } else {
            listOf(
                ProposedJournalLine(
                    ledgerAccountCode = CODE_ACCOUNTS_PAYABLE,
                    subAccountId = contactId,
                    debitMinor = amountMinor,
                    memo = "تسویه بدهی شخص: $memo"
                ),
                ProposedJournalLine(
                    ledgerAccountCode = CODE_CASH_AND_BANK,
                    subAccountId = accountId,
                    creditMinor = amountMinor,
                    memo = "پرداخت بدهی از حساب: $memo"
                )
            )
        }
        return ProposedDocument(
            workspaceId = workspaceId,
            docNo = docNo,
            docType = "settlement",
            dateLocal = dateLocal,
            memo = memo,
            sourceTransactionId = transactionId,
            lines = lines
        )
    }

    /**
     * 8. Reversing / Correction Document (§6.3 Invariant #2):
     *    Creates an exact mirror reversing entry for a finalized document so audit trail is preserved.
     */
    fun buildReversingDocument(
        workspaceId: String,
        newDocNo: Int,
        originalDocId: String,
        originalEntries: List<JournalEntryEntity>,
        dateLocal: String,
        reason: String
    ): ProposedDocument {
        val reversedLines = originalEntries.map { entry ->
            ProposedJournalLine(
                ledgerAccountCode = entry.ledgerAccountCode,
                subAccountId = entry.subAccountId,
                debitMinor = entry.creditMinor,
                creditMinor = entry.debitMinor,
                currencyCode = entry.currencyCode,
                memo = "سند اصلاحی/برگشتی: $reason"
            )
        }
        return ProposedDocument(
            workspaceId = workspaceId,
            docNo = newDocNo,
            docType = "correction",
            dateLocal = dateLocal,
            memo = "سند اصلاحی/ابطال: $reason",
            correctionOfDocId = originalDocId,
            lines = reversedLines
        )
    }
}
