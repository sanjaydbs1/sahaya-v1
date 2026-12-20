package com.example.sahaya.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrustedContact::class],
    version = 1,
    exportSchema = false
)
abstract class SahayaDatabase : RoomDatabase() {

    abstract fun trustedContactDao(): TrustedContactDao

    companion object {
        private const val DATABASE_NAME = "sahaya_database"

        @Volatile
        private var INSTANCE: SahayaDatabase? = null

        fun getInstance(context: Context): SahayaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SahayaDatabase::class.java,
                    DATABASE_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
