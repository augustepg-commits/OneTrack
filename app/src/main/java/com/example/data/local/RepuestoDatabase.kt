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
        LocalSaleEntity::class,
        LocalBusinessDocumentEntity::class,
        LocalExpenseEntity::class,
        LocalBusinessProfileEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class RepuestoDatabase : RoomDatabase() {
    abstract fun repuestoDao(): LocalRepuestoDao

    companion object {
        @Volatile
        private var INSTANCE: RepuestoDatabase? = null

        private fun getTableColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
            val columns = mutableSetOf<String>()
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0) columns.add(cursor.getString(nameIndex))
                }
            }
            return columns
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_products")
                if ("warehouseLocation" !in cols) {
                    db.execSQL(
                        "ALTER TABLE `local_products` ADD COLUMN `warehouseLocation` TEXT NOT NULL DEFAULT ''"
                    )
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val productCols = getTableColumns(db, "local_products")
                if (productCols.isNotEmpty() && "warehouseLocation" !in productCols) {
                    db.execSQL(
                        "ALTER TABLE `local_products` ADD COLUMN `warehouseLocation` TEXT NOT NULL DEFAULT ''"
                    )
                }

                val existingSalesCols = getTableColumns(db, "local_sales")
                val expectedSalesCols = setOf(
                    "id", "productId", "productTitle", "productThumbUrl", "quantity",
                    "unitCostUsd", "unitSalePriceUsd", "totalRevenueUsd", "totalProfitUsd",
                    "channel", "dayKey", "customerNote", "isPendingShipment", "soldAtMillis"
                )
                if (existingSalesCols.isEmpty()) {
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS `local_sales` (`id` TEXT NOT NULL, `productId` TEXT NOT NULL, `productTitle` TEXT NOT NULL, `productThumbUrl` TEXT, `quantity` INTEGER NOT NULL, `unitCostUsd` REAL NOT NULL, `unitSalePriceUsd` REAL NOT NULL, `totalRevenueUsd` REAL NOT NULL, `totalProfitUsd` REAL NOT NULL, `channel` TEXT NOT NULL, `dayKey` TEXT NOT NULL, `customerNote` TEXT, `isPendingShipment` INTEGER NOT NULL, `soldAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    )
                } else if (existingSalesCols != expectedSalesCols) {
                    val columnsWithDefaults = listOf(
                        "id" to "''",
                        "productId" to "''",
                        "productTitle" to "''",
                        "productThumbUrl" to "NULL",
                        "quantity" to "0",
                        "unitCostUsd" to "0.0",
                        "unitSalePriceUsd" to "0.0",
                        "totalRevenueUsd" to "0.0",
                        "totalProfitUsd" to "0.0",
                        "channel" to "'direct'",
                        "dayKey" to "''",
                        "customerNote" to "NULL",
                        "isPendingShipment" to "0",
                        "soldAtMillis" to "0"
                    )
                    db.execSQL("DROP TABLE IF EXISTS `local_sales_new`")
                    db.execSQL(
                        "CREATE TABLE `local_sales_new` (`id` TEXT NOT NULL, `productId` TEXT NOT NULL, `productTitle` TEXT NOT NULL, `productThumbUrl` TEXT, `quantity` INTEGER NOT NULL, `unitCostUsd` REAL NOT NULL, `unitSalePriceUsd` REAL NOT NULL, `totalRevenueUsd` REAL NOT NULL, `totalProfitUsd` REAL NOT NULL, `channel` TEXT NOT NULL, `dayKey` TEXT NOT NULL, `customerNote` TEXT, `isPendingShipment` INTEGER NOT NULL, `soldAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                    )
                    val targetList = columnsWithDefaults.joinToString(", ") { "`${it.first}`" }
                    val selectList = columnsWithDefaults.joinToString(", ") { (col, fallback) ->
                        if (col in existingSalesCols) {
                            if (fallback == "NULL") "`$col`" else "COALESCE(`$col`, $fallback)"
                        } else {
                            fallback
                        }
                    }
                    db.execSQL(
                        "INSERT INTO `local_sales_new` ($targetList) SELECT $selectList FROM `local_sales`"
                    )
                    db.execSQL("DROP TABLE `local_sales`")
                    db.execSQL("ALTER TABLE `local_sales_new` RENAME TO `local_sales`")
                }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_sales")
                if ("customerName" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `customerName` TEXT")
                }
                if ("customerPhone" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `customerPhone` TEXT")
                }
                if ("orderGroupId" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `orderGroupId` TEXT")
                }
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_sales")
                if ("isPaid" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `isPaid` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_sales")
                if ("wasShipped" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `wasShipped` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_sales")
                if ("shippingCarrier" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `shippingCarrier` TEXT")
                }
                if ("trackingNumber" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `trackingNumber` TEXT")
                }
                if ("dispatchProofBase64" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `dispatchProofBase64` TEXT")
                }
                if ("paymentMethod" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `paymentMethod` TEXT")
                }
                if ("paidAmountUsd" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `paidAmountUsd` REAL")
                }
                if ("commissionRate" !in cols) {
                    db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `commissionRate` REAL")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_documents` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `sequenceNumber` INTEGER NOT NULL, `docNumber` TEXT NOT NULL, `dateText` TEXT NOT NULL, `customerName` TEXT NOT NULL, `customerAddress` TEXT NOT NULL, `customerPhone` TEXT NOT NULL, `customerTaxId` TEXT NOT NULL, `itemsEncoded` TEXT NOT NULL, `discountUsd` REAL NOT NULL, `totalUsd` REAL NOT NULL, `note` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_expenses` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `amountUsd` REAL NOT NULL, `dayKey` TEXT NOT NULL, `note` TEXT, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_business_profile` (`id` TEXT NOT NULL, `companyName` TEXT NOT NULL, `taxId` TEXT NOT NULL, `phone` TEXT NOT NULL, `email` TEXT NOT NULL, `socialHandle` TEXT NOT NULL, `city` TEXT NOT NULL, `defaultQuotationNote` TEXT NOT NULL, `defaultDeliveryNote` TEXT NOT NULL, `logoBase64` TEXT, `mlCommissionPercent` REAL NOT NULL, `updatedAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_business_profile")
                if (cols.isNotEmpty()) {
                    if ("pagoMovilInfo" !in cols) {
                        db.execSQL("ALTER TABLE `local_business_profile` ADD COLUMN `pagoMovilInfo` TEXT NOT NULL DEFAULT ''")
                    }
                    if ("bankAccountInfo" !in cols) {
                        db.execSQL("ALTER TABLE `local_business_profile` ADD COLUMN `bankAccountInfo` TEXT NOT NULL DEFAULT ''")
                    }
                    if ("binanceInfo" !in cols) {
                        db.execSQL("ALTER TABLE `local_business_profile` ADD COLUMN `binanceInfo` TEXT NOT NULL DEFAULT ''")
                    }
                }
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_sales")
                if (cols.isNotEmpty()) {
                    if ("bsRateType" !in cols) {
                        db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `bsRateType` TEXT")
                    }
                    if ("bsRateValue" !in cols) {
                        db.execSQL("ALTER TABLE `local_sales` ADD COLUMN `bsRateValue` REAL")
                    }
                }
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val cols = getTableColumns(db, "local_business_profile")
                if (cols.isNotEmpty()) {
                    if ("savedMapsUrl" !in cols) {
                        db.execSQL("ALTER TABLE `local_business_profile` ADD COLUMN `savedMapsUrl` TEXT NOT NULL DEFAULT ''")
                    }
                    if ("savedLocationLabel" !in cols) {
                        db.execSQL("ALTER TABLE `local_business_profile` ADD COLUMN `savedLocationLabel` TEXT NOT NULL DEFAULT ''")
                    }
                }
            }
        }

        fun getInstance(context: Context): RepuestoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RepuestoDatabase::class.java,
                    "repuestotrack_local.db"
                ).addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
