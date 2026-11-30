package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkspaceEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        ContactEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        SettlementEntity::class,
        RecurringRuleEntity::class,
        LedgerAccountEntity::class,
        DocumentEntity::class,
        JournalEntryEntity::class,
        AuditLogEntity::class,
        SyncOpEntity::class,
        SmsImportRecordEntity::class,
        SmsAccountMappingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AccountixDatabase : RoomDatabase() {
    abstract fun dao(): AccountixDao

    companion object {
        @Volatile
        private var INSTANCE: AccountixDatabase? = null

        fun getInstance(context: Context): AccountixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AccountixDatabase::class.java,
                    "accountix_v2.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
