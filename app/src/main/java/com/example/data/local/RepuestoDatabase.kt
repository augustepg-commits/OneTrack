package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalProductEntity::class,
        LocalProductPhotoEntity::class,
        LocalSaleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RepuestoDatabase : RoomDatabase() {
    abstract fun repuestoDao(): LocalRepuestoDao

    companion object {
        @Volatile
        private var INSTANCE: RepuestoDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE local_products ADD COLUMN warehouseLocation TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): RepuestoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RepuestoDatabase::class.java,
                    "repuestotrack_local.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
