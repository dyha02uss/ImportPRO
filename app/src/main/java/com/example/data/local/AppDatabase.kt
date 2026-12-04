package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserPresetsEntity::class,
        ExchangeBatchEntity::class,
        CnyDeductionEntity::class,
        PurchaseItemEntity::class,
        SaleRecordEntity::class,
        PersonalUseRecordEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun importProDao(): ImportProDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cny_deductions ADD COLUMN operationType TEXT NOT NULL DEFAULT 'DEDUCTION'")
                db.execSQL("ALTER TABLE cny_deductions ADD COLUMN remainingCny REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE cny_deductions ADD COLUMN effectiveRate REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE cny_deductions ADD COLUMN allocationsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE purchases ADD COLUMN allocationsJson TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "import_pro_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
