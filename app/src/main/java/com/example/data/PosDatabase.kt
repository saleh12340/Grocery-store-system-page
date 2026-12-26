package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ItemEntity::class,
        StockMovementEntity::class,
        InvoiceEntity::class,
        InvoiceLineEntity::class,
        PartyEntity::class,
        TransactionEntity::class,
        ExpenseEntity::class,
        NoteEntity::class,
        InvoiceImageEntity::class,
        AuditLogEntity::class,
        SettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun itemDao(): ItemDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun partyDao(): PartyDao
    abstract fun transactionDao(): TransactionDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun noteDao(): NoteDao
    abstract fun invoiceImageDao(): InvoiceImageDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        private const val DB_NAME = "grocery_pos.db"

        @Volatile
        private var INSTANCE: PosDatabase? = null

        fun getInstance(context: Context): PosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PosDatabase::class.java,
                    DB_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    // Intentionally NO fallbackToDestructiveMigration() to protect user data across updates!
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
