package com.example

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.remind.Reminders
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class StorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, ContinueDatabase::class.java).allowMainThreadQueries().build()
    private var time = 1_800_000_000_000L
    private val images = PhotoStorage(context, "test_cards", 2400)
    private val repo = ContinueRepository(db, object : TimeProvider { override fun nowEpochMs() = time }, images)
    private val gym = ContinueRepository.GYM_ID

    @Before fun seed() = runBlocking { repo.ensureInitialized() }
    @After fun close() = db.close()

    private fun picture(name: String): String {
        val file = File(context.cacheDir, "$name.png")
        file.outputStream().use { Bitmap.createBitmap(90, 160, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return runBlocking { images.copyFromPickerUri(Uri.fromFile(file), name) }!!
    }

    @Test fun goAndComeBack() = runBlocking {
        val id = repo.createSet(gym, listOf("a" to null, "b" to null, "end" to null))
        repo.markShown(id)
        repo.go(gym, id)
        time += 3_600_000
        val (record, earned) = repo.didIt(gym)!!
        assertEquals("end", earned!!.ending!!.text)
        val slot = repo.dao.slot(gym)!!
        assertNull(slot.goAtEpochMs)
        assertEquals(time, slot.lastSavedAtEpochMs)

        repo.noteWhereIStopped(record.id, "", "")
        assertEquals("Cap on, shoes on.", repo.dao.slot(gym)!!.nextMove)
        repo.noteWhereIStopped(record.id, "three sets", "")
        repo.noteWhereIStopped(record.id, "", "bag by the door")
        assertEquals("three sets", repo.dao.slot(gym)!!.lastDid)
        assertEquals("bag by the door", repo.dao.slot(gym)!!.nextMove)
        assertNull("one ending per go", repo.didIt(gym)!!.second)
    }

    @Test fun seedsOnlyOnce() = runBlocking {
        repo.dao.deleteSlot(gym)
        repo.ensureInitialized()
        assertEquals(1, repo.dao.slots().size)
    }

    @Test fun partsMoveAndImagesFill() = runBlocking {
        val id = repo.createSet(gym, listOf("a" to null, "b" to null))
        repo.attachImages(id, listOf("1.jpg", "2.jpg", "3.jpg"))
        var parts = repo.dao.set(id)!!.parts
        assertEquals(listOf("1.jpg", "2.jpg", "3.jpg"), parts.map { it.imageFile })
        repo.movePart(parts[2].id, -1)
        parts = repo.dao.set(id)!!.parts
        assertEquals(listOf("a", "", "b"), parts.map { it.text })
        repo.movePart(parts[0].id, -1)
        repo.removePart(parts[1].id)
        assertEquals(listOf("a", "b"), repo.dao.set(id)!!.parts.map { it.text })
    }

    @Test fun deletingACardDeletesItsImages() = runBlocking {
        val keep = picture("keep"); val bin = picture("bin")
        repo.createSet(gym, listOf("" to keep))
        val id = repo.createSet(gym, listOf("" to bin))
        repo.dao.deleteSet(id)
        repo.cleanImages()
        assertEquals(listOf(keep), images.names())
    }

    @Test fun privateBackupComesBackWhole() = runBlocking {
        val name = picture("pic")
        val photos = PhotoStorage(context, "test_photos")
        val photo = photos.copyFromPickerUri(Uri.fromFile(File(context.cacheDir, "pic.png")), "gym")!!
        val id = repo.createSet(gym, listOf("first" to name, "end" to null))
        repo.star(id, true)
        repo.dao.putReminder(ReminderEntity("r", gym, 1080))
        repo.didIt(gym)
        val out = ByteArrayOutputStream()
        CardArchive.write(out, repo.exportBackupJson(), repo.dao.sets(), repo.dao.reminders(), images, mapOf(gym to photo), photos)

        images.deletePhoto(name); photos.deletePhoto(photo)
        val db2 = Room.inMemoryDatabaseBuilder(context, ContinueDatabase::class.java).allowMainThreadQueries().build()
        val other = ContinueRepository(db2, cardImages = images)
        other.ensureInitialized()
        val back = CardArchive.read(ByteArrayInputStream(out.toByteArray()), images, photos)
        assertTrue(photos.photoExists(back.slotPhotos[gym]))
        other.importBackupJson(back.notes).getOrThrow()
        assertEquals(1, other.importCards(back.sets, back.reminders))
        assertEquals("importing twice adds nothing", 0, other.importCards(back.sets, back.reminders))
        val set = other.dao.set(id)!!
        assertTrue(set.set.starred)
        assertEquals(listOf("first", "end"), set.parts.map { it.text })
        assertNotNull(images.loadBitmap(set.parts[0].imageFile, 500))
        assertEquals(1080, other.dao.reminders().single().minuteOfDay)
        assertEquals(1, other.records.first().size)
        db2.close()
    }

    @Test fun brokenBackupsChangeNothing() = runBlocking {
        assertTrue(repo.importBackupJson("{not json").isFailure)
        assertTrue(runCatching { CardArchive.read(ByteArrayInputStream(byteArrayOf(80, 75, 1, 2)), images) }.isFailure)
        assertEquals(2, repo.dao.slots().size)
    }

    @Test fun notificationsSayOnlyTheSlotsName() = runBlocking {
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        repo.createSet(gym, listOf("SECRET WORDS" to null))
        repo.dao.changeLast("SECRET NOTE")
        Reminders.notify(context, repo.dao.slot(gym)!!)
        val note = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals("Gym", note.extras.getCharSequence("android.title").toString())
        assertNull(note.extras.getCharSequence("android.text"))
        assertFalse(note.extras.keySet().any { note.extras.get(it).toString().contains("SECRET") })
        assertEquals("In 10 minutes", note.actions.single().title.toString())
    }

    private suspend fun ContinueDao.changeLast(text: String) = updateSlot(slot(gym)!!.copy(lastDid = text))

    @Test fun staysOffTheInternetAndOutOfBackups() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
        assertEquals(0, context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
