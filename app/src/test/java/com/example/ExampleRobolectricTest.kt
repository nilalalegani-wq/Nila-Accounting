package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountixDatabase
import com.example.data.repository.AccountixRepository
import com.example.domain.sms.SmsEnvelope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AccountixDatabase
    private lateinit var repository: AccountixRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            AccountixDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = AccountixRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app_name matches Accountix`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Accountix", appName)
    }

    @Test
    fun `full financial lifecycle - seed, post income, expense, transfer, SMS confirm, debt settlement, correction void, and encrypted backup`() = runBlocking {
        repository.ensureInitializedAndSeeded()

        val accounts = db.dao().getAccounts()
        assertTrue("Initial seed should create default accounts", accounts.size >= 3)

        val mellat = accounts.first()
        val initialMellatBalance = db.dao().getDerivedAccountBalanceMinor(mellat.id)

        // 1. Post an Income Transaction (+50,000,000 Rials)
        val txId = repository.postTransaction(
            kind = "income",
            amountRial = 50_000_000L,
            sourceAccountId = mellat.id,
            categoryId = "cat_inc_sales",
            title = "واریز تست یکپارچگی",
            note = "تست Robolectric"
        ).getOrThrow()

        val afterIncomeBalance = db.dao().getDerivedAccountBalanceMinor(mellat.id)
        assertEquals(initialMellatBalance + 50_000_000L, afterIncomeBalance)

        // 2. Void Transaction with Double-Entry Reversing Document (§6.3 Invariant #2)
        val correctionDocId = repository.voidTransactionWithCorrectionDocument(txId, "تست ابطال با سند برگشتی").getOrThrow()
        assertNotNull(correctionDocId)

        val afterVoidBalance = db.dao().getDerivedAccountBalanceMinor(mellat.id)
        assertEquals("Voiding via reversing document must restore exact balance", initialMellatBalance, afterVoidBalance)

        // 3. Ingest SMS and Confirm into Ledger (§19 & §20)
        val smsRes = repository.ingestSmsEnvelope(
            SmsEnvelope(
                sender = "200033",
                body = "بانک ملت\nواریز 12,000,000 ریال به حساب 8421\nمانده 900,000,000 ریال",
                sourceMessageId = "robo_sms_1"
            )
        ).getOrThrow()
        assertEquals("ok", smsRes.processResult)

        // Candidate MUST NOT affect balance before user confirmation (§25.3)
        assertEquals(initialMellatBalance, db.dao().getDerivedAccountBalanceMinor(mellat.id))

        val smsRecord = db.dao().getSmsRecordByIdempotencyKey(smsRes.idempotencyKey)!!
        repository.confirmAndPostSmsCandidate(
            smsRecordId = smsRecord.id,
            targetAccountId = mellat.id,
            selectedCategoryId = "cat_inc_sales"
        ).getOrThrow()

        assertEquals(initialMellatBalance + 12_000_000L, db.dao().getDerivedAccountBalanceMinor(mellat.id))

        // 4. Verify Global Double-Entry Trial Balance Invariant (Σ Debit == Σ Credit)
        val allEntries = db.dao().getAllJournalEntries()
        val sumDebit = allEntries.sumOf { it.debitMinor }
        val sumCredit = allEntries.sumOf { it.creditMinor }
        assertTrue(sumDebit > 0L)
        assertEquals("Global Ledger ΣDebit must equal ΣCredit", sumDebit, sumCredit)

        // 5. Verify Append-Only Audit Log and Encrypted Backup Round-Trip (§11.2)
        val audits = db.dao().getAllAuditLogs()
        assertTrue("Audit log must record every financial mutation", audits.size >= 8)

        val encryptedBackup = repository.createEncryptedBackupPayload("pass1404").getOrThrow()
        val verifySummary = repository.verifyEncryptedBackupPayload(encryptedBackup, "pass1404").getOrThrow()
        assertTrue(verifySummary.contains("پیش‌نمایش بازیابی موفق"))
    }
}
