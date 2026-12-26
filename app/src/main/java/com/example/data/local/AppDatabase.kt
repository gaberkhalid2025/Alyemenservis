package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatChannelRoomEntity::class,
        ChatMessageRoomEntity::class,
        BookingRoomEntity::class,
        InstantRequestRoomEntity::class,
        RequestOfferRoomEntity::class,
        CatalogItemEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun bookingDao(): BookingDao
    abstract fun requestDao(): RequestDao
    abstract fun offerDao(): OfferDao
    abstract fun catalogDao(): CatalogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private fun tableExists(
            db: androidx.sqlite.db.SupportSQLiteDatabase,
            tableName: String
        ): Boolean {
            return db.query(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tableName)
            ).use { cursor -> cursor.moveToFirst() }
        }

        private fun ensureColumnExists(
            db: androidx.sqlite.db.SupportSQLiteDatabase,
            tableName: String,
            columnName: String,
            columnDefinition: String
        ) {
            if (!tableExists(db, tableName)) return
            var exists = false
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx) == columnName) {
                        exists = true
                        break
                    }
                }
            }
            if (!exists) {
                try {
                    db.execSQL("ALTER TABLE `$tableName` ADD COLUMN `$columnName` $columnDefinition")
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warnHandled("AppDatabase", e)
                    runCatching {
                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                    }
                    throw e
                }
            }
        }

        private fun ensureAllColumns(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            val tableColumns = mapOf(
                "chat_channels" to listOf(
                    "title" to "TEXT NOT NULL DEFAULT ''",
                    "type" to "TEXT NOT NULL DEFAULT 'DIRECT'",
                    "participantsJson" to "TEXT NOT NULL DEFAULT '[]'",
                    "lastMessage" to "TEXT NOT NULL DEFAULT ''",
                    "lastMessageTime" to "INTEGER NOT NULL DEFAULT 0",
                    "lastMessageSenderId" to "TEXT NOT NULL DEFAULT ''",
                    "unreadCountJson" to "TEXT NOT NULL DEFAULT '{}'",
                    "syncStatus" to "TEXT NOT NULL DEFAULT 'SYNCED'",
                    "updatedAt" to "INTEGER NOT NULL DEFAULT 0"
                ),
                "chat_messages" to listOf(
                    "channelId" to "TEXT NOT NULL DEFAULT ''",
                    "senderId" to "TEXT NOT NULL DEFAULT ''",
                    "senderName" to "TEXT NOT NULL DEFAULT ''",
                    "senderPhoto" to "TEXT NOT NULL DEFAULT ''",
                    "message" to "TEXT NOT NULL DEFAULT ''",
                    "mediaType" to "TEXT NOT NULL DEFAULT 'TEXT'",
                    "mediaUrl" to "TEXT NOT NULL DEFAULT ''",
                    "status" to "TEXT NOT NULL DEFAULT 'SENT'",
                    "isEncrypted" to "INTEGER NOT NULL DEFAULT 0",
                    "timestamp" to "INTEGER NOT NULL DEFAULT 0",
                    "syncStatus" to "TEXT NOT NULL DEFAULT 'SYNCED'"
                ),
                "bookings" to listOf(
                    "customerName" to "TEXT NOT NULL DEFAULT ''",
                    "customerPhone" to "TEXT NOT NULL DEFAULT ''",
                    "customerArea" to "TEXT NOT NULL DEFAULT ''",
                    "serviceType" to "TEXT NOT NULL DEFAULT ''",
                    "providerId" to "TEXT NOT NULL DEFAULT ''",
                    "providerName" to "TEXT NOT NULL DEFAULT ''",
                    "dateString" to "TEXT NOT NULL DEFAULT ''",
                    "timeString" to "TEXT NOT NULL DEFAULT ''",
                    "status" to "TEXT NOT NULL DEFAULT 'PENDING'",
                    "pinCode" to "TEXT NOT NULL DEFAULT ''",
                    "bookingNumber" to "TEXT NOT NULL DEFAULT ''",
                    "totalAmount" to "REAL NOT NULL DEFAULT 0.0",
                    "advancePayment" to "REAL NOT NULL DEFAULT 0.0",
                    "paymentStatus" to "TEXT NOT NULL DEFAULT ''",
                    "scheduledAt" to "INTEGER NOT NULL DEFAULT 0",
                    "createdAt" to "INTEGER NOT NULL DEFAULT 0",
                    "updatedAt" to "INTEGER NOT NULL DEFAULT 0"
                ),
                "instant_requests" to listOf(
                    "requestCode" to "TEXT NOT NULL DEFAULT ''",
                    "secretPin" to "TEXT NOT NULL DEFAULT ''",
                    "userId" to "TEXT NOT NULL DEFAULT ''",
                    "userName" to "TEXT NOT NULL DEFAULT ''",
                    "userPhone" to "TEXT NOT NULL DEFAULT ''",
                    "userCity" to "TEXT NOT NULL DEFAULT ''",
                    "serviceTitle" to "TEXT NOT NULL DEFAULT ''",
                    "description" to "TEXT NOT NULL DEFAULT ''",
                    "status" to "TEXT NOT NULL DEFAULT 'OPEN'",
                    "acceptedPrice" to "REAL NOT NULL DEFAULT 0.0",
                    "createdAt" to "INTEGER NOT NULL DEFAULT 0",
                    "expiresAt" to "INTEGER NOT NULL DEFAULT 0",
                    "offersCount" to "INTEGER NOT NULL DEFAULT 0"
                ),
                "request_offers" to listOf(
                    "requestId" to "TEXT NOT NULL DEFAULT ''",
                    "requestCode" to "TEXT NOT NULL DEFAULT ''",
                    "technicianId" to "TEXT NOT NULL DEFAULT ''",
                    "technicianName" to "TEXT NOT NULL DEFAULT ''",
                    "technicianPhone" to "TEXT NOT NULL DEFAULT ''",
                    "price" to "REAL NOT NULL DEFAULT 0.0",
                    "estimatedArrivalTime" to "TEXT NOT NULL DEFAULT ''",
                    "status" to "TEXT NOT NULL DEFAULT 'PENDING'",
                    "createdAt" to "INTEGER NOT NULL DEFAULT 0"
                )
            )
            for ((table, cols) in tableColumns) {
                for ((col, def) in cols) {
                    ensureColumnExists(db, table, col, def)
                }
            }
        }

        private fun ensureAllIndices(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            val statements = listOf(
                "CREATE INDEX IF NOT EXISTS `index_chat_channels_lastMessageTime` ON `chat_channels` (`lastMessageTime`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_channels_updatedAt` ON `chat_channels` (`updatedAt`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_channels_syncStatus` ON `chat_channels` (`syncStatus`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_channelId` ON `chat_messages` (`channelId`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_timestamp` ON `chat_messages` (`timestamp`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_senderId` ON `chat_messages` (`senderId`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_status` ON `chat_messages` (`status`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_syncStatus` ON `chat_messages` (`syncStatus`)",
                "CREATE INDEX IF NOT EXISTS `index_chat_messages_channelId_timestamp` ON `chat_messages` (`channelId`, `timestamp`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_providerId` ON `bookings` (`providerId`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_customerPhone` ON `bookings` (`customerPhone`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_status` ON `bookings` (`status`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_createdAt` ON `bookings` (`createdAt`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_scheduledAt` ON `bookings` (`scheduledAt`)",
                "CREATE INDEX IF NOT EXISTS `index_bookings_providerId_status` ON `bookings` (`providerId`, `status`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_userId` ON `instant_requests` (`userId`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_userPhone` ON `instant_requests` (`userPhone`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_userCity` ON `instant_requests` (`userCity`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_status` ON `instant_requests` (`status`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_createdAt` ON `instant_requests` (`createdAt`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_expiresAt` ON `instant_requests` (`expiresAt`)",
                "CREATE INDEX IF NOT EXISTS `index_instant_requests_requestCode` ON `instant_requests` (`requestCode`)",
                "CREATE INDEX IF NOT EXISTS `index_request_offers_requestId` ON `request_offers` (`requestId`)",
                "CREATE INDEX IF NOT EXISTS `index_request_offers_requestCode` ON `request_offers` (`requestCode`)",
                "CREATE INDEX IF NOT EXISTS `index_request_offers_technicianId` ON `request_offers` (`technicianId`)",
                "CREATE INDEX IF NOT EXISTS `index_request_offers_status` ON `request_offers` (`status`)",
                "CREATE INDEX IF NOT EXISTS `index_request_offers_createdAt` ON `request_offers` (`createdAt`)"
            )
            for (sql in statements) {
                try {
                    db.execSQL(sql)
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warnHandled("AppDatabase", e)
                    runCatching {
                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                    }
                }
            }
        }

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                ensureAllColumns(db)
                ensureAllIndices(db)
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                ensureAllColumns(db)
                ensureAllIndices(db)
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                ensureAllColumns(db)
                ensureAllIndices(db)
            }
        }

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `catalog_items` (
                        `key` TEXT NOT NULL PRIMARY KEY,
                        `section` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `normalizedName` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `cityId` TEXT NOT NULL,
                        `lat` REAL,
                        `lng` REAL,
                        `phone` TEXT,
                        `whatsapp` TEXT,
                        `address` TEXT,
                        `imageUrl` TEXT,
                        `isVerified` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `extraJson` TEXT
                    )
                    """.trimIndent()
                )
                val catalogIndices = listOf(
                    "CREATE INDEX IF NOT EXISTS `index_catalog_items_section_categoryId` ON `catalog_items` (`section`, `categoryId`)",
                    "CREATE INDEX IF NOT EXISTS `index_catalog_items_section_cityId` ON `catalog_items` (`section`, `cityId`)",
                    "CREATE INDEX IF NOT EXISTS `index_catalog_items_section_normalizedName` ON `catalog_items` (`section`, `normalizedName`)",
                    "CREATE INDEX IF NOT EXISTS `index_catalog_items_section_sortOrder` ON `catalog_items` (`section`, `sortOrder`)",
                    "CREATE INDEX IF NOT EXISTS `index_catalog_items_updatedAt` ON `catalog_items` (`updatedAt`)"
                )
                for (sql in catalogIndices) {
                    try {
                        db.execSQL(sql)
                    } catch (e: Exception) {
                        com.example.utils.SafeLog.warnHandled("AppDatabase", e)
                        runCatching {
                            com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                        }
                    }
                }
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "yemen_services_room_db"
                )
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
