package com.example

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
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
import com.example.data.PhotoStorage
import com.example.data.SessionPhase
import com.example.data.TimeProvider
import com.example.ui.ContinueUiState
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
            .allowMainThreadQueries()
            .build()
            .also { activeDb = it }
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

        // Render home screen directly with the 30-day gap state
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
        // First process instance starts a 2-minute on-ramp timer
        val dbFirst = openFileBackedDb()
        val repoFirst = ContinueRepository(dbFirst, clock)
        repoFirst.ensureInitialized()

        repoFirst.startOnRamp(ContinueRepository.SAMPLE_GUITAR_ID)
        assertEquals(120L, repoFirst.activeSession.first()!!.onRampRemainingSeconds(clock.currentMs))

        // 75 seconds pass while app is closed / process restarted
        clock.currentMs += 75_000L

        // Second process instance opens the exact same Room database file
        val dbRestarted = openFileBackedDb()
        val repoRestarted = ContinueRepository(dbRestarted, clock)
        val restoredOnRamp = repoRestarted.activeSession.first()
        assertNotNull(restoredOnRamp)
        assertEquals(ContinueRepository.SAMPLE_GUITAR_ID, restoredOnRamp!!.slotId)
        assertEquals(SessionPhase.ON_RAMP, restoredOnRamp.phase)
        assertEquals(45L, restoredOnRamp.onRampRemainingSeconds(clock.currentMs))

        // User taps Keep going, then 90 more seconds pass across another restart
        repoRestarted.transitionToKeepGoing()
        clock.currentMs += 90_000L

        val dbThird = openFileBackedDb()
        val repoThird = ContinueRepository(dbThird, clock)
        val restoredKeepGoing = repoThird.activeSession.first()
        assertNotNull(restoredKeepGoing)
        assertEquals(SessionPhase.KEEP_GOING, restoredKeepGoing!!.phase)
        assertEquals(165L, restoredKeepGoing.elapsedActiveMs(clock.currentMs) / 1000L)

        // Save and leave records exact timed duration and clears active session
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

        // Create a custom slot, save an entry, and attach a simulated local photo file name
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

        // Export versioned JSON and verify photos are explicitly excluded
        val exportedJson = repo.exportBackupJson()
        assertFalse(exportedJson.contains("slot_sketch_local.jpg"))
        val parsed = BackupJsonCodec.decode(exportedJson)
        assertTrue(parsed is BackupParseResult.Success)
        val payload = (parsed as BackupParseResult.Success).payload
        assertEquals(BackupPayload.FORMAT_ID, payload.format)
        assertEquals(BackupPayload.CURRENT_SCHEMA_VERSION, payload.schemaVersion)
        assertFalse(payload.includesPhotos)

        // Re-import into the same DB twice -> zero duplicates, local photo path preserved
        val sameDbImport1 = repo.importBackupJson(exportedJson).getOrThrow()
        assertEquals(0, sameDbImport1.slotsAdded)
        assertEquals(0, sameDbImport1.recordsAdded)
        assertEquals(expectedRecordCount, sameDbImport1.recordsSkipped)
        assertEquals(expectedSlotCount, repo.allSlots.first().size)
        assertEquals(expectedRecordCount, repo.allRecords.first().size)
        assertEquals("slot_sketch_local.jpg", db.continueDao().getSlotById(custom.id)!!.photoFileName)

        // Import into a completely fresh empty DB -> exact restoration
        val freshDbFile = File(context.cacheDir, "continue_fresh_${System.nanoTime()}.db")
        val freshDb = Room.databaseBuilder(context, ContinueDatabase::class.java, freshDbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        try {
            val freshRepo = ContinueRepository(freshDb, clock)
            val freshImport1 = freshRepo.importBackupJson(exportedJson).getOrThrow()
            assertEquals(expectedSlotCount, freshImport1.slotsAdded)
            assertEquals(expectedRecordCount, freshImport1.recordsAdded)
            assertEquals(0, freshImport1.recordsSkipped)

            // Re-import the exact same file a second time -> zero duplicates
            val freshImport2 = freshRepo.importBackupJson(exportedJson).getOrThrow()
            assertEquals(0, freshImport2.slotsAdded)
            assertEquals(0, freshImport2.recordsAdded)
            assertEquals(expectedRecordCount, freshImport2.recordsSkipped)
            assertEquals(expectedSlotCount, freshRepo.allSlots.first().size)
            assertEquals(expectedRecordCount, freshRepo.allRecords.first().size)
        } finally {
            freshDb.close()
            freshDbFile.delete()
        }

        // Unsupported backup schema version is rejected cleanly
        val badVersion = exportedJson.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")
        val badResult = repo.importBackupJson(badVersion)
        assertTrue(badResult.isFailure)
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
    fun manifestRequestsNoNetworkPermission() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Continue", appName)

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = pkgInfo.requestedPermissions?.toList() ?: emptyList()
        assertFalse("Must not request INTERNET permission", permissions.contains("android.permission.INTERNET"))
        assertFalse(
            "Must not request ACCESS_NETWORK_STATE permission",
            permissions.contains("android.permission.ACCESS_NETWORK_STATE")
        )
    }
}
