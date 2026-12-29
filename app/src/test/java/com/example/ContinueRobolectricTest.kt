package com.example

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupJsonCodec
import com.example.data.BackupParseResult
import com.example.data.BackupPayload
import com.example.data.ContinueDatabase
import com.example.data.ContinueRepository
import com.example.data.GapCalculator
import com.example.data.OverviewSortMode
import com.example.data.PhotoStorage
import com.example.data.SessionPhase
import com.example.data.TimeProvider
import com.example.ui.ContinueUiState
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SaveSlotScreen
import com.example.ui.theme.ContinueTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

private class FakeTimeProvider(var currentMs: Long) : TimeProvider {
    override fun nowEpochMs(): Long = currentMs
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ContinueRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var clock: FakeTimeProvider
    private var activeDb: ContinueDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Application>()
        dbFile = File(context.cacheDir, "continue_test_${System.nanoTime()}.db")
        clock = FakeTimeProvider(1_767_000_000_000L) // Fixed deterministic baseline
    }

    @After
    fun tearDown() {
        activeDb?.close()
        dbFile.delete()
        File("${dbFile.absolutePath}-wal").delete()
        File("${dbFile.absolutePath}-shm").delete()
    }

    private fun openFileBackedDb(): ContinueDatabase {
        activeDb?.close()
        return Room.databaseBuilder(context, ContinueDatabase::class.java, dbFile.absolutePath)
            .addMigrations(ContinueDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
            .also { activeDb = it }
    }

    @Test
    fun overviewLanding_showsAllSampleSlotsAndPhotoBadge() {
        runBlocking {
            val db = openFileBackedDb()
            val repo = ContinueRepository(db, clock)
            repo.ensureInitialized()

            repo.setSlotPhoto(ContinueRepository.SAMPLE_GUITAR_ID, "local_guitar_ref.jpg")
            val slots = repo.activeSlots.first()
            val state = ContinueUiState(
                isLoading = false,
                allSlots = slots,
                activeSlots = slots,
                nowEpochMs = clock.currentMs
            )

            composeTestRule.setContent {
                ContinueTheme(nightAmberMode = false) {
                    OverviewScreen(
                        state = state,
                        onOpenSlot = {},
                        onQuickResume = {},
                        onReturnToActiveTimer = {},
                        onSetSortMode = {},
                        onCreateSlot = {},
                        onNavigate = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithText("03 SLOTS · v1.1 · OFFLINE").assertIsDisplayed()
            composeTestRule.onNodeWithText("Writing").assertIsDisplayed()
            composeTestRule.onNodeWithText("Guitar").assertIsDisplayed()
            composeTestRule.onNodeWithText("Gym").assertIsDisplayed()
            composeTestRule.onNodeWithTag(
                "overview_photo_badge_${ContinueRepository.SAMPLE_GUITAR_ID}",
                useUnmergedTree = true
            ).assertIsDisplayed()
            composeTestRule.onNodeWithTag(
                "overview_easy_badge_${ContinueRepository.SAMPLE_WRITING_ID}",
                useUnmergedTree = true
            ).assertIsDisplayed()
        }
    }

    @Test
    fun overviewSortingAndManualReorder_persistCleanly() = runBlocking {
        val db = openFileBackedDb()
        val repo = ContinueRepository(db, clock)
        repo.ensureInitialized()

        // Default manual order: Writing (0), Guitar (1), Gym (2)
        val before = repo.activeSlots.first().map { it.title }
        assertEquals(listOf("Writing", "Guitar", "Gym"), before)

        // Move Gym up one spot -> Writing, Gym, Guitar
        assertTrue(repo.moveActiveSlot(ContinueRepository.SAMPLE_GYM_ID, -1))
        val afterMove = repo.activeSlots.first().map { it.title }
        assertEquals(listOf("Writing", "Gym", "Guitar"), afterMove)

        val slots = repo.activeSlots.first()
        val settingsRecent = repo.settings.first().copy(overviewSortMode = OverviewSortMode.RECENT)
        val recentOrder = ContinueUiState(
            isLoading = false,
            allSlots = slots,
            activeSlots = slots,
            settings = settingsRecent,
            nowEpochMs = clock.currentMs
        ).sortedActiveSlots.map { it.title }
        // Seeded times: Guitar (1d ago), Gym (2d ago), Writing (4d ago)
        assertEquals(listOf("Guitar", "Gym", "Writing"), recentOrder)

        val settingsQuiet = repo.settings.first().copy(overviewSortMode = OverviewSortMode.QUIET)
        val quietOrder = ContinueUiState(
            isLoading = false,
            allSlots = slots,
            activeSlots = slots,
            settings = settingsQuiet,
            nowEpochMs = clock.currentMs
        ).sortedActiveSlots.map { it.title }
        assertEquals(listOf("Writing", "Gym", "Guitar"), quietOrder)
    }

    @Test
    fun roomMigration1To2_preservesExistingDataAndAddsDefaults() = runBlocking {
        // Build a real v1 SQLite database matching Continue v1.0 schema
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `slots` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `iconKey` TEXT NOT NULL,
                `lastDid` TEXT NOT NULL,
                `nextMove` TEXT NOT NULL,
                `easiestAction` TEXT NOT NULL,
                `photoFileName` TEXT,
                `lastSavedAtEpochMs` INTEGER,
                `totalSessions` INTEGER NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `sortOrder` INTEGER NOT NULL,
                `createdAtEpochMs` INTEGER NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `session_records` (
                `id` TEXT NOT NULL,
                `slotId` TEXT NOT NULL,
                `recordedAtEpochMs` INTEGER NOT NULL,
                `durationSeconds` INTEGER NOT NULL,
                `usedTimer` INTEGER NOT NULL,
                `whatIDid` TEXT NOT NULL,
                `nextMoveSet` TEXT NOT NULL,
                `easiestActionAtSave` TEXT NOT NULL,
                `wasReentryAfterGap` INTEGER NOT NULL,
                `gapDaysBeforeSession` INTEGER NOT NULL,
                `photoAttachedAtSave` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`slotId`) REFERENCES `slots`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_session_records_slotId` ON `session_records` (`slotId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_session_records_recordedAtEpochMs` ON `session_records` (`recordedAtEpochMs`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `active_session` (
                `id` INTEGER NOT NULL,
                `slotId` TEXT NOT NULL,
                `phase` TEXT NOT NULL,
                `startedAtEpochMs` INTEGER NOT NULL,
                `onRampStartedAtEpochMs` INTEGER NOT NULL,
                `keepGoingStartedAtEpochMs` INTEGER,
                `pausedAtEpochMs` INTEGER,
                `accumulatedPausedMs` INTEGER NOT NULL,
                `onRampDurationMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_settings` (
                `id` INTEGER NOT NULL,
                `selectedSlotId` TEXT,
                `gapThresholdDays` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO slots VALUES (
                'v1-slot', 'Writing', 'writing', 'Old note', 'Open blue notebook.', 'Write date.',
                'v1_photo.jpg', 1766000000000, 1, 0, 0, 1765000000000, 1766000000000
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            INSERT INTO session_records VALUES (
                'v1-rec', 'v1-slot', 1766000000000, 120, 1, 'Old note', 'Open blue notebook.',
                'Write date.', 0, 0, 1
            )
            """.trimIndent()
        )
        rawDb.execSQL("INSERT INTO app_settings VALUES (1, 'v1-slot', 5)")
        rawDb.version = 1
        rawDb.close()

        // Reopen with Room v2 + MIGRATION_1_2
        val migratedDb = openFileBackedDb()
        val slot = migratedDb.continueDao().getSlotById("v1-slot")
        assertNotNull(slot)
        assertEquals("v1_photo.jpg", slot!!.photoFileName)
        assertEquals(1, migratedDb.continueDao().countRecordsForSlot("v1-slot"))

        val settings = migratedDb.continueDao().getSettingsOnce()!!
        assertEquals(5, settings.gapThresholdDays)
        assertEquals("v1-slot", settings.selectedSlotId)
        assertFalse(settings.nightAmberMode)
        assertTrue(settings.onRampChimeEnabled)
        assertEquals(OverviewSortMode.MANUAL, settings.overviewSortMode)
        assertNull(settings.lastExportedAtEpochMs)
    }

    @Test
    fun preferencesAndBackupTimestamp_persistAcrossRestart() = runBlocking {
        val db = openFileBackedDb()
        val repo = ContinueRepository(db, clock)
        repo.ensureInitialized()

        repo.setNightAmberMode(true)
        repo.setOnRampChimeEnabled(false)
        repo.setOverviewSortMode(OverviewSortMode.QUIET)
        val exportTs = repo.recordSuccessfulExport()

        val reopened = openFileBackedDb()
        val settings = reopened.continueDao().getSettingsOnce()!!
        assertTrue(settings.nightAmberMode)
        assertFalse(settings.onRampChimeEnabled)
        assertEquals(OverviewSortMode.QUIET, settings.overviewSortMode)
        assertEquals(exportTs, settings.lastExportedAtEpochMs)
    }

    @Test
    fun simulated30DayGap_surfacesEasiestReentryAndNeverResetsProgress() = runBlocking {
        val db = openFileBackedDb()
        val repo = ContinueRepository(db, clock)
        repo.ensureInitialized()

        // Confirm editable sample slots for Guitar, Gym, and Writing exist
        val initialSlots = repo.allSlots.first()
        assertEquals(3, initialSlots.size)
        val writing = initialSlots.first { it.title == "Writing" }
        assertTrue(writing.nextMove.contains("Open the blue notebook. Read the two lines above the fold."))

        // Save a session today
        val firstSave = repo.saveSessionAndLeave(
            slotId = writing.id,
            whatIDid = "Wrote two paragraphs.",
            nextMove = "Open the blue notebook. Read the two lines above the fold."
        )
        assertNotNull(firstSave)
        val afterFirstSave = db.continueDao().getSlotById(writing.id)!!
        val countBeforeGap = afterFirstSave.totalSessions
        assertEquals(2, countBeforeGap)

        // Advance clock by 30 full days
        clock.currentMs += 30L * GapCalculator.MILLIS_PER_DAY
        val elapsedDays = GapCalculator.fullDaysElapsed(afterFirstSave.lastSavedAtEpochMs, clock.currentMs)
        assertEquals(30, elapsedDays)
        assertTrue(GapCalculator.isGapReentry(afterFirstSave.lastSavedAtEpochMs, clock.currentMs, thresholdDays = 3))
        assertFalse(GapCalculator.isGapReentry(afterFirstSave.lastSavedAtEpochMs, clock.currentMs, thresholdDays = 31))

        // Render slot detail screen directly with the 30-day gap state
        val state = ContinueUiState(
            isLoading = false,
            activeSlots = listOf(afterFirstSave),
            allSlots = listOf(afterFirstSave),
            selectedSlot = afterFirstSave,
            nowEpochMs = clock.currentMs
        )
        composeTestRule.setContent {
            ContinueTheme {
                SaveSlotScreen(
                    state = state,
                    photoStorage = PhotoStorage(context),
                    onResume = {},
                    onKeepGoing = {},
                    onTogglePause = {},
                    onCancelTimer = {},
                    onSaveAndLeave = {},
                    onPrevSlot = {},
                    onNextSlot = {},
                    onPickPhoto = {},
                    onOpenPhotoViewer = {},
                    onNavigate = {},
                    onCreateSlot = {},
                    onEditSlot = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lcd_gap_digits").assertIsDisplayed()
        composeTestRule.onNodeWithText("30d").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gap_reentry_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("easiest_action_primary_text").assertIsDisplayed()
        composeTestRule.onNodeWithText(afterFirstSave.easiestAction).assertIsDisplayed()

        // Complete a quick untimed re-entry save; history increments and records 30d gap calmly
        val reentryRecord = repo.saveSessionAndLeave(
            slotId = writing.id,
            whatIDid = "Opened the blue notebook for one line.",
            nextMove = "Finish the paragraph on page 15."
        )
        assertNotNull(reentryRecord)
        assertTrue(reentryRecord!!.wasReentryAfterGap)
        assertEquals(30, reentryRecord.gapDaysBeforeSession)
        assertFalse(reentryRecord.usedTimer)
        assertEquals(0L, reentryRecord.durationSeconds)

        val afterReentry = db.continueDao().getSlotById(writing.id)!!
        assertEquals(countBeforeGap + 1, afterReentry.totalSessions)
    }

    @Test
    fun appRestartMidTimer_restoresExactOnRampAndKeepGoingElapsedTime() = runBlocking {
        val dbFirst = openFileBackedDb()
        val repoFirst = ContinueRepository(dbFirst, clock)
        repoFirst.ensureInitialized()

        repoFirst.startOnRamp(ContinueRepository.SAMPLE_GUITAR_ID)
        assertEquals(120L, repoFirst.activeSession.first()!!.onRampRemainingSeconds(clock.currentMs))

        clock.currentMs += 75_000L

        val dbRestarted = openFileBackedDb()
        val repoRestarted = ContinueRepository(dbRestarted, clock)
        val restoredOnRamp = repoRestarted.activeSession.first()
        assertNotNull(restoredOnRamp)
        assertEquals(ContinueRepository.SAMPLE_GUITAR_ID, restoredOnRamp!!.slotId)
        assertEquals(SessionPhase.ON_RAMP, restoredOnRamp.phase)
        assertEquals(45L, restoredOnRamp.onRampRemainingSeconds(clock.currentMs))

        repoRestarted.transitionToKeepGoing()
        clock.currentMs += 90_000L

        val dbThird = openFileBackedDb()
        val repoThird = ContinueRepository(dbThird, clock)
        val restoredKeepGoing = repoThird.activeSession.first()
        assertNotNull(restoredKeepGoing)
        assertEquals(SessionPhase.KEEP_GOING, restoredKeepGoing!!.phase)
        assertEquals(165L, restoredKeepGoing.elapsedActiveMs(clock.currentMs) / 1000L)

        val savedRecord = repoThird.saveSessionAndLeave(
            slotId = ContinueRepository.SAMPLE_GUITAR_ID,
            whatIDid = "Switched Em to G cleanly.",
            nextMove = "Play the same four bars with a metronome at 72 bpm."
        )
        assertNotNull(savedRecord)
        assertTrue(savedRecord!!.usedTimer)
        assertEquals(165L, savedRecord.durationSeconds)
        assertNull(repoThird.activeSession.first())
    }

    @Test
    fun exportAndReimportVersionedJson_createsZeroDuplicatesAndExcludesPhotos() = runBlocking {
        val db = openFileBackedDb()
        val repo = ContinueRepository(db, clock)
        repo.ensureInitialized()

        val custom = repo.createSlot(
            title = "Sketchbook",
            iconKey = "sketch",
            nextMove = "Draw one coffee mug outline in pen.",
            easiestAction = "Uncap the pen and draw a single circle."
        )
        repo.setSlotPhoto(custom.id, "slot_sketch_local.jpg")
        repo.saveSessionAndLeave(
            slotId = custom.id,
            whatIDid = "Drew the mug handle.",
            nextMove = "Shade the shadow beneath the mug."
        )

        val expectedSlotCount = repo.allSlots.first().size
        val expectedRecordCount = repo.allRecords.first().size

        val exportedJson = repo.exportBackupJson()
        assertFalse(exportedJson.contains("slot_sketch_local.jpg"))
        val parsed = BackupJsonCodec.decode(exportedJson)
        assertTrue(parsed is BackupParseResult.Success)
        val payload = (parsed as BackupParseResult.Success).payload
        assertEquals(BackupPayload.FORMAT_ID, payload.format)
        assertEquals(BackupPayload.CURRENT_SCHEMA_VERSION, payload.schemaVersion)
        assertFalse(payload.includesPhotos)

        val sameDbImport1 = repo.importBackupJson(exportedJson).getOrThrow()
        assertEquals(0, sameDbImport1.slotsAdded)
        assertEquals(0, sameDbImport1.recordsAdded)
        assertEquals(expectedRecordCount, sameDbImport1.recordsSkipped)
        assertEquals("slot_sketch_local.jpg", db.continueDao().getSlotById(custom.id)!!.photoFileName)

        val freshDbFile = File(context.cacheDir, "continue_fresh_${System.nanoTime()}.db")
        val freshDb = Room.databaseBuilder(context, ContinueDatabase::class.java, freshDbFile.absolutePath)
            .addMigrations(ContinueDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val freshRepo = ContinueRepository(freshDb, clock)
            val freshImport1 = freshRepo.importBackupJson(exportedJson).getOrThrow()
            assertEquals(expectedSlotCount, freshImport1.slotsAdded)
            assertEquals(expectedRecordCount, freshImport1.recordsAdded)
            assertEquals(0, freshImport1.recordsSkipped)

            val freshImport2 = freshRepo.importBackupJson(exportedJson).getOrThrow()
            assertEquals(0, freshImport2.slotsAdded)
            assertEquals(0, freshImport2.recordsAdded)
            assertEquals(expectedRecordCount, freshImport2.recordsSkipped)
        } finally {
            freshDb.close()
            freshDbFile.delete()
        }

        val badVersion = exportedJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        assertTrue(repo.importBackupJson(badVersion).isFailure)
    }

    @Test
    fun archiveAndRestore_preservesHistoryRecords() = runBlocking {
        val db = openFileBackedDb()
        val repo = ContinueRepository(db, clock)
        repo.ensureInitialized()

        val gymRecordsBefore = repo.allRecords.first().count { it.slotId == ContinueRepository.SAMPLE_GYM_ID }
        repo.archiveSlot(ContinueRepository.SAMPLE_GYM_ID)

        assertFalse(repo.activeSlots.first().any { it.id == ContinueRepository.SAMPLE_GYM_ID })
        assertEquals(gymRecordsBefore, repo.allRecords.first().count { it.slotId == ContinueRepository.SAMPLE_GYM_ID })

        repo.restoreSlot(ContinueRepository.SAMPLE_GYM_ID)
        assertTrue(repo.activeSlots.first().any { it.id == ContinueRepository.SAMPLE_GYM_ID })
        assertEquals(gymRecordsBefore, repo.allRecords.first().count { it.slotId == ContinueRepository.SAMPLE_GYM_ID })
    }

    @Test
    fun manifestRequestsNoNetworkOrVibratePermissionAndMatchesVersion11() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Continue", appName)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        assertEquals("1.1", pkgInfo.versionName)
        assertEquals(2L, pkgInfo.longVersionCode)

        val permissions = pkgInfo.requestedPermissions?.toList() ?: emptyList()
        assertFalse("Must not request INTERNET permission", permissions.contains("android.permission.INTERNET"))
        assertFalse(
            "Must not request ACCESS_NETWORK_STATE permission",
            permissions.contains("android.permission.ACCESS_NETWORK_STATE")
        )
        assertFalse("Must not request VIBRATE permission", permissions.contains("android.permission.VIBRATE"))
    }
}
