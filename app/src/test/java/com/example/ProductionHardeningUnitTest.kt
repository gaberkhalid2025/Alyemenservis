package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AdminSettingsEntity
import com.example.data.BookingEntity
import com.example.data.local.AppDatabase
import com.example.data.repositories.BookingRepository
import com.example.data.repositories.ChatRepository
import com.example.data.repositories.InstantRequestRepository
import com.example.security.BookingSecurityHelper
import com.example.ui.AppScreens
import com.example.ui.MainViewModel
import com.example.ui.goBack
import com.example.ui.helpers.AppState
import com.example.ui.navigateToScreen
import com.example.ui.viewmodels.AdminViewModel
import com.example.ui.viewmodels.AuthViewModel
import com.example.ui.viewmodels.BookingViewModel
import com.example.ui.viewmodels.HomeViewModel
import com.example.ui.viewmodels.InstantRequestViewModel
import com.example.ui.viewmodels.SettingsViewModel
import com.example.utils.BookingStateMachine
import com.example.utils.SecureStorage
import com.example.utils.SecurityCryptoUtils
import com.example.utils.ValhallaTileDownloader
import com.example.utils.WalletManager
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionHardeningUnitTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:896795585945:android:fa9e452a045b811dca7708")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric123456")
                    .setProjectId("al-yemen-services")
                    .build()
            )
        }
    }

    @Test
    fun `AdminSettingsEntity defaults voiceCallsEnabled to false and disableVoiceCalls to true`() {
        val defaults = AdminSettingsEntity()
        assertFalse("voiceCallsEnabled must default to false", defaults.voiceCallsEnabled)
        assertTrue("disableVoiceCalls must default to true", defaults.disableVoiceCalls)
    }

    @Test
    fun `BookingStateMachine enforces valid transitions and 8 hour cancellation cutoff`() {
        assertTrue(BookingStateMachine.canTransition("PENDING", "ACCEPTED"))
        assertTrue(BookingStateMachine.canTransition("ACCEPTED", "IN_PROGRESS"))
        assertTrue(BookingStateMachine.canTransition("IN_PROGRESS", "COMPLETED"))
        assertTrue(BookingStateMachine.canTransition("COMPLETED", "PAID"))
        assertTrue(BookingStateMachine.canTransition("PAID", "CLOSED"))
        assertFalse(BookingStateMachine.canTransition("CANCELLED", "ACCEPTED"))
        assertFalse(BookingStateMachine.canTransition("COMPLETED", "PENDING"))

        val now = System.currentTimeMillis()
        val bookingSoon = BookingEntity(
            id = "b1",
            status = "PENDING",
            scheduledAt = now + (2 * 60 * 60 * 1000L)
        )
        assertFalse("Booking < 8 hours away must not be cancellable", BookingStateMachine.canCancel(bookingSoon))

        val bookingFuture = BookingEntity(
            id = "b2",
            status = "ACCEPTED",
            scheduledAt = now + (12 * 60 * 60 * 1000L)
        )
        assertTrue("Booking > 8 hours away in ACCEPTED state must be cancellable", BookingStateMachine.canCancel(bookingFuture))
    }

    @Test
    fun `BookingSecurityHelper hashes and verifies PIN with SHA-256`() {
        val pin = "4829"
        val hash = BookingSecurityHelper.hashPin(pin)
        assertTrue(BookingSecurityHelper.isSha256Hash(hash))
        assertNotEquals(pin, hash)
        assertTrue(BookingSecurityHelper.verifyPassword(pin, hash))
        assertFalse(BookingSecurityHelper.verifyPassword("0000", hash))
    }

    @Test
    fun `WalletManager rejects zero negative and fractional YER amounts`() = runBlocking {
        val wm = WalletManager(context)
        assertTrue(wm.deposit("wallet_777000111", 0.0, "YER").isFailure)
        assertTrue(wm.deposit("wallet_777000111", -100.0, "YER").isFailure)
        assertTrue(wm.deposit("wallet_777000111", 10.5, "YER").isFailure)
        assertTrue(wm.withdraw("wallet_777000111", -50.0, "YER").isFailure)
        assertTrue(wm.transfer("wallet_a", "wallet_a", 100.0, "YER").isFailure)
    }

    @Test
    fun `AppDatabase migrations ensure missing columns and indices on upgrade`() {
        val dbFile = File(context.cacheDir, "test_migration_v1.db").apply { delete() }
        val helper = object : SQLiteOpenHelper(context, dbFile.absolutePath, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `chat_channels` (`id` TEXT NOT NULL PRIMARY KEY)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `chat_messages` (`id` TEXT NOT NULL PRIMARY KEY)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `bookings` (`id` TEXT NOT NULL PRIMARY KEY)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `instant_requests` (`id` TEXT NOT NULL PRIMARY KEY)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `request_offers` (`id` TEXT NOT NULL PRIMARY KEY)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val rawDb = helper.writableDatabase
        rawDb.close()

        val supportConfig = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    AppDatabase.MIGRATION_1_2.migrate(db)
                    AppDatabase.MIGRATION_2_3.migrate(db)
                    AppDatabase.MIGRATION_3_4.migrate(db)
                    AppDatabase.MIGRATION_4_5.migrate(db)
                }
            })
            .build()
        val supportHelper = FrameworkSQLiteOpenHelperFactory().create(supportConfig)
        val migratedDb = supportHelper.writableDatabase
        val cols = mutableSetOf<String>()
        migratedDb.query("PRAGMA table_info(`bookings`)").use { cursor ->
            val idx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                cols.add(cursor.getString(idx))
            }
        }
        assertTrue("bookings must include scheduledAt after migration", cols.contains("scheduledAt"))
        assertTrue("bookings must include customerPhone after migration", cols.contains("customerPhone"))

        val catalogCols = mutableSetOf<String>()
        migratedDb.query("PRAGMA table_info(`catalog_items`)").use { cursor ->
            val idx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                catalogCols.add(cursor.getString(idx))
            }
        }
        assertTrue("catalog_items must include key after MIGRATION_4_5", catalogCols.contains("key"))
        assertTrue("catalog_items must include normalizedName after MIGRATION_4_5", catalogCols.contains("normalizedName"))
        assertTrue("catalog_items must include imageUrl after MIGRATION_4_5", catalogCols.contains("imageUrl"))
        migratedDb.close()
        dbFile.delete()
    }

    @Test
    fun `ValhallaTileDownloader computes deterministic SHA-256 and validates config json`() {
        val tmp = File(context.cacheDir, "sha_sample.bin").apply {
            writeBytes("yemen-valhalla-test".toByteArray())
        }
        val hash1 = ValhallaTileDownloader.computeFileSha256(tmp)
        val hash2 = ValhallaTileDownloader.computeFileSha256(tmp)
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        tmp.delete()

        val configJson = ValhallaTileDownloader.buildConfigJsonString(
            tileDirPath = "/data/user/0/com.alyemenservices/files/valhalla",
            tileExtractPath = "/data/user/0/com.alyemenservices/files/valhalla/valhalla_tiles.tar"
        )
        assertTrue(
            ValhallaTileDownloader.isValhallaConfigJsonValid(
                configJson,
                "/data/user/0/com.alyemenservices/files/valhalla",
                "/data/user/0/com.alyemenservices/files/valhalla/valhalla_tiles.tar"
            )
        )
    }

    @Test
    fun `MainViewModel restores navigation state via SavedStateHandle`() {
        val app = context.applicationContext as Application
        val appState = AppState()
        val handle = SavedStateHandle()
        val vm1 = MainViewModel(
            authViewModel = AuthViewModel(),
            homeViewModel = HomeViewModel(appState),
            bookingViewModel = BookingViewModel(BookingRepository(context), appState),
            adminViewModel = AdminViewModel(app, appState, SecureStorage(context)),
            settingsViewModel = SettingsViewModel(appState),
            instantRequestViewModel = InstantRequestViewModel(InstantRequestRepository(context), ChatRepository(context), appState),
            chatRepo = ChatRepository(context),
            appState = appState,
            walletManager = WalletManager(context),
            savedStateHandle = handle
        )
        vm1.selectedRequestId = "req_991"
        vm1.openDirectChat(targetUserId = "prov_777111222", targetUserName = "فني كهرباء")
        assertEquals(AppScreens.CHAT_DIRECT, vm1.currentScreen.value)

        val appState2 = AppState()
        val vm2 = MainViewModel(
            authViewModel = AuthViewModel(),
            homeViewModel = HomeViewModel(appState2),
            bookingViewModel = BookingViewModel(BookingRepository(context), appState2),
            adminViewModel = AdminViewModel(app, appState2, SecureStorage(context)),
            settingsViewModel = SettingsViewModel(appState2),
            instantRequestViewModel = InstantRequestViewModel(InstantRequestRepository(context), ChatRepository(context), appState2),
            chatRepo = ChatRepository(context),
            appState = appState2,
            walletManager = WalletManager(context),
            savedStateHandle = handle
        )
        assertEquals(AppScreens.CHAT_DIRECT, vm2.currentScreen.value)
        assertEquals("req_991", vm2.selectedRequestId)
        assertEquals("prov_777111222", vm2.targetChatUserId)
        assertTrue(vm2.goBack())
        assertEquals(AppScreens.USER_BROWSE, vm2.currentScreen.value)
    }

    @Test
    fun `SecurityCryptoUtils handles blank and unicode inputs cleanly`() {
        assertEquals("", SecurityCryptoUtils.encrypt(""))
        assertEquals("", SecurityCryptoUtils.decrypt(""))
        val msg = "بيانات محمية ١٢٣"
        assertEquals(msg, SecurityCryptoUtils.decrypt(SecurityCryptoUtils.encrypt(msg)))
    }

    @Test
    fun `AgoraVoiceManager hides voice calls from users when unlinked or disabled by admin`() {
        val defaultSettings = AdminSettingsEntity()
        assertFalse(com.example.utils.AgoraVoiceManager.isVoiceCallAvailableToUsers(defaultSettings))

        // Even if Firestore toggles flags on, VoIP stays hidden if Agora SDK / AGORA_APP_ID are not linked
        val enabledSettings = defaultSettings.copy(
            voiceCallsEnabled = true,
            disableVoiceCalls = false,
            showVoiceCallButton = true
        )
        assertFalse(com.example.utils.AgoraVoiceManager.isEngineLinked())
        assertFalse(com.example.utils.AgoraVoiceManager.isVoiceCallAvailableToUsers(enabledSettings))
    }

    @Test
    fun `DateFormatter and BookingUtils handle formatting and Arabic digits without java time`() {
        val ts = com.example.utils.DateFormatter.parseCustom("2026-12-20 14:30", "yyyy-MM-dd HH:mm")
        assertTrue(ts != null && ts > 0L)
        assertEquals("2026-12-20", com.example.utils.DateFormatter.formatDateDashUs(ts!!))
        assertEquals("20261220", com.example.utils.DateFormatter.formatDateKeyUs(ts))
        assertTrue(com.example.utils.DateFormatter.formatIsoUtc(ts).endsWith("Z"))

        val formattedArDate = com.example.utils.BookingUtils.formatBookingDate("٢٠٢٦/١٢/٢٠")
        assertTrue(formattedArDate.contains("2026") || formattedArDate.contains("٢٠٢٦"))

        val parsedArabicTime = com.example.utils.BookingUtils.parseScheduledTimestamp("٢٠٢٦-١٢-٢٠", "١٤:٣٠")
        assertEquals(ts, parsedArabicTime)
    }

    @Test
    fun `CompatBase64 and SecureHasher work reliably without API 26 Base64`() {
        val sample = byteArrayOf(0, 1, 2, -1, 42, 99, 127, -128)
        val encoded = com.example.utils.CompatBase64.encodeNoWrap(sample)
        org.junit.Assert.assertArrayEquals(sample, com.example.utils.CompatBase64.decode(encoded))

        val hash = com.example.utils.SecureHasher.hashPassword("YemenPass#2026")
        assertTrue(com.example.utils.SecureHasher.verifyPassword("YemenPass#2026", hash))
        assertFalse(com.example.utils.SecureHasher.verifyPassword("wrong", hash))
    }
}
