package com.example.ui

import android.app.Application
import android.app.NotificationManager
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppSettingsEntity
import com.example.data.CardArchive
import com.example.data.ContinueDatabase
import com.example.data.ContinueRepository
import com.example.data.FuturePartEntity
import com.example.data.FutureRules
import com.example.data.FutureSet
import com.example.data.PasteBlock
import com.example.data.PasteParser
import com.example.data.PhotoStorage
import com.example.data.ReminderEntity
import com.example.data.SessionRecordEntity
import com.example.data.SlotEntity
import com.example.data.Starters
import com.example.data.Step
import com.example.data.SystemTimeProvider
import com.example.data.TimeProvider
import com.example.remind.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface Screen {
    data object Home : Screen
    data class Slot(val slotId: String) : Screen
    data class EditSet(val setId: String) : Screen
    data class Paste(val slotId: String?) : Screen
    /** Parts going up one at a time. A preview changes nothing. */
    data class Viewer(val slotId: String, val steps: List<Step>, val index: Int = 0, val preview: Boolean = false) : Screen
    /** What "I did it" unlocks, and the optional note. */
    data class Done(val slotId: String, val recordId: String, val ending: FuturePartEntity?) : Screen
    data class Share(val images: List<String>) : Screen
    data object History : Screen
    data object Slots : Screen
    data object Settings : Screen
}

data class SlotEditorState(
    val editingSlotId: String? = null,
    val title: String = "",
    val iconKey: String = "box",
    val nextMove: String = "",
    val easiestAction: String = "",
    val lastDid: String = ""
)

data class ContinueUiState(
    val ready: Boolean = false,
    val stack: List<Screen> = listOf(Screen.Home),
    val allSlots: List<SlotEntity> = emptyList(),
    val records: List<SessionRecordEntity> = emptyList(),
    val sets: List<FutureSet> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val now: Long = System.currentTimeMillis(),
    val notificationsOn: Boolean = true,
    val historyFilter: String? = null,
    val pasteText: String = "",
    val pasteBlocks: List<PasteBlock> = emptyList(),
    val editor: SlotEditorState? = null,
    val photoViewerSlotId: String? = null,
    val message: String? = null,
    val leaving: Boolean = false
) {
    val screen: Screen get() = stack.last()
    val activeSlots: List<SlotEntity> get() = allSlots.filter { !it.isArchived }
    val archivedSlots: List<SlotEntity> get() = allSlots.filter { it.isArchived }
    fun slot(id: String?) = allSlots.firstOrNull { it.id == id }
    fun setsFor(slotId: String) = sets.filter { it.set.slotId == slotId }
    fun move(slot: SlotEntity) = FutureRules.move(slot, now, settings.gapThresholdDays)
    val shownRecords get() = records.filter { historyFilter == null || it.slotId == historyFilter }
}

private data class Saved(
    val slots: List<SlotEntity>, val records: List<SessionRecordEntity>, val sets: List<FutureSet>,
    val reminders: List<ReminderEntity>, val settings: AppSettingsEntity
)

class ContinueViewModel(
    application: Application,
    private val repository: ContinueRepository,
    val photos: PhotoStorage,
    val cards: PhotoStorage,
    private val clock: TimeProvider = SystemTimeProvider
) : AndroidViewModel(application) {
    private val ui = MutableStateFlow(ContinueUiState(now = clock.nowEpochMs()))

    val uiState: StateFlow<ContinueUiState> = combine(
        combine(repository.slots, repository.records, repository.sets, repository.reminders, repository.settings, ::Saved), ui
    ) { s, u ->
        u.copy(allSlots = s.slots, records = s.records, sets = s.sets, reminders = s.reminders, settings = s.settings)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ui.value)

    private val start = viewModelScope.launch {
        repository.ensureInitialized(withContext(Dispatchers.IO) { Starters.load(application) })
        repository.dao.sets().forEach { repository.deleteIfEmpty(it.id) }
        withContext(Dispatchers.IO) { repository.cleanImages() }
        Reminders.setAll(application)
        ui.update { it.copy(ready = true) }
    }

    private fun run(block: suspend () -> Unit) = viewModelScope.launch {
        start.join()
        try {
            block()
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("Continue", "action", e)
            say("That didn't work. ${e.message.orEmpty()}")
        }
    }

    private val cardLock = Mutex()

    /** Changes to cards and their images, one at a time and in the order they were asked for. */
    private fun edit(block: suspend () -> Unit) = run { cardLock.withLock { block() } }

    fun say(text: String?) = ui.update { it.copy(message = text) }

    fun refresh() = ui.update {
        it.copy(
            now = clock.nowEpochMs(),
            notificationsOn = getApplication<Application>().getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        )
    }

    // Moving around

    fun open(screen: Screen) = ui.update { it.copy(stack = it.stack + screen, now = clock.nowEpochMs()) }

    fun openPaste(slotId: String?, text: String = "") {
        ui.update { it.copy(pasteText = text, pasteBlocks = emptyList()) }
        open(Screen.Paste(slotId))
        if (text.isNotBlank()) readPaste()
    }

    fun back() {
        val from = ui.value.screen
        if (ui.value.stack.size > 1) ui.update { it.copy(stack = it.stack.dropLast(1), now = clock.nowEpochMs()) }
        if (from is Screen.EditSet) edit { repository.deleteIfEmpty(from.setId) }
    }

    private fun home() = ui.update { it.copy(stack = listOf(Screen.Home), now = clock.nowEpochMs()) }

    private fun leave() = ui.update { it.copy(stack = listOf(Screen.Home), leaving = true, now = clock.nowEpochMs()) }
    fun left() = ui.update { it.copy(leaving = false) }

    // Showing cards

    fun showFuture(slotId: String, fromReminder: Boolean = false) = run {
        val slot = repository.dao.slot(slotId) ?: return@run
        val sets = repository.dao.setsFor(slotId)
        val now = clock.nowEpochMs()
        val away = FutureRules.isAway(slot, now, repository.currentSettings().gapThresholdDays)
        val first = FutureRules.pick(sets, away, now)
        val viewer = Screen.Viewer(slotId, first?.let { FutureRules.steps(it, sets) }.orEmpty())
        if (fromReminder) {
            Reminders.clear(getApplication(), slotId)
            ui.update { it.copy(stack = listOf(Screen.Home, viewer), now = now) }
        } else open(viewer)
        viewer.steps.firstOrNull()?.let { repository.markShown(it.setId) }
    }

    fun preview(set: FutureSet) {
        if (set.filled.isNotEmpty()) open(Screen.Viewer(set.set.slotId, set.filled.map { Step(set.id, it) }, preview = true))
    }

    fun notYet() {
        val viewer = ui.value.screen as? Screen.Viewer ?: return
        val next = viewer.index + 1
        if (next > viewer.steps.lastIndex) return if (viewer.preview) back() else leave()
        ui.update { it.copy(stack = it.stack.dropLast(1) + viewer.copy(index = next)) }
        if (!viewer.preview && viewer.steps[next].setId != viewer.steps[next - 1].setId) run { repository.markShown(viewer.steps[next].setId) }
    }

    fun letsGo() {
        val viewer = ui.value.screen as? Screen.Viewer ?: return
        if (viewer.preview) return back()
        run {
            repository.go(viewer.slotId, viewer.steps.getOrNull(viewer.index)?.setId)
            leave()
        }
    }

    fun dropShownSet() {
        val viewer = ui.value.screen as? Screen.Viewer ?: return
        val setId = viewer.steps.getOrNull(viewer.index)?.setId ?: return
        back()
        deleteSet(setId)
    }

    fun didIt(slotId: String) = run {
        val (record, earned) = repository.didIt(slotId) ?: return@run
        open(Screen.Done(slotId, record.id, earned?.ending))
    }

    fun finishDone(stopped: String, nextMove: String) {
        val done = ui.value.screen as? Screen.Done ?: return
        run { repository.noteWhereIStopped(done.recordId, stopped, nextMove) }
        home()
    }

    // Cards

    fun newSet(slotId: String) = edit { open(Screen.EditSet(repository.createSet(slotId, listOf("" to null)))) }

    fun addImageSet(slotId: String, uris: List<Uri>) = edit {
        val names = copyIn(uris)
        if (names.isNotEmpty()) open(Screen.EditSet(repository.createSet(slotId, names.map { "" to it })))
    }

    fun addImagesTo(setId: String, uris: List<Uri>) = edit { repository.addParts(setId, copyIn(uris)) }

    fun setPartImage(partId: String, uri: Uri) = edit {
        copyIn(listOf(uri)).firstOrNull()?.let { name -> repository.changePart(partId) { it.copy(imageFile = name) } }
    }

    private suspend fun copyIn(uris: List<Uri>): List<String> {
        val names = uris.mapNotNull { cards.copyFromPickerUri(it, UUID.randomUUID().toString()) }
        if (names.size < uris.size) say("${uris.size - names.size} of ${uris.size} images couldn't be opened.")
        return names
    }

    fun clearPartImage(partId: String) = edit { repository.changePart(partId) { it.copy(imageFile = null) } }
    fun setPartText(partId: String, text: String) = edit { repository.changePart(partId) { it.copy(text = text) } }
    fun addPart(setId: String) = edit { repository.addParts(setId, listOf(null)) }
    fun removePart(partId: String) = edit { repository.removePart(partId) }
    fun movePart(partId: String, delta: Int) = edit { repository.movePart(partId, delta) }
    fun star(setId: String, on: Boolean) = edit { repository.star(setId, on) }

    fun deleteSet(setId: String) = edit {
        ui.update { s -> s.copy(stack = s.stack.filterNot { it is Screen.EditSet && it.setId == setId }) }
        repository.dao.deleteSet(setId)
        withContext(Dispatchers.IO) { repository.cleanImages() }
    }

    // Pasting

    fun setPasteText(text: String) = ui.update { it.copy(pasteText = text) }
    fun readPaste() = ui.update { it.copy(pasteBlocks = PasteParser.parse(it.pasteText)) }
    fun clearPaste() = ui.update { it.copy(pasteBlocks = emptyList()) }

    private fun blocks(change: (MutableList<PasteBlock>) -> Unit) =
        ui.update { it.copy(pasteBlocks = it.pasteBlocks.toMutableList().also(change)) }

    fun toggleSetStart(i: Int) = blocks { it[i] = it[i].copy(startsSet = !it[i].startsSet) }
    fun editBlock(i: Int, text: String) = blocks { it[i] = it[i].copy(text = text) }
    fun binBlock(i: Int) = blocks {
        val gone = it.removeAt(i)
        if (gone.startsSet && i < it.size) it[i] = it[i].copy(startsSet = true)
    }
    fun mergeUp(i: Int) = blocks {
        it[i - 1] = it[i - 1].copy(text = it[i - 1].text + "\n\n" + it[i].text)
        it.removeAt(i)
    }
    fun splitBlock(i: Int) = blocks {
        val block = it.removeAt(i)
        it.addAll(i, block.text.split(Regex("\\n[ \\t]*\\n")).filter(String::isNotBlank).mapIndexed { n, t ->
            PasteBlock(t.trim(), if (n == 0) block.startsSet else false)
        })
    }

    fun savePaste(slotId: String) = edit {
        val sets = PasteParser.sets(ui.value.pasteBlocks)
        repository.createSets(slotId, sets)
        ui.update { it.copy(pasteText = "", pasteBlocks = emptyList(), stack = listOf(Screen.Home, Screen.Slot(slotId))) }
        say(if (sets.size == 1) "1 card added." else "${sets.size} cards added.")
    }

    // Shared from the gallery or another app

    fun receiveImages(uris: List<Uri>) = edit {
        val names = copyIn(uris)
        if (names.isNotEmpty()) ui.update { it.copy(stack = listOf(Screen.Home, Screen.Share(names))) }
    }

    fun shareToSlot(slotId: String) = edit {
        val images = (ui.value.screen as? Screen.Share)?.images ?: return@edit
        val id = repository.createSet(slotId, images.map { "" to it })
        ui.update { it.copy(stack = listOf(Screen.Home, Screen.Slot(slotId), Screen.EditSet(id))) }
    }

    fun shareToSet(set: FutureSet) = edit {
        val images = (ui.value.screen as? Screen.Share)?.images ?: return@edit
        repository.attachImages(set.id, images)
        ui.update { it.copy(stack = listOf(Screen.Home, Screen.Slot(set.set.slotId), Screen.EditSet(set.id))) }
    }

    // Reminders

    fun putReminder(reminder: ReminderEntity) = run {
        repository.dao.putReminder(reminder)
        Reminders.set(getApplication(), reminder)
    }

    fun addReminder(slotId: String, minute: Int) = putReminder(ReminderEntity(UUID.randomUUID().toString(), slotId, minute))

    fun removeReminder(id: String) = run {
        Reminders.cancel(getApplication(), id)
        repository.dao.deleteReminder(id)
    }

    fun testReminder(slotId: String) = run {
        repository.dao.slot(slotId)?.let { Reminders.notify(getApplication(), it) }
    }

    // Slots

    fun editSlot(slot: SlotEntity?) = ui.update {
        it.copy(
            editor = if (slot == null) SlotEditorState()
            else SlotEditorState(slot.id, slot.title, slot.iconKey, slot.nextMove, slot.easiestAction, slot.lastDid)
        )
    }

    fun closeEditor() = ui.update { it.copy(editor = null) }

    fun saveEditor(id: String?, title: String, iconKey: String, nextMove: String, easiest: String, lastDid: String) = run {
        if (title.isBlank()) return@run
        if (id == null) {
            val slot = repository.createSlot(title, iconKey, nextMove, easiest, lastDid)
            open(Screen.Slot(slot.id))
        } else repository.changeSlot(id) {
            it.copy(
                title = title.trim(), iconKey = iconKey, nextMove = nextMove.trim(),
                easiestAction = easiest.trim(), lastDid = lastDid.trim()
            )
        }
        closeEditor()
    }

    fun moveSlot(id: String, delta: Int) = run { repository.moveSlot(id, delta) }

    fun setArchived(id: String, archived: Boolean) = run {
        repository.changeSlot(id) { it.copy(isArchived = archived, goSetId = null, goAtEpochMs = null) }
        Reminders.setAll(getApplication())
        Reminders.clear(getApplication(), id)
    }

    fun deleteSlot(id: String) = edit {
        repository.dao.reminders().filter { it.slotId == id }.forEach { Reminders.cancel(getApplication(), it.id) }
        photos.deletePhoto(repository.dao.slot(id)?.photoFileName)
        repository.dao.deleteSlot(id)
        withContext(Dispatchers.IO) { repository.cleanImages() }
    }

    fun setSlotPhoto(slotId: String, uri: Uri) = run {
        val name = photos.copyFromPickerUri(uri, slotId) ?: return@run say("That image couldn't be opened.")
        photos.deletePhoto(repository.setSlotPhoto(slotId, name))
    }

    fun removeSlotPhoto(slotId: String) = run {
        ui.update { it.copy(photoViewerSlotId = null) }
        photos.deletePhoto(repository.setSlotPhoto(slotId, null))
    }

    fun viewPhoto(slotId: String?) = ui.update { it.copy(photoViewerSlotId = slotId) }

    // History and settings

    fun setHistoryFilter(slotId: String?) = ui.update { it.copy(historyFilter = slotId) }
    fun deleteRecord(id: String) = run { repository.dao.deleteRecord(id) }
    fun setGapDays(days: Int) = run { repository.changeSettings { it.copy(gapThresholdDays = days) } }
    fun setNight(on: Boolean) = run { repository.changeSettings { it.copy(nightAmberMode = on) } }

    fun export(uri: Uri) = run {
        val notes = repository.exportBackupJson()
        val sets = repository.dao.sets()
        val reminders = repository.dao.reminders()
        val slotPhotos = repository.dao.slots().mapNotNull { s -> s.photoFileName?.let { s.id to it } }.toMap()
        withContext(Dispatchers.IO) {
            val out = getApplication<Application>().contentResolver.openOutputStream(uri, "wt") ?: error("No file to write to.")
            CardArchive.write(out, notes, sets, reminders, cards, slotPhotos, photos)
        }
        repository.changeSettings { it.copy(lastExportedAtEpochMs = clock.nowEpochMs()) }
        say("Saved. The file isn't locked, so keep it somewhere private.")
    }

    /** Takes the private zip, or a notes file from 1.1. */
    fun import(uri: Uri) = edit {
        val resolver = getApplication<Application>().contentResolver
        val isZip = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.use { it.read() == 'P'.code && it.read() == 'K'.code } ?: error("Can't open that file.")
        }
        if (isZip) {
            val contents = withContext(Dispatchers.IO) { CardArchive.read(resolver.openInputStream(uri)!!, cards, photos) }
            repository.importBackupJson(contents.notes).getOrThrow()
            val count = repository.importCards(contents.sets, contents.reminders)
            contents.slotPhotos.forEach { (slotId, name) ->
                if (repository.dao.slot(slotId)?.photoFileName == null) repository.setSlotPhoto(slotId, name)
            }
            Reminders.setAll(getApplication())
            say("$count cards restored.")
        } else {
            val raw = withContext(Dispatchers.IO) { resolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }
            say(repository.importBackupJson(raw).getOrThrow().toUserMessage())
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val cards = PhotoStorage(application, PhotoStorage.CARDS_DIR_NAME, PhotoStorage.CARDS_MAX_EDGE_PX)
            val repository = ContinueRepository(ContinueDatabase.getInstance(application), cardImages = cards)
            return ContinueViewModel(application, repository, PhotoStorage(application), cards) as T
        }
    }
}
