package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Internal DAOs for AccountixDatabase.
 * Per §6.3 Invariant #4, write operations are only invoked atomically by Domain/Data Repositories
 * alongside Double-Entry Ledger posting and AuditLog recording.
 */
@Dao
interface AccountixDao {

    // Workspaces
    @Query("SELECT * FROM workspaces WHERE isActive = 1 LIMIT 1")
    fun observeActiveWorkspace(): Flow<WorkspaceEntity?>

    @Query("SELECT * FROM workspaces WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveWorkspace(): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: WorkspaceEntity)

    // Accounts
    @Query("SELECT * FROM accounts WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE deletedAt IS NULL ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    // Categories
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sortOrder ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sortOrder ASC")
    suspend fun getCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    // Contacts & Debts
    @Query("SELECT * FROM contacts WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE deletedAt IS NULL ORDER BY name ASC")
    suspend fun getContacts(): List<ContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity)

    @Query("SELECT * FROM debts ORDER BY dueDateLocal ASC, createdAt DESC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY dueDateLocal ASC, createdAt DESC")
    suspend fun getDebts(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :debtId LIMIT 1")
    suspend fun getDebtById(debtId: String): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity)

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query("SELECT * FROM settlements WHERE debtId = :debtId ORDER BY settledAt DESC")
    fun observeSettlementsForDebt(debtId: String): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements ORDER BY settledAt DESC")
    fun observeAllSettlements(): Flow<List<SettlementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettlement(settlement: SettlementEntity)

    // Transactions
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL AND status != 'void' ORDER BY dateLocal DESC, dateUtc DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY dateLocal DESC, dateUtc DESC")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    // Recurring Rules
    @Query("SELECT * FROM recurring_rules ORDER BY createdAt DESC")
    fun observeRecurringRules(): Flow<List<RecurringRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRule(rule: RecurringRuleEntity)

    // Double-Entry Ledger (§6.1)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLedgerAccounts(accounts: List<LedgerAccountEntity>)

    @Query("SELECT * FROM ledger_accounts ORDER BY code ASC")
    fun observeLedgerAccounts(): Flow<List<LedgerAccountEntity>>

    @Query("SELECT COALESCE(MAX(docNo), 100) FROM documents")
    suspend fun getMaxDocNo(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDocument(document: DocumentEntity)

    @Query("UPDATE documents SET status = :status WHERE id = :docId")
    suspend fun updateDocumentStatus(docId: String, status: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJournalEntries(entries: List<JournalEntryEntity>)

    @Query("SELECT * FROM documents ORDER BY docNo DESC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY docNo DESC")
    suspend fun getAllDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM journal_entries ORDER BY documentId DESC, lineNo ASC")
    fun observeAllJournalEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY documentId DESC, lineNo ASC")
    suspend fun getAllJournalEntries(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_entries WHERE documentId = :docId ORDER BY lineNo ASC")
    suspend fun getJournalEntriesForDoc(docId: String): List<JournalEntryEntity>

    /**
     * Derives the true account balance strictly from Double-Entry Journal Entries (§4.3 AC2, §6.2, §25.2).
     * For Asset account code '1001', balance = Σ(debitMinor - creditMinor) for subAccountId = accountId.
     */
    @Query("""
        SELECT COALESCE(SUM(je.debitMinor - je.creditMinor), 0)
        FROM journal_entries je
        INNER JOIN documents d ON d.id = je.documentId
        WHERE je.ledgerAccountCode = '1001'
          AND je.subAccountId = :accountId
          AND d.status = 'final'
    """)
    suspend fun getDerivedAccountBalanceMinor(accountId: String): Long

    // Audit Log (Append-Only! No update or delete query exists per §6.3 Invariant #3)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun appendAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_log ORDER BY at DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_log ORDER BY at DESC")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    // Sync Ops Queue (§5.2)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncOp(op: SyncOpEntity)

    @Query("SELECT COUNT(*) FROM sync_ops WHERE pushedAt IS NULL")
    fun observePendingSyncOpsCount(): Flow<Int>

    // SMS Intelligence v2.0 (§20.1)
    @Query("SELECT * FROM sms_import_records ORDER BY receivedAt DESC")
    fun observeSmsRecords(): Flow<List<SmsImportRecordEntity>>

    @Query("SELECT * FROM sms_import_records ORDER BY receivedAt DESC")
    suspend fun getAllSmsRecords(): List<SmsImportRecordEntity>

    @Query("SELECT * FROM sms_import_records WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getSmsRecordByIdempotencyKey(key: String): SmsImportRecordEntity?

    @Query("SELECT * FROM sms_import_records WHERE id = :id LIMIT 1")
    suspend fun getSmsRecordById(id: String): SmsImportRecordEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSmsRecord(record: SmsImportRecordEntity)

    @Update
    suspend fun updateSmsRecord(record: SmsImportRecordEntity)

    @Query("SELECT * FROM sms_account_mappings WHERE bankId = :bankId AND normalizedAccountSuffix = :suffix LIMIT 1")
    suspend fun getSmsAccountMapping(bankId: Int, suffix: String): SmsAccountMappingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmsAccountMapping(mapping: SmsAccountMappingEntity)

    @Query("SELECT * FROM sms_account_mappings")
    fun observeSmsAccountMappings(): Flow<List<SmsAccountMappingEntity>>
}
