package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Full Room Database Schema for Accountix v2.0 (Sections 5.2, 6.1, 20.1).
 * Uses UUIDv7 string IDs, UTC epoch-millis timestamps, soft-delete (deletedAt),
 * double-entry documents/journal_entries, append-only audit_log, sync_ops queue,
 * and SMS intelligence records.
 */

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String, // "personal" | "business"
    val isActive: Boolean = true,
    val currencyDefault: String = "TOMAN",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["workspaceId"])]
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val type: String, // "bank" | "cash" | "wallet" | "foreign" | "other"
    val bankId: Int? = null,
    val accountNumberMasked: String = "",
    val currencyCode: String = "IRR",
    val openingBalanceMinor: Long = 0L,
    val colorHex: String = "#5267D8",
    val iconName: String = "account_balance",
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["workspaceId", "kind"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val parentId: String? = null,
    val name: String,
    val kind: String, // "income" | "expense" | "both"
    val ledgerCode: String, // e.g. "4001", "5001"
    val colorHex: String = "#5267D8",
    val iconName: String = "category",
    val isSystem: Boolean = false,
    val sortOrder: Int = 0,
    val deletedAt: Long? = null
)

@Entity(
    tableName = "contacts",
    indices = [Index(value = ["workspaceId"])]
)
data class ContactEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val phone: String = "",
    val kind: String = "both", // "customer" | "supplier" | "both"
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["workspaceId", "dateLocal"]),
        Index(value = ["categoryId"]),
        Index(value = ["contactId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val kind: String, // "income" | "expense" | "transfer"
    val amountMinor: Long, // stored in canonical Rials (minor units)
    val currencyCode: String = "IRR",
    val sourceAccountId: String,
    val destinationAccountId: String? = null, // non-null for "transfer"
    val dateLocal: String, // ISO yyyy-MM-dd
    val dateUtc: Long,
    val title: String,
    val note: String = "",
    val categoryId: String? = null,
    val contactId: String? = null,
    val tags: String = "",
    val source: String = "manual", // "manual" | "recurring" | "sms" | "opening" | "reconciliation"
    val status: String = "cleared", // "cleared" | "void"
    val documentId: String, // links to double-entry DocumentEntity
    val smsRecordId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)

@Entity(
    tableName = "debts",
    indices = [Index(value = ["workspaceId", "contactId"])]
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val contactId: String,
    val kind: String, // "receivable" (طلب از شخص) | "payable" (بدهی به شخص)
    val principalMinor: Long,
    val settledMinor: Long = 0L,
    val currencyCode: String = "IRR",
    val dueDateLocal: String, // ISO yyyy-MM-dd
    val status: String = "open", // "open" | "settled" | "written_off"
    val title: String,
    val note: String = "",
    val documentId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "settlements",
    indices = [Index(value = ["debtId"])]
)
data class SettlementEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val transactionId: String,
    val accountId: String,
    val amountMinor: Long,
    val settledAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurring_rules",
    indices = [Index(value = ["workspaceId"])]
)
data class RecurringRuleEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val title: String,
    val kind: String, // "income" | "expense"
    val amountMinor: Long,
    val accountId: String,
    val categoryId: String?,
    val freq: String, // "daily" | "weekly" | "monthly"
    val dayOfMonthJalali: Int = 1,
    val nextRunDateLocal: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// ==================== DOUBLE-ENTRY ACCOUNTING (§6.1) ====================

@Entity(tableName = "ledger_accounts")
data class LedgerAccountEntity(
    @PrimaryKey val code: String, // e.g., "1001", "1101", "2101", "3001", "4001", "5001"
    val nameFa: String,
    val type: String, // "asset" | "liability" | "equity" | "income" | "expense"
    val isSystem: Boolean = true,
    val active: Boolean = true
)

@Entity(
    tableName = "documents",
    indices = [Index(value = ["workspaceId", "docNo"])]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val docNo: Int,
    val docType: String, // "tx" | "opening" | "adjustment" | "correction" | "debt" | "settlement"
    val dateLocal: String,
    val memo: String,
    val status: String = "final", // "draft" | "final" | "voided"
    val sourceTransactionId: String? = null,
    val correctionOfDocId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "journal_entries",
    indices = [
        Index(value = ["documentId"]),
        Index(value = ["ledgerAccountCode"]),
        Index(value = ["subAccountId"])
    ]
)
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val ledgerAccountCode: String, // e.g. "1001" (Cash/Bank), "4001" (Income), "5001" (Expense)
    val subAccountId: String? = null, // AccountEntity.id or ContactEntity.id
    val debitMinor: Long,
    val creditMinor: Long,
    val currencyCode: String = "IRR",
    val lineNo: Int,
    val memo: String = ""
)

// ==================== AUDIT TRAIL & SYNC OPS (§5.2, §6.3) ====================

@Entity(
    tableName = "audit_log",
    indices = [Index(value = ["entity", "entityId"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val entity: String,
    val entityId: String,
    val action: String, // "create" | "update" | "void" | "correct" | "reconcile"
    val beforeJson: String,
    val afterJson: String,
    val at: Long = System.currentTimeMillis(),
    val appVersion: String = "2.0"
)

@Entity(tableName = "sync_ops")
data class SyncOpEntity(
    @PrimaryKey val id: String,
    val opType: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val pushedAt: Long? = null
)

// ==================== SMS INTELLIGENCE v2.0 (§20.1) ====================

@Entity(
    tableName = "sms_import_records",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class SmsImportRecordEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val source: String, // "manual" | "share" | "sample"
    val senderRaw: String,
    val senderNormalized: String,
    val bodyMasked: String,
    val bodyRawEncrypted: String,
    val receivedAt: Long,
    val bankId: Int? = null,
    val bankName: String = "",
    val bankAmbiguous: Boolean = false,
    val candidateBankNames: String = "",
    val direction: String? = null, // "INCOME" | "EXPENSE"
    val amountMinor: Long? = null,
    val balanceMinor: Long? = null,
    val accountIdentifier: String? = null,
    val matchedAccountId: String? = null,
    val status: String, // "READY_FOR_CONFIRMATION" | "REVIEW_REQUIRED" | "POSTED" | "IGNORED" | "FALSE_POSITIVE" | "DUPLICATE"
    val errorCode: String? = null,
    val confidence: String = "low", // "high" | "medium" | "low"
    val reasons: String = "",
    val postedTransactionId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sms_account_mappings",
    indices = [Index(value = ["bankId", "normalizedAccountSuffix"], unique = true)]
)
data class SmsAccountMappingEntity(
    @PrimaryKey val id: String,
    val bankId: Int,
    val normalizedAccountSuffix: String,
    val internalAccountId: String,
    val confirmedByUser: Boolean = true
)
