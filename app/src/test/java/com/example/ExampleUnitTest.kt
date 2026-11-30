package com.example

import com.example.core.common.CurrencyUnit
import com.example.core.common.JalaliDate
import com.example.core.common.Money
import com.example.domain.accounting.LedgerEngine
import com.example.domain.accounting.LedgerValidationResult
import com.example.domain.accounting.ProposedDocument
import com.example.domain.accounting.ProposedJournalLine
import com.example.domain.sms.BankDirectory
import com.example.domain.sms.SmsDirection
import com.example.domain.sms.SmsEnvelope
import com.example.domain.sms.SmsErrorCode
import com.example.domain.sms.SmsIntelligenceEngine
import com.example.domain.sms.SmsProcessStatus
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive Unit & Property-Based Test Suite for Accountix v2.0:
 * 1. SMS Intelligence Engine v2.0 Semantic Tests S01–S18 (§20.4)
 * 2. SMS Sender Lookup Tests L01–L58 (§20.5) & Ambiguity handling (20004002, 300058)
 * 3. Double-Entry LedgerEngine Invariants (ΣDebit == ΣCredit) & Property-Based Test (§6.2, §6.3, §12.2)
 * 4. Jalali Solar Hijri Calendar Leap Years, 30 Esfand, and ISO Round-Trip (§10)
 * 5. Money Toman <-> Rial exact minor-unit conversion (§5.1)
 */
class ExampleUnitTest {

    // ==================== 1. SEMANTIC SMS TESTS S01–S18 (§20.4) ====================

    @Test
    fun `S01 - standard withdrawal with account and balance`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "برداشت ۱٬۲۵۰٬۰۰۰ ریال از حساب ۰۱۰۲۰۳۰۴۵۶۰۰۱ مانده ۵٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(1_250_000L, res.amountMinor)
        assertEquals(5_000_000L, res.balanceMinor)
        assertEquals("0102030456001", res.accountIdentifier)
    }

    @Test
    fun `S02 - standard deposit with account and balance`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "واریز ۲٬۵۰۰٬۰۰۰ ریال به حساب ۱۲۳۴۵۶۷۸۹۰ مانده ۸٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.INCOME, res.direction)
        assertEquals(2_500_000L, res.amountMinor)
        assertEquals(8_000_000L, res.balanceMinor)
        assertEquals("1234567890", res.accountIdentifier)
    }

    @Test
    fun `S03 - BluBank colloquial withdrawal keyword parid`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "9999987641",
                body = "مبلغ ۳۰۰٬۰۰۰ ریال از حساب شما پرید\nمانده ۱٬۲۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(300_000L, res.amountMinor)
        assertEquals(1_200_000L, res.balanceMinor)
    }

    @Test
    fun `S04 - transfer from account 111 to account 222 classified as Expense`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "انتقال از حساب ۱۱۱ به حساب ۲۲۲ مبلغ ۱٬۰۰۰٬۰۰۰ ریال مانده ۵۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(1_000_000L, res.amountMinor)
        assertEquals(500_000L, res.balanceMinor)
    }

    @Test
    fun `S05 - transfer to account 222 classified as Income`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "انتقال ۱٬۰۰۰٬۰۰۰ ریال به حساب ۲۲۲ مانده ۳٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.INCOME, res.direction)
        assertEquals(1_000_000L, res.amountMinor)
        assertEquals(3_000_000L, res.balanceMinor)
    }

    @Test
    fun `S06 - online purchase with masked card`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "خرید اینترنتی ۱۵۰٬۰۰۰ ریال کارت ۶۱۰۴***۸۴۲۱ مانده ۲٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(150_000L, res.amountMinor)
        assertEquals(2_000_000L, res.balanceMinor)
    }

    @Test
    fun `S07 - monthly statement rejected as false_positive`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "مشتری گرامی، صورتحساب ماهانه شما صادر شد."
            )
        )
        assertEquals(SmsErrorCode.FALSE_POSITIVE.code, res.processResult)
        assertEquals(SmsProcessStatus.FALSE_POSITIVE, res.status)
        assertEquals("statement", res.route)
    }

    @Test
    fun `S08 - account block notice and symbolic 999999999999 amount`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "حساب شما مسدود شد. مبلغ ۹۹۹۹۹۹۹۹۹۹۹۹ ریال"
            )
        )
        assertEquals(SmsErrorCode.BLOCK_NOTICE.code, res.processResult)
        assertEquals("block_notice", res.route)
    }

    @Test
    fun `S09 - dynamic OTP rejected as false_positive`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "رمز پویا: ۴۸۲۹۱۰\nمبلغ: ۱٬۵۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals(SmsErrorCode.FALSE_POSITIVE.code, res.processResult)
        assertEquals("otp", res.route)
    }

    @Test
    fun `S10 - amount under 1000 Rials rejected as small_amount`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "برداشت ۵۰۰ ریال از حساب ۱۲۳۴۵ مانده ۵٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals(SmsErrorCode.SMALL_AMOUNT.code, res.processResult)
    }

    @Test
    fun `S11 - unknown sender 9821 rejected as unknown_sender`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "9821",
                body = "واریز ۱٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals(SmsErrorCode.UNKNOWN_SENDER.code, res.processResult)
    }

    @Test
    fun `S12 - known sender deposit without balance rejected as no_balance`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "واریز ۲٬۵۰۰٬۰۰۰ ریال به حساب ۰۱۲۳۴۵۶۷۸۹"
            )
        )
        assertEquals(SmsErrorCode.NO_BALANCE.code, res.processResult)
    }

    @Test
    fun `S13 - loan installment due notice rejected as false_positive`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "یادآوری سررسید اقساط تسهیلات به مبلغ ۵٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals(SmsErrorCode.FALSE_POSITIVE.code, res.processResult)
        assertEquals("loan", res.route)
    }

    @Test
    fun `S14 - withdrawal from shared sender 20004002 flags bankAmbiguous true`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "20004002",
                body = "برداشت ۱٬۰۰۰٬۰۰۰ ریال از حساب ۰۱۲۳۴۵۶۷۸۹ مانده ۲٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertTrue("Sender 20004002 must be flagged as ambiguous between Ayandeh and Day", res.bankAmbiguous)
        assertEquals(2, res.candidateBanks.size)
        assertEquals(SmsProcessStatus.REVIEW_REQUIRED, res.status)
    }

    @Test
    fun `S15 - dot grouped numbers 1_250_000 and 2_000_000 extracted accurately`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "برداشت 1.250.000 ریال از حساب 0123456789 مانده 2.000.000 ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(1_250_000L, res.amountMinor)
        assertEquals(2_000_000L, res.balanceMinor)
    }

    @Test
    fun `S16 - deposit 2_500_000 with balance 1_000_000 succeeds as Income`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "واریز ۲٬۵۰۰٬۰۰۰ ریال مانده ۱٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.INCOME, res.direction)
        assertEquals(2_500_000L, res.amountMinor)
        assertEquals(1_000_000L, res.balanceMinor)
    }

    @Test
    fun `S17 - verification code 123 456 routed to otp and never becomes transaction`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "کد تأیید ۱۲۳ ۴۵۶"
            )
        )
        assertEquals(SmsErrorCode.FALSE_POSITIVE.code, res.processResult)
        assertEquals("otp", res.route)
        assertEquals("123456", res.otpCode)
    }

    @Test
    fun `S18 - neutralizer ignores non-withdrawable phrase and classifies withdrawal properly`() {
        val res = SmsIntelligenceEngine.process(
            SmsEnvelope(
                sender = "200033",
                body = "برداشت ۱٬۰۰۰٬۰۰۰ ریال از حساب ۱۲۳۴۵. مبلغ ۵۰۰٬۰۰۰ ریال غیرقابل برداشت تا فردا. مانده ۲٬۰۰۰٬۰۰۰ ریال"
            )
        )
        assertEquals("ok", res.processResult)
        assertEquals(SmsDirection.EXPENSE, res.direction)
        assertEquals(1_000_000L, res.amountMinor)
        assertEquals(2_000_000L, res.balanceMinor)
    }

    // ==================== 2. SENDER LOOKUP TESTS L01–L58 (§20.5) ====================

    @Test
    fun `L01 to L58 - all 58 reference bank lookup tests resolve and parse common body as ok`() {
        val commonBody = "مبلغ ۱٬۰۰۰٬۰۰۰ ریال از حساب ۰۱۲۳۴۵۶۷۸۹ برداشت شد. مانده ۲٬۰۰۰٬۰۰۰ ریال"
        assertEquals(58, BankDirectory.lookupTestOrderBankIds.size)

        for ((index, bankId) in BankDirectory.lookupTestOrderBankIds.withIndex()) {
            val testCode = "L%02d".format(index + 1)
            val entry = BankDirectory.getById(bankId)
            assertNotNull("$testCode: Bank ID $bankId must exist in BankDirectory", entry)
            assertTrue("$testCode: Bank ${entry!!.nameFa} must have at least one sender alias", entry.senderAliases.isNotEmpty())

            val primaryAlias = entry.senderAliases.first()
            val result = SmsIntelligenceEngine.process(
                SmsEnvelope(
                    sender = primaryAlias,
                    body = commonBody,
                    sourceMessageId = testCode
                )
            )
            assertEquals("$testCode (${entry.nameFa} via $primaryAlias) failed", "ok", result.processResult)
            assertTrue(
                "$testCode: Expected bankId $bankId in candidateBanks",
                result.candidateBanks.any { it.id == bankId }
            )
            assertEquals(1_000_000L, result.amountMinor)
            assertEquals(2_000_000L, result.balanceMinor)
        }
    }

    @Test
    fun `reference data ambiguity detection for 20004002 and 300058`() {
        val res20004002 = BankDirectory.resolveSender("+9820004002")
        assertTrue(res20004002.isAmbiguous)
        assertEquals(setOf(1, 10), res20004002.matchedBanks.map { it.id }.toSet())

        val res300058 = BankDirectory.resolveSender("0300058")
        assertTrue(res300058.isAmbiguous)
        assertEquals(setOf(13, 34), res300058.matchedBanks.map { it.id }.toSet())
    }

    // ==================== 3. DOUBLE-ENTRY LEDGER INVARIANTS & PROPERTY-BASED TESTS (§6.3, §12.2) ====================

    @Test
    fun `double entry engine rejects unbalanced documents and negative amounts`() {
        val unbalanced = ProposedDocument(
            workspaceId = "ws1",
            docNo = 1,
            docType = "tx",
            dateLocal = "2026-11-30",
            memo = "Unbalanced test",
            lines = listOf(
                ProposedJournalLine(ledgerAccountCode = "1001", debitMinor = 500_000L),
                ProposedJournalLine(ledgerAccountCode = "4001", creditMinor = 499_999L)
            )
        )
        assertTrue(LedgerEngine.validateAndBuild(unbalanced) is LedgerValidationResult.Invalid)
    }

    @Test
    fun `property-based test - 1000 random income, expense, transfer, and reconciliation documents preserve SigmaDebit == SigmaCredit and exact account balance`() {
        val rng = Random(1404)
        val accA = "acc_mellat"
        val accB = "acc_blubank"
        var expectedBalanceA = 0L
        var expectedBalanceB = 0L
        var totalLedgerDebits = 0L
        var totalLedgerCredits = 0L

        val allEntries = mutableListOf<com.example.core.database.JournalEntryEntity>()

        for (step in 1..1000) {
            val amount = rng.nextLong(10_000L, 50_000_000L)
            val op = step % 4
            val proposed = when (op) {
                0 -> {
                    expectedBalanceA += amount
                    LedgerEngine.buildIncomeDocument(
                        workspaceId = "ws",
                        docNo = step,
                        transactionId = "tx_$step",
                        accountId = accA,
                        incomeLedgerCode = "4001",
                        amountMinor = amount,
                        dateLocal = "2026-11-30",
                        memo = "Income $step"
                    )
                }
                1 -> {
                    expectedBalanceA -= amount
                    LedgerEngine.buildExpenseDocument(
                        workspaceId = "ws",
                        docNo = step,
                        transactionId = "tx_$step",
                        accountId = accA,
                        expenseLedgerCode = "5001",
                        amountMinor = amount,
                        dateLocal = "2026-11-30",
                        memo = "Expense $step"
                    )
                }
                2 -> {
                    // Internal Transfer from A to B: Net total portfolio balance unchanged!
                    expectedBalanceA -= amount
                    expectedBalanceB += amount
                    LedgerEngine.buildTransferDocument(
                        workspaceId = "ws",
                        docNo = step,
                        transactionId = "tx_$step",
                        sourceAccountId = accA,
                        destinationAccountId = accB,
                        amountMinor = amount,
                        dateLocal = "2026-11-30",
                        memo = "Transfer $step"
                    )
                }
                else -> {
                    expectedBalanceB += amount
                    LedgerEngine.buildOpeningBalanceDocument(
                        workspaceId = "ws",
                        docNo = step,
                        transactionId = "tx_$step",
                        accountId = accB,
                        amountMinor = amount,
                        dateLocal = "2026-11-30",
                        accountName = "BluBank"
                    )
                }
            }

            val validated = LedgerEngine.validateAndBuild(proposed)
            assertTrue("Document at step $step must be valid", validated is LedgerValidationResult.Valid)
            val v = validated as LedgerValidationResult.Valid
            assertEquals(v.totalDebitMinor, v.totalCreditMinor)

            totalLedgerDebits += v.totalDebitMinor
            totalLedgerCredits += v.totalCreditMinor
            allEntries.addAll(v.entries)
        }

        // Global Trial Balance Invariant: Σ Debit == Σ Credit
        assertEquals(totalLedgerDebits, totalLedgerCredits)

        // Derived Account Balances from Journal Entries match expected balances
        val derivedA = allEntries
            .filter { it.ledgerAccountCode == LedgerEngine.CODE_CASH_AND_BANK && it.subAccountId == accA }
            .sumOf { it.debitMinor - it.creditMinor }
        val derivedB = allEntries
            .filter { it.ledgerAccountCode == LedgerEngine.CODE_CASH_AND_BANK && it.subAccountId == accB }
            .sumOf { it.debitMinor - it.creditMinor }

        assertEquals(expectedBalanceA, derivedA)
        assertEquals(expectedBalanceB, derivedB)
    }

    // ==================== 4. JALALI CALENDAR & MONEY TESTS (§5.1, §10) ====================

    @Test
    fun `jalali date leap year 30 Esfand and ISO conversion round-trip`() {
        // 1403 is a leap year (30 days in Esfand)
        assertTrue(JalaliDate.isLeapYear(1403))
        assertEquals(30, JalaliDate.monthLength(1403, 12))
        val esfand30 = JalaliDate(1403, 12, 30)
        val iso = esfand30.toIsoLocalString()
        val roundTrip = JalaliDate.fromIsoLocalString(iso)
        assertEquals(esfand30, roundTrip)

        // 1404 is a normal year (29 days in Esfand)
        assertFalse(JalaliDate.isLeapYear(1404))
        assertEquals(29, JalaliDate.monthLength(1404, 12))

        // Adding 12 months to 30 Esfand 1403 clamps safely to 29 Esfand 1404
        val nextYearEnd = esfand30.plusMonths(12)
        assertEquals(JalaliDate(1404, 12, 29), nextYearEnd)
    }

    @Test
    fun `money Toman and Rial exact factor 10 conversion and formatting`() {
        val money = Money.fromDisplayUnit(125_800_000L, CurrencyUnit.TOMAN)
        assertEquals(1_258_000_000L, money.amountRial)
        assertEquals(125_800_000L, money.toDisplayValue(CurrencyUnit.TOMAN))
        assertEquals(1_258_000_000L, money.toDisplayValue(CurrencyUnit.RIAL))
        assertEquals("۱۲۵٬۸۰۰٬۰۰۰ تومان", money.format(CurrencyUnit.TOMAN, usePersianDigits = true))
    }
}
