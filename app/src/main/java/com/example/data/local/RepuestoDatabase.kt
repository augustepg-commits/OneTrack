package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalProductEntity::class,
        LocalProductPhotoEntity::class,
        LocalSaleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RepuestoDatabase : RoomDatabase() {
    abstract fun repuestoDao(): LocalRepuestoDao

    companion object {
        @Volatile
        private var INSTANCE: RepuestoDatabase? = null

        fun getInstance(context: Context): RepuestoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RepuestoDatabase::class.java,
                    "repuestotrack_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
