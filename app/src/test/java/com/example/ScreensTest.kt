package com.example

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.remind.Reminders
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Walks through the app the way a thumb would, and paints every screen into app/build/sheets. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class ScreensTest {
    @get:Rule val r = createEmptyComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val repo by lazy { ContinueRepository(ContinueDatabase.getInstance(app)) }
    private var scenario: ActivityScenario<MainActivity>? = null
    private val gym = ContinueRepository.GYM_ID

    @Before fun seed(): Unit = runBlocking {
        org.robolectric.shadows.ShadowLog.stream = System.out
        repo.ensureInitialized()
        repo.dao.sets().forEach { repo.dao.deleteSet(it.id) }
        repo.dao.slots().forEach { repo.dao.updateSlot(it.copy(goAtEpochMs = null, goSetId = null, lastSavedAtEpochMs = null)) }
        repo.dao.records().forEach { repo.dao.deleteRecord(it.id) }
        repo.dao.reminders().forEach { repo.dao.deleteReminder(it.id) }
        repo.changeSettings { it.copy(nightAmberMode = false) }
    }

    @After fun close() { scenario?.close() }

    private fun launch(intent: Intent = Intent(app, MainActivity::class.java)) { scenario = ActivityScenario.launch(intent) }

    private fun shot(name: String) {
        Thread.sleep(250)
        r.waitForIdle()
        scenario!!.onActivity { activity ->
            val root = activity.window.decorView
            val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            File("build/sheets").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun wait(tag: String) = r.waitUntil(10_000) { r.onAllNodesWithTag(tag, true).fetchSemanticsNodes().isNotEmpty() }
    private fun waitText(text: String) = r.waitUntil(10_000) { r.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(tag: String) { wait(tag); r.onNodeWithTag(tag).performClick(); r.waitForIdle() }
    private fun gone(text: String) = assertTrue(r.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    private fun eventually(check: suspend () -> Boolean) = r.waitUntil(10_000) { r.waitForIdle(); runBlocking { check() } }

    private fun picture(name: String, top: Int, bottom: Int, w: Int = 720, h: Int = 1280): Uri {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        Canvas(b).apply {
            drawPaint(paint)
            paint.shader = null; paint.color = 0xFFFFE9B0.toInt()
            drawCircle(w * 0.6f, h * 0.3f, w * 0.18f, paint)
        }
        val file = File(app.cacheDir, "$name.png")
        file.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    @Test fun textSetFromHomeToEnding() {
        runBlocking { repo.createSet(gym, listOf("You take the jacket off before the group photo." to null, "Second part, a little longer than the first." to null, "THE ENDING" to null)) }
        launch()
        wait("play_$gym"); shot("home")
        tap("play_$gym"); waitText("jacket"); shot("viewer-text")
        tap("not_yet"); waitText("YOU SURE"); waitText("Second part"); waitText("ending unlocks"); gone("THE ENDING"); shot("viewer-text-2")
        tap("lets_go")
        eventually { repo.dao.slot(gym)!!.goAtEpochMs != null }
        wait("did_$gym"); waitText("ending is waiting"); shot("home-waiting")
        tap("did_$gym"); waitText("THE ENDING"); shot("ending")
        tap("note"); wait("stopped"); shot("note")
        r.onNodeWithTag("stopped").performTextInput("bench, three sets")
        tap("save_note")
        eventually { repo.dao.slot(gym)!!.lastDid == "bench, three sets" }
        wait("play_$gym")
    }

    @Test fun sayingNoToEverythingCloses() {
        runBlocking { repo.createSet(gym, listOf("a1" to null, "a2" to null, "a3" to null, "a4" to null)) }
        launch()
        tap("play_$gym"); tap("not_yet"); tap("not_yet"); waitText("REALLY?"); waitText("a3")
        tap("not_yet")
        wait("slot_$gym"); gone("a4")
        runBlocking { assertNull(repo.dao.slot(gym)!!.goAtEpochMs) }
    }

    @Test fun noCardsStillWorks() {
        launch()
        tap("play_$gym"); wait("lets_go"); waitText("Cap on"); shot("viewer-empty")
        tap("lets_go"); tap("did_$gym"); waitText("Good."); tap("done_close"); wait("play_$gym")
    }

    @Test fun sharedImagesBecomeASet() {
        val uris = arrayListOf(
            picture("one", 0xFF20304A.toInt(), 0xFFC9683F.toInt()), picture("two", 0xFF402040.toInt(), 0xFF907050.toInt()),
            picture("wide", 0xFF205040.toInt(), 0xFF90A060.toInt(), 1280, 720)
        )
        launch(Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND_MULTIPLE).setType("image/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris))
        wait("share_$gym"); shot("share")
        tap("share_$gym"); wait("text_0")
        r.onNodeWithTag("text_0").performTextInput("A line over the picture.")
        eventually { repo.dao.setsFor(gym).single().parts[0].text == "A line over the picture." }
        shot("set")
        r.onNodeWithTag("parts").performScrollToIndex(3); wait("peek"); shot("set-ending")
        tap("set_done"); wait("slot_list"); shot("slot")
        tap("show_me"); wait("viewer_move"); shot("viewer-image")
        tap("not_yet"); shot("viewer-image-2"); tap("lets_go"); tap("did_$gym"); wait("done_close"); shot("ending-wide")
    }

    @Test fun pasteThenSave() {
        launch(Intent(app, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "one\n---\ntwo\n---\nlast\n===\nalone"))
        wait("save_paste"); shot("paste"); gone("last")
        tap("save_paste")
        eventually { repo.dao.setsFor(gym).map { it.parts.size }.sorted() == listOf(1, 3) }
        tap("add_paste"); wait("paste_field"); shot("paste-empty")
    }

    @Test fun writeDeleteAndEmptyCardsVanish() {
        launch()
        tap("slot_$gym"); tap("add_write"); wait("text_0"); tap("set_done"); wait("add_write")
        eventually { repo.dao.sets().isEmpty() }
        tap("add_write"); wait("text_0"); r.onNodeWithTag("text_0").performTextInput("mine"); tap("set_done")
        eventually { repo.dao.sets().singleOrNull()?.parts?.single()?.text == "mine" }
        tap("show_me"); wait("viewer_move"); waitText("mine")
        r.onNodeWithContentDescription("Kill this card").performClick(); tap("confirm")
        eventually { repo.dao.sets().isEmpty() }
    }

    @Test fun tappingAReminderOpensItsSlot() {
        runBlocking { repo.createSet(ContinueRepository.GUITAR_ID, listOf("strings" to null)) }
        launch(Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_SLOT).setData(Uri.fromParts("continue", ContinueRepository.GUITAR_ID, null)))
        waitText("strings"); waitText("GUITAR")
    }

    @Test fun theOtherPagesAndNight() {
        runBlocking {
            repo.didIt(gym)
            repo.createSlot("Essay", "notebook", "Open the notebook.", "", "")
            repo.dao.putReminder(ReminderEntity("t1", gym, 7 * 60 + 30, 31)); repo.dao.putReminder(ReminderEntity("t2", gym, 18 * 60, enabled = false))
            repo.createSet(gym, listOf("A night card." to null))
        }
        launch()
        tap("slot_$gym"); wait("reminder"); shot("slot-reminders")
        r.onNodeWithContentDescription("History").performClick(); Thread.sleep(300); shot("history")
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        r.waitForIdle()
        scenario!!.close(); launch()
        tap("nav_slots"); Thread.sleep(300); shot("slots"); scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tap("nav_settings"); wait("night"); shot("settings"); tap("night"); eventually { repo.currentSettings().nightAmberMode }; shot("settings-night")
        tap("back"); wait("play_$gym"); shot("home-night"); tap("slot_$gym"); shot("slot-night");
        scenario!!.close(); launch(); tap("play_$gym"); waitText("A night card."); shot("viewer-night")
    }
}
