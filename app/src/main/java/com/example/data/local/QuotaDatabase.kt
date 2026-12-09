package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserPlanEntity::class,
        AddonBucketEntity::class,
        UsageLedgerEntity::class,
        IspPresetEntity::class,
        AlertConfigEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class QuotaDatabase : RoomDatabase() {
    abstract fun quotaDao(): QuotaDao

    companion object {
        @Volatile
        private var INSTANCE: QuotaDatabase? = null

        fun getInstance(context: Context): QuotaDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    QuotaDatabase::class.java,
                    "quotapulse_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
