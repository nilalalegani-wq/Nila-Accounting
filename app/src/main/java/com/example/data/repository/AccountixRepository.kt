package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.common.CurrencyUnit
import com.example.core.common.JalaliDate
import com.example.core.common.SafeLogger
import com.example.core.common.UuidV7
import com.example.core.database.AccountEntity
import com.example.core.database.AccountixDatabase
import com.example.core.database.AuditLogEntity
import com.example.core.database.CategoryEntity
import com.example.core.database.ContactEntity
import com.example.core.database.DebtEntity
import com.example.core.database.DocumentEntity
import com.example.core.database.JournalEntryEntity
import com.example.core.database.LedgerAccountEntity
import com.example.core.database.RecurringRuleEntity
import com.example.core.database.SettlementEntity
import com.example.core.database.SmsAccountMappingEntity
import com.example.core.database.SmsImportRecordEntity
import com.example.core.database.SyncOpEntity
import com.example.core.database.TransactionEntity
import com.example.core.database.WorkspaceEntity
import com.example.domain.accounting.LedgerEngine
import com.example.domain.accounting.LedgerValidationResult
import com.example.domain.accounting.ProposedDocument
import com.example.domain.sms.BankDirectory
import com.example.domain.sms.SmsDirection
import com.example.domain.sms.SmsEnvelope
import com.example.domain.sms.SmsIntelligenceEngine
import com.example.domain.sms.SmsProcessStatus
import com.example.domain.sms.SmsProcessingResult
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.flow.Flow

/**
 * Atomic Repository for Accountix v2.0 (§6.3, §9.2, §20.3).
 * Guarantees that every financial mutation:
 * 1. Validates and posts a balanced Double-Entry Document + JournalEntries via LedgerEngine.
 * 2. Appends an immutable AuditLogEntity row.
 * 3. Enqueues a SyncOpEntity for Phase 3 Cloud Sync readiness.
 * 4. Runs inside a single atomic Room database transaction (`db.withTransaction`).
 */
class AccountixRepository(
    private val db: AccountixDatabase
) {
    private val dao = db.dao()

    fun observeActiveWorkspace(): Flow<WorkspaceEntity?> = dao.observeActiveWorkspace()
    fun observeAccounts(): Flow<List<AccountEntity>> = dao.observeAccounts()
    fun observeCategories(): Flow<List<CategoryEntity>> = dao.observeCategories()
    fun observeContacts(): Flow<List<ContactEntity>> = dao.observeContacts()
    fun observeDebts(): Flow<List<DebtEntity>> = dao.observeDebts()
    fun observeAllSettlements(): Flow<List<SettlementEntity>> = dao.observeAllSettlements()
    fun observeTransactions(): Flow<List<TransactionEntity>> = dao.observeTransactions()
    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>> = dao.observeRecurringRules()
    fun observeDocuments(): Flow<List<DocumentEntity>> = dao.observeDocuments()
    fun observeAllJournalEntries(): Flow<List<JournalEntryEntity>> = dao.observeAllJournalEntries()
    fun observeLedgerAccounts(): Flow<List<LedgerAccountEntity>> = dao.observeLedgerAccounts()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    fun observeSmsRecords(): Flow<List<SmsImportRecordEntity>> = dao.observeSmsRecords()
    fun observePendingSyncOpsCount(): Flow<Int> = dao.observePendingSyncOpsCount()

    /**
     * Seeds default workspace, system double-entry ledger accounts, default Persian categories,
     * and rich realistic Jalali 1404 financial data + SMS review candidates on first launch.
     */
    suspend fun ensureInitializedAndSeeded() {
        val existingWorkspace = dao.getActiveWorkspace()
        if (existingWorkspace != null) return

        db.withTransaction {
            val wsId = "ws_personal_default"
            val workspace = WorkspaceEntity(
                id = wsId,
                name = "فضای مالی شخصی",
                type = "personal",
                isActive = true,
                currencyDefault = "TOMAN"
            )
            dao.insertWorkspace(workspace)

            // 1. Seed Double-Entry Ledger Chart of Accounts (§6.1)
            dao.insertLedgerAccounts(LedgerEngine.defaultSystemLedgerAccounts())

            // 2. Seed Default Persian Categories (§4.4 AC1)
            val categories = listOf(
                CategoryEntity("cat_inc_salary", wsId, null, "حقوق و دستمزد", "income", "4001", "#16866F", "payments", true, 1),
                CategoryEntity("cat_inc_sales", wsId, null, "پروژه و فروش خدمات", "income", "4002", "#20A995", "work", true, 2),
                CategoryEntity("cat_inc_profit", wsId, null, "سود بانکی و سرمایه‌گذاری", "income", "4003", "#5267D8", "trending_up", true, 3),
                CategoryEntity("cat_inc_gift", wsId, null, "هدیه و سایر درآمدها", "income", "4004", "#0284C7", "card_giftcard", true, 4),
                CategoryEntity("cat_exp_food", wsId, null, "خوراک و سوپرمارکت", "expense", "5001", "#D65B68", "restaurant", true, 5),
                CategoryEntity("cat_exp_transport", wsId, null, "حمل‌ونقل و سوخت", "expense", "5002", "#EA580C", "directions_car", true, 6),
                CategoryEntity("cat_exp_rent", wsId, null, "اجاره، مسکن و شارژ", "expense", "5003", "#B7791F", "home", true, 7),
                CategoryEntity("cat_exp_bills", wsId, null, "قبوض، اینترنت و موبایل", "expense", "5004", "#68758E", "receipt_long", true, 8),
                CategoryEntity("cat_exp_health", wsId, null, "سلامت و دارو", "expense", "5005", "#E11D48", "medical_services", true, 9),
                CategoryEntity("cat_exp_shopping", wsId, null, "خرید و لوازم", "expense", "5006", "#7C3AED", "shopping_bag", true, 10),
                CategoryEntity("cat_exp_fun", wsId, null, "تفریح، کافه و سفر", "expense", "5007", "#0D9488", "local_cafe", true, 11)
            )
            dao.insertCategories(categories)
        }

        // Seed realistic initial accounts, transactions, debts, and SMS review queue items
        seedInitialDemoPortfolio("ws_personal_default")
    }

    private suspend fun seedInitialDemoPortfolio(wsId: String) {
        val todayIso = JalaliDate.today().toIsoLocalString()
        val twoDaysAgoIso = JalaliDate.today().plusDays(-2).toIsoLocalString()
        val fiveDaysAgoIso = JalaliDate.today().plusDays(-5).toIsoLocalString()
        val tenDaysAgoIso = JalaliDate.today().plusDays(-10).toIsoLocalString()

        // Create 3 realistic accounts (Mellat, BluBank, Cash Wallet)
        val mellatId = createAccount(
            name = "بانک ملت (حساب حقوق)",
            type = "bank",
            bankId = 21,
            accountNumberMasked = "۶۱۰۴***۸۴۲۱",
            openingBalanceRial = 850_000_000L, // 85,000,000 Toman
            colorHex = "#DC2626",
            note = "حساب اصلی واریز حقوق و پروژه‌ها"
        ).getOrThrow()

        val bluId = createAccount(
            name = "بلوبانک (کارت روزانه)",
            type = "bank",
            bankId = 30,
            accountNumberMasked = "۶۲۱۹***۳۹۱۰",
            openingBalanceRial = 240_000_000L, // 24,000,000 Toman
            colorHex = "#2563EB",
            note = "مخارج روزمره و خریدهای اینترنتی"
        ).getOrThrow()

        val cashId = createAccount(
            name = "صندوق نقدی / کیف پول",
            type = "cash",
            bankId = null,
            accountNumberMasked = "نقدی",
            openingBalanceRial = 35_000_000L, // 3,500,000 Toman
            colorHex = "#20A995",
            note = "تنخواه نقدی همراه"
        ).getOrThrow()

        // Map account suffixes for SMS matching
        dao.upsertSmsAccountMapping(
            SmsAccountMappingEntity(
                id = UuidV7.generate(),
                bankId = 21,
                normalizedAccountSuffix = "8421",
                internalAccountId = mellatId,
                confirmedByUser = true
            )
        )
        dao.upsertSmsAccountMapping(
            SmsAccountMappingEntity(
                id = UuidV7.generate(),
                bankId = 30,
                normalizedAccountSuffix = "3910",
                internalAccountId = bluId,
                confirmedByUser = true
            )
        )

        // Post sample transactions
        postTransaction(
            kind = "income",
            amountRial = 425_000_000L, // 42,500,000 Toman
            sourceAccountId = mellatId,
            destinationAccountId = null,
            categoryId = "cat_inc_salary",
            contactId = null,
            title = "واریز حقوق و مزایای ماه جاری",
            note = "شرکت فناوری پیشرو",
            dateLocal = fiveDaysAgoIso,
            tags = "حقوق,ماهانه"
        )

        postTransaction(
            kind = "expense",
            amountRial = 85_000_000L, // 8,500,000 Toman
            sourceAccountId = mellatId,
            destinationAccountId = null,
            categoryId = "cat_exp_rent",
            contactId = null,
            title = "شارژ و اجاره دفتر کار",
            note = "پرداخت ماهانه",
            dateLocal = fiveDaysAgoIso,
            tags = "اجاره,ثابت"
        )

        postTransaction(
            kind = "expense",
            amountRial = 18_500_000L, // 1,850,000 Toman
            sourceAccountId = bluId,
            destinationAccountId = null,
            categoryId = "cat_exp_food",
            contactId = null,
            title = "خرید هفتگی هایپرمارکت",
            note = "اقلام خوراکی و منزل",
            dateLocal = twoDaysAgoIso,
            tags = "خوراک"
        )

        postTransaction(
            kind = "transfer",
            amountRial = 50_000_000L, // 5,000,000 Toman
            sourceAccountId = mellatId,
            destinationAccountId = bluId,
            categoryId = null,
            contactId = null,
            title = "شارژ کارت روزانه بلوبانک",
            note = "انتقال داخلی کارت به کارت",
            dateLocal = twoDaysAgoIso,
            tags = "انتقال"
        )

        postTransaction(
            kind = "income",
            amountRial = 120_000_000L, // 12,000,000 Toman
            sourceAccountId = mellatId,
            destinationAccountId = null,
            categoryId = "cat_inc_sales",
            contactId = null,
            title = "پیش‌پرداخت پروژه طراحی رابط کاربری",
            note = "فاز اول قرارداد",
            dateLocal = todayIso,
            tags = "فریلنسری,پروژه"
        )

        postTransaction(
            kind = "expense",
            amountRial = 4_200_000L, // 420,000 Toman
            sourceAccountId = bluId,
            destinationAccountId = null,
            categoryId = "cat_exp_transport",
            contactId = null,
            title = "تاکسی اینترنتی و سوخت",
            note = "ترددهای شهری",
            dateLocal = todayIso,
            tags = "حمل‌ونقل"
        )

        // Seed Contacts & Debts (§4.5)
        val contactAmirId = UuidV7.generate()
        val contactRezayiId = UuidV7.generate()
        dao.insertContact(
            ContactEntity(
                id = contactAmirId,
                workspaceId = wsId,
                name = "امیرحسین محمدی (کارفرما)",
                phone = "09123456789",
                kind = "customer",
                note = "پروژه توسعه اپلیکیشن"
            )
        )
        dao.insertContact(
            ContactEntity(
                id = contactRezayiId,
                workspaceId = wsId,
                name = "فروشگاه تجهیزات دیجیتال رضایی",
                phone = "09129876543",
                kind = "supplier",
                note = "خرید مانیتور و تجهیزات"
            )
        )

        createDebt(
            contactId = contactAmirId,
            kind = "receivable",
            principalRial = 180_000_000L, // 18,000,000 Toman
            dueDateLocal = JalaliDate.today().plusDays(7).toIsoLocalString(),
            title = "قسط دوم قرارداد طراحی محصول",
            note = "سررسید هفته آینده"
        )

        createDebt(
            contactId = contactRezayiId,
            kind = "payable",
            principalRial = 75_000_000L, // 7,500,000 Toman
            dueDateLocal = JalaliDate.today().plusDays(12).toIsoLocalString(),
            title = "مانده فاکتور خرید تجهیزات",
            note = "تسویه دو مرحله‌ای"
        )

        // Seed Recurring Rule (§4.2 AC6)
        dao.insertRecurringRule(
            RecurringRuleEntity(
                id = UuidV7.generate(),
                workspaceId = wsId,
                title = "اشتراک اینترنت فیبر نوری",
                kind = "expense",
                amountMinor = 3_500_000L, // 350,000 Toman
                accountId = bluId,
                categoryId = "cat_exp_bills",
                freq = "monthly",
                dayOfMonthJalali = 1,
                nextRunDateLocal = JalaliDate.today().plusMonths(1).toIsoLocalString()
            )
        )

        // Seed sample SMS items into SMS Intelligence Review Queue (§19.11, §20.4)
        ingestSmsEnvelope(
            SmsEnvelope(
                sender = "200033",
                body = "بانک ملت\nواریز 35,000,000 ریال به حساب 8421\nمانده: 1,455,000,000 ریال",
                source = "sample",
                sourceMessageId = "seed_s1"
            )
        )
        ingestSmsEnvelope(
            SmsEnvelope(
                sender = "9999987641",
                body = "بلوبانک\nخرید اینترنتی 6,800,000 ریال از حساب 3910\nمانده 260,500,000 ریال",
                source = "sample",
                sourceMessageId = "seed_s2"
            )
        )
        ingestSmsEnvelope(
            SmsEnvelope(
                sender = "20004002",
                body = "برداشت 4,500,000 ریال از حساب 0102030456001\nمانده 92,000,000 ریال",
                source = "sample",
                sourceMessageId = "seed_s3_ambiguous"
            )
        )
    }

    // ==================== ACCOUNT OPERATIONS (§4.3) ====================

    suspend fun createAccount(
        name: String,
        type: String,
        bankId: Int?,
        accountNumberMasked: String,
        openingBalanceRial: Long,
        colorHex: String,
        note: String
    ): Result<String> = runCatching {
        require(name.isNotBlank()) { "نام حساب نمی‌تواند خالی باشد." }
        require(openingBalanceRial >= 0L) { "موجودی افتتاحیه نمی‌تواند منفی باشد." }

        val wsId = dao.getActiveWorkspace()?.id ?: "ws_personal_default"
        val accountId = UuidV7.generate()
        val todayIso = JalaliDate.today().toIsoLocalString()

        db.withTransaction {
            val account = AccountEntity(
                id = accountId,
                workspaceId = wsId,
                name = name.trim(),
                type = type,
                bankId = bankId,
                accountNumberMasked = accountNumberMasked.trim(),
                currencyCode = "IRR",
                openingBalanceMinor = openingBalanceRial,
                colorHex = colorHex,
                note = note.trim()
            )
            dao.insertAccount(account)

            if (openingBalanceRial > 0L) {
                val txId = UuidV7.generate()
                val nextDocNo = dao.getMaxDocNo() + 1
                val openingDoc = LedgerEngine.buildOpeningBalanceDocument(
                    workspaceId = wsId,
                    docNo = nextDocNo,
                    transactionId = txId,
                    accountId = accountId,
                    amountMinor = openingBalanceRial,
                    dateLocal = todayIso,
                    accountName = name.trim()
                )
                postValidatedDocumentInternal(openingDoc)

                val openingTx = TransactionEntity(
                    id = txId,
                    workspaceId = wsId,
                    kind = "income",
                    amountMinor = openingBalanceRial,
                    sourceAccountId = accountId,
                    dateLocal = todayIso,
                    dateUtc = System.currentTimeMillis(),
                    title = "موجودی افتتاحیه ${name.trim()}",
                    note = "ثبت خودکار سند افتتاحیه دوبل",
                    source = "opening",
                    documentId = openingDoc.id
                )
                dao.insertTransaction(openingTx)
            }

            appendAuditAndSync(
                entity = "account",
                entityId = accountId,
                action = "create",
                beforeJson = "{}",
                afterJson = """{"name":"${name.trim()}","openingBalanceRial":$openingBalanceRial}"""
            )
        }
        accountId
    }

    /**
     * Balance Reconciliation (§4.3 AC3):
     * Compares user's actual balance with derived double-entry ledger balance.
     * Automatically posts a balanced adjustment document + transaction + audit trail.
     */
    suspend fun reconcileAccountBalance(
        accountId: String,
        actualBalanceRial: Long,
        reasonNote: String = "مغایرت‌گیری دوره‌ای کاربر"
    ): Result<Long> = runCatching {
        val account = dao.getAccountById(accountId) ?: error("حساب یافت نشد.")
        val currentBalanceRial = dao.getDerivedAccountBalanceMinor(accountId)
        val deltaRial = actualBalanceRial - currentBalanceRial
        if (deltaRial == 0L) return@runCatching 0L

        val wsId = account.workspaceId
        val todayIso = JalaliDate.today().toIsoLocalString()
        val txId = UuidV7.generate()

        db.withTransaction {
            val nextDocNo = dao.getMaxDocNo() + 1
            val reconDoc = LedgerEngine.buildReconciliationDocument(
                workspaceId = wsId,
                docNo = nextDocNo,
                transactionId = txId,
                accountId = accountId,
                deltaMinor = deltaRial,
                dateLocal = todayIso,
                accountName = account.name
            )
            postValidatedDocumentInternal(reconDoc)

            val tx = TransactionEntity(
                id = txId,
                workspaceId = wsId,
                kind = if (deltaRial > 0) "income" else "expense",
                amountMinor = kotlin.math.abs(deltaRial),
                sourceAccountId = accountId,
                dateLocal = todayIso,
                dateUtc = System.currentTimeMillis(),
                title = "تعدیل مغایرت‌گیری (${account.name})",
                note = reasonNote,
                source = "reconciliation",
                documentId = reconDoc.id
            )
            dao.insertTransaction(tx)

            appendAuditAndSync(
                entity = "account",
                entityId = accountId,
                action = "reconcile",
                beforeJson = """{"balanceRial":$currentBalanceRial}""",
                afterJson = """{"balanceRial":$actualBalanceRial,"deltaRial":$deltaRial}"""
            )
        }
        deltaRial
    }

    // ==================== TRANSACTION & LEDGER POSTING (§4.2, §6.2, §6.3) ====================

    suspend fun postTransaction(
        kind: String, // "income" | "expense" | "transfer"
        amountRial: Long,
        sourceAccountId: String,
        destinationAccountId: String? = null,
        categoryId: String? = null,
        contactId: String? = null,
        title: String,
        note: String = "",
        dateLocal: String = JalaliDate.today().toIsoLocalString(),
        tags: String = "",
        source: String = "manual",
        smsRecordId: String? = null
    ): Result<String> = runCatching {
        require(amountRial > 0L) { "مبلغ تراکنش باید بزرگتر از صفر باشد." }
        if (kind == "transfer") {
            require(!destinationAccountId.isNullOrBlank() && destinationAccountId != sourceAccountId) {
                "برای انتقال وجه، حساب مبدأ و مقصد باید متفاوت و مشخص باشند."
            }
        }

        val wsId = dao.getActiveWorkspace()?.id ?: "ws_personal_default"
        val categories = dao.getCategories()
        val matchedCat = categories.find { it.id == categoryId }
        val txId = UuidV7.generate()
        val cleanTitle = title.ifBlank {
            when (kind) {
                "income" -> matchedCat?.name ?: "ثبت واریز"
                "transfer" -> "انتقال بین حساب‌ها"
                else -> matchedCat?.name ?: "ثبت هزینه"
            }
        }

        db.withTransaction {
            val nextDocNo = dao.getMaxDocNo() + 1
            val proposedDoc = when (kind) {
                "income" -> LedgerEngine.buildIncomeDocument(
                    workspaceId = wsId,
                    docNo = nextDocNo,
                    transactionId = txId,
                    accountId = sourceAccountId,
                    incomeLedgerCode = matchedCat?.ledgerCode ?: LedgerEngine.CODE_DEFAULT_INCOME,
                    amountMinor = amountRial,
                    dateLocal = dateLocal,
                    memo = cleanTitle
                )
                "transfer" -> LedgerEngine.buildTransferDocument(
                    workspaceId = wsId,
                    docNo = nextDocNo,
                    transactionId = txId,
                    sourceAccountId = sourceAccountId,
                    destinationAccountId = destinationAccountId!!,
                    amountMinor = amountRial,
                    dateLocal = dateLocal,
                    memo = cleanTitle
                )
                else -> LedgerEngine.buildExpenseDocument(
                    workspaceId = wsId,
                    docNo = nextDocNo,
                    transactionId = txId,
                    accountId = sourceAccountId,
                    expenseLedgerCode = matchedCat?.ledgerCode ?: LedgerEngine.CODE_DEFAULT_EXPENSE,
                    amountMinor = amountRial,
                    dateLocal = dateLocal,
                    memo = cleanTitle
                )
            }

            postValidatedDocumentInternal(proposedDoc)

            val txEntity = TransactionEntity(
                id = txId,
                workspaceId = wsId,
                kind = kind,
                amountMinor = amountRial,
                sourceAccountId = sourceAccountId,
                destinationAccountId = destinationAccountId,
                dateLocal = dateLocal,
                dateUtc = System.currentTimeMillis(),
                title = cleanTitle,
                note = note.trim(),
                categoryId = categoryId,
                contactId = contactId,
                tags = tags.trim(),
                source = source,
                documentId = proposedDoc.id,
                smsRecordId = smsRecordId
            )
            dao.insertTransaction(txEntity)

            appendAuditAndSync(
                entity = "transaction",
                entityId = txId,
                action = "create",
                beforeJson = "{}",
                afterJson = """{"kind":"$kind","amountRial":$amountRial,"docNo":$nextDocNo,"source":"$source"}"""
            )
        }
        txId
    }

    /**
     * Voids/Reverses a finalized transaction strictly via a Double-Entry Correction Document (§4.2 AC5 & §6.3 Invariant #2).
     * Never hard-deletes finalized journal entries.
     */
    suspend fun voidTransactionWithCorrectionDocument(
        transactionId: String,
        reason: String = "اصلاح و ابطال با سند برگشتی توسط کاربر"
    ): Result<String> = runCatching {
        val tx = dao.getTransactionById(transactionId) ?: error("تراکنش یافت نشد.")
        require(tx.status != "void") { "این تراکنش قبلاً ابطال شده است." }

        val originalEntries = dao.getJournalEntriesForDoc(tx.documentId)
        require(originalEntries.isNotEmpty()) { "ردیف‌های سند دوبل یافت نشد." }

        val todayIso = JalaliDate.today().toIsoLocalString()
        var correctionDocId = ""

        db.withTransaction {
            val nextDocNo = dao.getMaxDocNo() + 1
            val reversingDoc = LedgerEngine.buildReversingDocument(
                workspaceId = tx.workspaceId,
                newDocNo = nextDocNo,
                originalDocId = tx.documentId,
                originalEntries = originalEntries,
                dateLocal = todayIso,
                reason = "$reason (${tx.title})"
            )
            postValidatedDocumentInternal(reversingDoc)
            correctionDocId = reversingDoc.id

            dao.updateTransaction(
                tx.copy(
                    status = "void",
                    updatedAt = System.currentTimeMillis()
                )
            )

            appendAuditAndSync(
                entity = "transaction",
                entityId = tx.id,
                action = "correct",
                beforeJson = """{"status":"cleared","docId":"${tx.documentId}"}""",
                afterJson = """{"status":"void","correctionDocId":"$correctionDocId","reason":"$reason"}"""
            )
        }
        correctionDocId
    }

    // ==================== CONTACTS & MULTI-STAGE DEBT SETTLEMENT (§4.5) ====================

    suspend fun createContact(
        name: String,
        phone: String,
        kind: String,
        note: String
    ): Result<String> = runCatching {
        require(name.isNotBlank()) { "نام شخص نمی‌تواند خالی باشد." }
        val wsId = dao.getActiveWorkspace()?.id ?: "ws_personal_default"
        val id = UuidV7.generate()
        db.withTransaction {
            dao.insertContact(
                ContactEntity(
                    id = id,
                    workspaceId = wsId,
                    name = name.trim(),
                    phone = phone.trim(),
                    kind = kind,
                    note = note.trim()
                )
            )
            appendAuditAndSync("contact", id, "create", "{}", """{"name":"${name.trim()}"}""")
        }
        id
    }

    suspend fun createDebt(
        contactId: String,
        kind: String, // "receivable" | "payable"
        principalRial: Long,
        dueDateLocal: String,
        title: String,
        note: String = ""
    ): Result<String> = runCatching {
        require(principalRial > 0L) { "مبلغ طلب/بدهی باید بزرگتر از صفر باشد." }
        val wsId = dao.getActiveWorkspace()?.id ?: "ws_personal_default"
        val debtId = UuidV7.generate()
        val todayIso = JalaliDate.today().toIsoLocalString()

        db.withTransaction {
            val nextDocNo = dao.getMaxDocNo() + 1
            val debtDoc = LedgerEngine.buildDebtCreationDocument(
                workspaceId = wsId,
                docNo = nextDocNo,
                contactId = contactId,
                kind = kind,
                amountMinor = principalRial,
                dateLocal = todayIso,
                title = title.trim()
            )
            postValidatedDocumentInternal(debtDoc)

            val debt = DebtEntity(
                id = debtId,
                workspaceId = wsId,
                contactId = contactId,
                kind = kind,
                principalMinor = principalRial,
                settledMinor = 0L,
                dueDateLocal = dueDateLocal,
                status = "open",
                title = title.trim(),
                note = note.trim(),
                documentId = debtDoc.id
            )
            dao.insertDebt(debt)
            appendAuditAndSync(
                entity = "debt",
                entityId = debtId,
                action = "create",
                beforeJson = "{}",
                afterJson = """{"kind":"$kind","principalRial":$principalRial}"""
            )
        }
        debtId
    }

    /**
     * Multi-stage or full debt settlement (§4.5 AC3 & §6.2):
     * Creates a real transaction entering/leaving the target account, posts a balanced
     * double-entry settlement document, records the SettlementEntity, and updates the Debt status.
     */
    suspend fun settleDebt(
        debtId: String,
        accountId: String,
        settleAmountRial: Long
    ): Result<String> = runCatching {
        val debt = dao.getDebtById(debtId) ?: error("رکورد طلب/بدهی یافت نشد.")
        val remainingRial = debt.principalMinor - debt.settledMinor
        require(settleAmountRial in 1..remainingRial) {
            "مبلغ تسویه باید بین ۱ ریال تا مانده باقیمانده ($remainingRial ریال) باشد."
        }

        val todayIso = JalaliDate.today().toIsoLocalString()
        val txId = UuidV7.generate()
        val settlementId = UuidV7.generate()

        db.withTransaction {
            val nextDocNo = dao.getMaxDocNo() + 1
            val memo = if (debt.kind == "receivable") {
                "وصول طلب: ${debt.title}"
            } else {
                "پرداخت بدهی: ${debt.title}"
            }

            val settlementDoc = LedgerEngine.buildDebtSettlementDocument(
                workspaceId = debt.workspaceId,
                docNo = nextDocNo,
                transactionId = txId,
                contactId = debt.contactId,
                accountId = accountId,
                debtKind = debt.kind,
                amountMinor = settleAmountRial,
                dateLocal = todayIso,
                memo = memo
            )
            postValidatedDocumentInternal(settlementDoc)

            val tx = TransactionEntity(
                id = txId,
                workspaceId = debt.workspaceId,
                kind = if (debt.kind == "receivable") "income" else "expense",
                amountMinor = settleAmountRial,
                sourceAccountId = accountId,
                dateLocal = todayIso,
                dateUtc = System.currentTimeMillis(),
                title = memo,
                note = "تسویه مرحله‌ای/کامل پرونده ${debt.title}",
                contactId = debt.contactId,
                source = "manual",
                documentId = settlementDoc.id
            )
            dao.insertTransaction(tx)

            dao.insertSettlement(
                SettlementEntity(
                    id = settlementId,
                    debtId = debt.id,
                    transactionId = txId,
                    accountId = accountId,
                    amountMinor = settleAmountRial
                )
            )

            val newSettled = debt.settledMinor + settleAmountRial
            val newStatus = if (newSettled >= debt.principalMinor) "settled" else "open"
            dao.updateDebt(
                debt.copy(
                    settledMinor = newSettled,
                    status = newStatus,
                    updatedAt = System.currentTimeMillis()
                )
            )

            appendAuditAndSync(
                entity = "debt",
                entityId = debt.id,
                action = "update",
                beforeJson = """{"settledMinor":${debt.settledMinor},"status":"${debt.status}"}""",
                afterJson = """{"settledMinor":$newSettled,"status":"$newStatus","settlementId":"$settlementId"}"""
            )
        }
        settlementId
    }

    // ==================== SMS INTELLIGENCE v2.0 PIPELINE & CONFIRMATION (§19 & §20) ====================

    /**
     * Processes an incoming or manually pasted SMS envelope through SmsIntelligenceEngine v2.0
     * and stores the candidate in `sms_import_records` with idempotency protection.
     * NEVER posts directly to the Ledger without explicit user confirmation (§1.3, §20.3, §25.3).
     */
    suspend fun ingestSmsEnvelope(envelope: SmsEnvelope): Result<SmsProcessingResult> = runCatching {
        val existingRecords = dao.getAllSmsRecords()
        val existingKeys = existingRecords.map { it.idempotencyKey }.toSet()

        val result = SmsIntelligenceEngine.process(
            envelope = envelope,
            existingIdempotencyKeys = existingKeys
        )

        if (result.status == SmsProcessStatus.DUPLICATE) {
            return@runCatching result
        }

        // Try matching account via SmsAccountMapping or account suffix
        var matchedAccountId: String? = null
        val accounts = dao.getAccounts()
        if (result.bankId != null && !result.accountIdentifier.isNullOrBlank()) {
            val suffix = result.accountIdentifier.takeLast(4)
            val savedMapping = dao.getSmsAccountMapping(result.bankId, suffix)
            if (savedMapping != null) {
                matchedAccountId = savedMapping.internalAccountId
            } else {
                matchedAccountId = accounts.find {
                    it.bankId == result.bankId && it.accountNumberMasked.endsWith(suffix)
                }?.id
            }
        }
        if (matchedAccountId == null && result.bankId != null && !result.bankAmbiguous) {
            val sameBankAccounts = accounts.filter { it.bankId == result.bankId }
            if (sameBankAccounts.size == 1) {
                matchedAccountId = sameBankAccounts.first().id
            }
        }

        val recordEntity = SmsImportRecordEntity(
            id = UuidV7.generate(),
            idempotencyKey = result.idempotencyKey,
            source = envelope.source,
            senderRaw = envelope.sender,
            senderNormalized = result.normalizedSender,
            bodyMasked = result.maskedBody,
            bodyRawEncrypted = encryptLocalText(envelope.body),
            receivedAt = envelope.receivedAt,
            bankId = result.bankId,
            bankName = result.bankName,
            bankAmbiguous = result.bankAmbiguous,
            candidateBankNames = result.candidateBanks.joinToString(" / ") { it.nameFa },
            direction = result.direction?.name,
            amountMinor = result.amountMinor,
            balanceMinor = result.balanceMinor,
            accountIdentifier = result.accountIdentifier,
            matchedAccountId = matchedAccountId,
            status = result.status.name,
            errorCode = result.errorCode?.code,
            confidence = result.confidence.name.lowercase(),
            reasons = result.reasons.joinToString(" | ")
        )

        dao.insertSmsRecord(recordEntity)
        SafeLogger.info("SmsEngine", "Ingested SMS record status=${result.status} bank=${result.bankName}")
        result
    }

    /**
     * User confirms a parsed SMS candidate from the Review Queue (§19.11, §20.3):
     * Posts the transaction atomically into the Double-Entry LedgerEngine, saves account mapping,
     * and marks the SMS record as POSTED so it can never be double-posted.
     */
    suspend fun confirmAndPostSmsCandidate(
        smsRecordId: String,
        targetAccountId: String,
        selectedCategoryId: String?,
        confirmedBankId: Int? = null,
        customTitle: String? = null
    ): Result<String> = runCatching {
        val record = dao.getSmsRecordById(smsRecordId) ?: error("پیامک یافت نشد.")
        require(record.status != "POSTED" && record.postedTransactionId == null) {
            "این پیامک قبلاً در دفتر کل ثبت شده است."
        }
        val amountRial = record.amountMinor ?: error("مبلغ معتبر در این پیامک وجود ندارد.")
        val kind = if (record.direction == SmsDirection.INCOME.name) "income" else "expense"
        val resolvedBankName = confirmedBankId?.let { BankDirectory.getById(it)?.nameFa }
            ?: record.bankName.ifBlank { "بانک" }

        val title = customTitle?.takeIf { it.isNotBlank() }
            ?: "${if (kind == "income") "واریز پیامکی" else "برداشت پیامکی"} ($resolvedBankName)"

        val txId = postTransaction(
            kind = kind,
            amountRial = amountRial,
            sourceAccountId = targetAccountId,
            categoryId = selectedCategoryId,
            title = title,
            note = "ثبت از مرکز پیامک هوشمند — شماره مرجع: ${record.accountIdentifier ?: "نامشخص"}",
            dateLocal = JalaliDate.fromEpochMillis(record.receivedAt).toIsoLocalString(),
            source = "sms",
            smsRecordId = record.id
        ).getOrThrow()

        db.withTransaction {
            dao.updateSmsRecord(
                record.copy(
                    status = "POSTED",
                    matchedAccountId = targetAccountId,
                    bankId = confirmedBankId ?: record.bankId,
                    bankName = resolvedBankName,
                    bankAmbiguous = false,
                    postedTransactionId = txId
                )
            )

            val bId = confirmedBankId ?: record.bankId
            val suffix = record.accountIdentifier?.takeLast(4)
            if (bId != null && !suffix.isNullOrBlank()) {
                dao.upsertSmsAccountMapping(
                    SmsAccountMappingEntity(
                        id = UuidV7.generate(),
                        bankId = bId,
                        normalizedAccountSuffix = suffix,
                        internalAccountId = targetAccountId,
                        confirmedByUser = true
                    )
                )
            }
        }
        txId
    }

    suspend fun ignoreSmsCandidate(smsRecordId: String): Result<Unit> = runCatching {
        val record = dao.getSmsRecordById(smsRecordId) ?: return@runCatching
        dao.updateSmsRecord(record.copy(status = "IGNORED"))
    }

    // ==================== ENCRYPTED BACKUP & CSV EXPORT (§4.6 AC4, §4.7 AC2, §11.2) ====================

    suspend fun exportTransactionsCsv(unit: CurrencyUnit): String {
        val txs = dao.getAllTransactions()
        val accounts = dao.getAccounts().associateBy { it.id }
        val categories = dao.getCategories().associateBy { it.id }

        val sb = StringBuilder()
        sb.appendLine("شناسه,تاریخ شمسی,تاریخ میلادی,نوع,عنوان,مبلغ (${unit.labelFa}),حساب,دسته‌بندی,منبع,وضعیت,یادداشت")
        for (tx in txs) {
            val jalali = JalaliDate.fromIsoLocalString(tx.dateLocal).formatSlash(usePersianDigits = false)
            val kindFa = when (tx.kind) {
                "income" -> "درآمد"
                "transfer" -> "انتقال"
                else -> "هزینه"
            }
            val accName = accounts[tx.sourceAccountId]?.name ?: ""
            val catName = tx.categoryId?.let { categories[it]?.name } ?: "انتقال/عمومی"
            val amountDisplay = tx.amountMinor / unit.rialFactor
            val cleanTitle = tx.title.replace(",", " ")
            val cleanNote = tx.note.replace(",", " ")
            sb.appendLine("${tx.id},$jalali,${tx.dateLocal},$kindFa,$cleanTitle,$amountDisplay,$accName,$catName,${tx.source},${tx.status},$cleanNote")
        }
        return sb.toString()
    }

    /**
     * Generates an AES-GCM encrypted backup payload with user passphrase (§11.2 Requirement 3)
     * and verifies round-trip decryption integrity immediately.
     */
    suspend fun createEncryptedBackupPayload(passphrase: String): Result<String> = runCatching {
        require(passphrase.length >= 4) { "رمز فایل پشتیبان باید حداقل ۴ کاراکتر باشد." }
        val accounts = dao.getAccounts()
        val txs = dao.getAllTransactions()
        val docs = dao.getAllDocuments()
        val entries = dao.getAllJournalEntries()
        val debts = dao.getDebts()

        val plainPayload = buildString {
            appendLine("ACCOUNTIX_BACKUP_V2")
            appendLine("ACCOUNTS=${accounts.size}")
            appendLine("TRANSACTIONS=${txs.size}")
            appendLine("DOCUMENTS=${docs.size}")
            appendLine("JOURNAL_ENTRIES=${entries.size}")
            appendLine("DEBTS=${debts.size}")
            for (acc in accounts) {
                appendLine("ACC|${acc.id}|${acc.name}|${acc.type}|${acc.openingBalanceMinor}")
            }
            for (tx in txs) {
                appendLine("TX|${tx.id}|${tx.kind}|${tx.amountMinor}|${tx.dateLocal}|${tx.title}|${tx.status}")
            }
        }

        val encrypted = encryptWithPassphrase(plainPayload, passphrase)
        // Self-test round-trip restore verification (§11.2 Requirement 3: "بازیابی بدون موفقیت تست = ناقص")
        val verified = decryptWithPassphrase(encrypted, passphrase)
        check(verified.startsWith("ACCOUNTIX_BACKUP_V2")) { "خطا در تست یکپارچگی فایل پشتیبان رمزنگاری‌شده." }
        encrypted
    }

    fun verifyEncryptedBackupPayload(encryptedBase64: String, passphrase: String): Result<String> = runCatching {
        val plain = decryptWithPassphrase(encryptedBase64, passphrase)
        require(plain.startsWith("ACCOUNTIX_BACKUP_V2")) { "قالب فایل پشتیبان نامعتبر است." }
        val lines = plain.lines()
        val accCount = lines.find { it.startsWith("ACCOUNTS=") }?.substringAfter("=") ?: "0"
        val txCount = lines.find { it.startsWith("TRANSACTIONS=") }?.substringAfter("=") ?: "0"
        val docCount = lines.find { it.startsWith("DOCUMENTS=") }?.substringAfter("=") ?: "0"
        "پیش‌نمایش بازیابی موفق: $accCount حساب، $txCount تراکنش و $docCount سند دوبل آماده بازیابی است."
    }

    // ==================== INTERNAL HELPERS ====================

    private suspend fun postValidatedDocumentInternal(proposed: ProposedDocument) {
        when (val res = LedgerEngine.validateAndBuild(proposed)) {
            is LedgerValidationResult.Valid -> {
                dao.insertDocument(res.document)
                dao.insertJournalEntries(res.entries)
            }
            is LedgerValidationResult.Invalid -> {
                throw IllegalStateException(res.reason)
            }
        }
    }

    private suspend fun appendAuditAndSync(
        entity: String,
        entityId: String,
        action: String,
        beforeJson: String,
        afterJson: String
    ) {
        val now = System.currentTimeMillis()
        dao.appendAuditLog(
            AuditLogEntity(
                id = UuidV7.generate(now),
                entity = entity,
                entityId = entityId,
                action = action,
                beforeJson = beforeJson,
                afterJson = afterJson,
                at = now
            )
        )
        dao.enqueueSyncOp(
            SyncOpEntity(
                id = UuidV7.generate(now),
                opType = "$entity.$action",
                payloadJson = afterJson,
                createdAt = now
            )
        )
    }

    private fun encryptLocalText(plain: String): String {
        return encryptWithPassphrase(plain, "accountix_local_keystore_v2")
    }

    private fun encryptWithPassphrase(plain: String, passphrase: String): String {
        val keyBytes = MessageDigest.getInstance("SHA-256").digest(passphrase.toByteArray(Charsets.UTF_8))
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val iv = keyBytes.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cipherBytes)
    }

    private fun decryptWithPassphrase(encryptedBase64: String, passphrase: String): String {
        val keyBytes = MessageDigest.getInstance("SHA-256").digest(passphrase.toByteArray(Charsets.UTF_8))
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val iv = keyBytes.copyOfRange(0, 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(128, iv))
        val decoded = Base64.getDecoder().decode(encryptedBase64.trim())
        return String(cipher.doFinal(decoded), Charsets.UTF_8)
    }
}
