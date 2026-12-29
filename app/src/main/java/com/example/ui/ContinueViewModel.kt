package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveSessionEntity
import com.example.data.AppSettingsEntity
import com.example.data.ContinueDatabase
import com.example.data.ContinueRepository
import com.example.data.GapCalculator
import com.example.data.LocalPhotoStats
import com.example.data.OverviewSortMode
import com.example.data.PhotoStorage
import com.example.data.SessionPhase
import com.example.data.SessionRecordEntity
import com.example.data.SlotEntity
import com.example.data.SystemTimeProvider
import com.example.data.TimeProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ConsoleScreen {
    OVERVIEW,
    SLOT_DETAIL,
    HISTORY,
    SLOTS,
    SETTINGS
}

data class SlotEditorState(
    val editingSlotId: String? = null,
    val title: String = "",
    val iconKey: String = "box",
    val nextMove: String = "",
    val easiestAction: String = "",
    val lastDid: String = ""
)

data class UndoArchivePayload(
    val slotId: String,
    val previousSelectedSlotId: String?
)

data class ContinueUiState(
    val isLoading: Boolean = true,
    val currentScreen: ConsoleScreen = ConsoleScreen.OVERVIEW,
    val allSlots: List<SlotEntity> = emptyList(),
    val activeSlots: List<SlotEntity> = emptyList(),
    val archivedSlots: List<SlotEntity> = emptyList(),
    val selectedSlot: SlotEntity? = null,
    val allRecords: List<SessionRecordEntity> = emptyList(),
    val historyFilterSlotId: String? = null,
    val activeSession: ActiveSessionEntity? = null,
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val nowEpochMs: Long = System.currentTimeMillis(),
    val isSaveSheetVisible: Boolean = false,
    val saveSheetSlotId: String? = null,
    val editorState: SlotEditorState? = null,
    val photoViewerSlotId: String? = null,
    val photoStats: LocalPhotoStats = LocalPhotoStats(0, 0L),
    val statusMessage: String? = null,
    val statusActionLabel: String? = null,
    val undoArchivePayload: UndoArchivePayload? = null,
    val lastImportMessage: String? = null,
    val lastImportIsError: Boolean = false
) {
    val sortedActiveSlots: List<SlotEntity>
        get() = when (settings.overviewSortMode) {
            OverviewSortMode.RECENT -> activeSlots.sortedWith(
                compareByDescending<SlotEntity> { it.lastSavedAtEpochMs ?: Long.MIN_VALUE }
                    .thenBy { it.sortOrder }
            )
            OverviewSortMode.QUIET -> activeSlots.sortedWith(
                compareBy<SlotEntity> { it.lastSavedAtEpochMs ?: Long.MAX_VALUE }
                    .thenBy { it.sortOrder }
            )
            else -> activeSlots.sortedWith(
                compareBy<SlotEntity> { it.sortOrder }
                    .thenBy { it.createdAtEpochMs }
            )
        }

    val selectedSlotIndex: Int
        get() = selectedSlot?.let { sel -> activeSlots.indexOfFirst { it.id == sel.id } } ?: -1

    val selectedSlotGapDays: Int?
        get() = GapCalculator.fullDaysElapsed(selectedSlot?.lastSavedAtEpochMs, nowEpochMs)

    val isSelectedSlotGapReentry: Boolean
        get() = GapCalculator.isGapReentry(
            lastSavedAtEpochMs = selectedSlot?.lastSavedAtEpochMs,
            nowEpochMs = nowEpochMs,
            thresholdDays = settings.gapThresholdDays
        )

    val isActiveSessionForSelectedSlot: Boolean
        get() = activeSession != null && activeSession.slotId == selectedSlot?.id

    val activeSessionRemainingSeconds: Long
        get() = activeSession?.onRampRemainingSeconds(nowEpochMs) ?: 0L

    val activeSessionElapsedSeconds: Long
        get() = activeSession?.let { it.elapsedActiveMs(nowEpochMs) / 1000L } ?: 0L

    val activeSessionOnRampProgress: Float
        get() {
            val s = activeSession ?: return 0f
            if (s.onRampDurationMs <= 0L) return 1f
            return (s.elapsedActiveMs(nowEpochMs).toFloat() / s.onRampDurationMs.toFloat()).coerceIn(0f, 1f)
        }

    val activeSessionOnRampDone: Boolean
        get() = activeSession?.let {
            it.phase == SessionPhase.ON_RAMP && it.isOnRampComplete(nowEpochMs)
        } ?: false

    val filteredHistoryRecords: List<SessionRecordEntity>
        get() = when (val filter = historyFilterSlotId) {
            null -> allRecords
            else -> allRecords.filter { it.slotId == filter }
        }
}

private data class TransientUiState(
    val currentScreen: ConsoleScreen = ConsoleScreen.OVERVIEW,
    val historyFilterSlotId: String? = null,
    val nowEpochMs: Long = 0L,
    val isSaveSheetVisible: Boolean = false,
    val saveSheetSlotId: String? = null,
    val editorState: SlotEditorState? = null,
    val photoViewerSlotId: String? = null,
    val photoStats: LocalPhotoStats = LocalPhotoStats(0, 0L),
    val statusMessage: String? = null,
    val statusActionLabel: String? = null,
    val undoArchivePayload: UndoArchivePayload? = null,
    val lastImportMessage: String? = null,
    val lastImportIsError: Boolean = false,
    val initialized: Boolean = false,
    val hasResolvedInitialRoute: Boolean = false
)

class ContinueViewModel(
    application: Application,
    private val repository: ContinueRepository,
    val photoStorage: PhotoStorage,
    private val timeProvider: TimeProvider = SystemTimeProvider
) : AndroidViewModel(application) {

    private val transient = MutableStateFlow(
        TransientUiState(nowEpochMs = timeProvider.nowEpochMs())
    )
    private var tickerJob: Job? = null
    private var lastChimedSessionStartMs: Long? = null

    val uiState: StateFlow<ContinueUiState> = combine(
        repository.allSlots,
        repository.allRecords,
        repository.activeSession,
        repository.settings,
        transient
    ) { allSlots, allRecords, activeSession, settings, ui ->
        val activeSlots = allSlots.filter { !it.isArchived }
        val archivedSlots = allSlots.filter { it.isArchived }
        val selectedSlot = when {
            activeSession != null && ui.currentScreen == ConsoleScreen.SLOT_DETAIL ->
                allSlots.firstOrNull { it.id == settings.selectedSlotId }
                    ?: allSlots.firstOrNull { it.id == activeSession.slotId }
                    ?: activeSlots.firstOrNull()
            else -> activeSlots.firstOrNull { it.id == settings.selectedSlotId }
                ?: activeSlots.firstOrNull()
        }

        ContinueUiState(
            isLoading = !ui.initialized,
            currentScreen = ui.currentScreen,
            allSlots = allSlots,
            activeSlots = activeSlots,
            archivedSlots = archivedSlots,
            selectedSlot = selectedSlot,
            allRecords = allRecords,
            historyFilterSlotId = ui.historyFilterSlotId,
            activeSession = activeSession,
            settings = settings,
            nowEpochMs = ui.nowEpochMs,
            isSaveSheetVisible = ui.isSaveSheetVisible,
            saveSheetSlotId = ui.saveSheetSlotId,
            editorState = ui.editorState,
            photoViewerSlotId = ui.photoViewerSlotId,
            photoStats = ui.photoStats,
            statusMessage = ui.statusMessage,
            statusActionLabel = ui.statusActionLabel,
            undoArchivePayload = ui.undoArchivePayload,
            lastImportMessage = ui.lastImportMessage,
            lastImportIsError = ui.lastImportIsError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContinueUiState(nowEpochMs = timeProvider.nowEpochMs())
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
            val stats = photoStorage.getLocalPhotoStats()
            val persistedTimer = repository.activeSession.first()
            // Reopen directly into a running timer; otherwise land on the all-slots overview.
            val startScreen = if (persistedTimer != null) {
                repository.selectSlot(persistedTimer.slotId)
                ConsoleScreen.SLOT_DETAIL
            } else {
                ConsoleScreen.OVERVIEW
            }
            transient.value = transient.value.copy(
                initialized = true,
                hasResolvedInitialRoute = true,
                currentScreen = startScreen,
                nowEpochMs = timeProvider.nowEpochMs(),
                photoStats = stats
            )
        }
        viewModelScope.launch {
            repository.activeSession.collect { session ->
                updateTicker(session)
            }
        }
    }

    private fun updateTicker(session: ActiveSessionEntity?) {
        tickerJob?.cancel()
        tickerJob = null
        if (session != null && !session.isPaused()) {
            tickerJob = viewModelScope.launch {
                while (true) {
                    transient.value = transient.value.copy(nowEpochMs = timeProvider.nowEpochMs())
                    delay(500L)
                }
            }
        } else {
            transient.value = transient.value.copy(nowEpochMs = timeProvider.nowEpochMs())
        }
    }

    fun shouldPlayOnRampCue(sessionStartedAtMs: Long): Boolean {
        if (lastChimedSessionStartMs == sessionStartedAtMs) return false
        lastChimedSessionStartMs = sessionStartedAtMs
        return true
    }

    fun refreshClock() {
        transient.value = transient.value.copy(nowEpochMs = timeProvider.nowEpochMs())
    }

    fun navigateTo(screen: ConsoleScreen) {
        val filter = if (screen == ConsoleScreen.HISTORY) {
            if (transient.value.currentScreen == ConsoleScreen.SLOT_DETAIL) {
                uiState.value.selectedSlot?.id
            } else {
                null
            }
        } else {
            transient.value.historyFilterSlotId
        }
        val stats = if (screen == ConsoleScreen.SETTINGS) {
            photoStorage.getLocalPhotoStats()
        } else {
            transient.value.photoStats
        }
        transient.value = transient.value.copy(
            currentScreen = screen,
            historyFilterSlotId = filter,
            photoStats = stats
        )
    }

    fun navigateHome() {
        transient.value = transient.value.copy(currentScreen = ConsoleScreen.OVERVIEW)
    }

    fun returnToActiveTimer() {
        val session = uiState.value.activeSession ?: return
        viewModelScope.launch {
            repository.selectSlot(session.slotId)
            transient.value = transient.value.copy(
                currentScreen = ConsoleScreen.SLOT_DETAIL,
                nowEpochMs = timeProvider.nowEpochMs()
            )
        }
    }

    fun setHistoryFilter(slotId: String?) {
        transient.value = transient.value.copy(historyFilterSlotId = slotId)
    }

    fun setOverviewSortMode(mode: String) {
        viewModelScope.launch {
            repository.setOverviewSortMode(mode)
        }
    }

    fun setNightAmberMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNightAmberMode(enabled)
        }
    }

    fun setOnRampChimeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOnRampChimeEnabled(enabled)
        }
    }

    fun selectSlot(slotId: String) {
        viewModelScope.launch {
            repository.selectSlot(slotId)
            transient.value = transient.value.copy(
                currentScreen = ConsoleScreen.SLOT_DETAIL,
                nowEpochMs = timeProvider.nowEpochMs()
            )
        }
    }

    fun quickResumeSlot(slotId: String) {
        viewModelScope.launch {
            val session = repository.startOnRamp(slotId)
            if (lastChimedSessionStartMs == session.startedAtEpochMs) {
                lastChimedSessionStartMs = null
            }
            transient.value = transient.value.copy(
                currentScreen = ConsoleScreen.SLOT_DETAIL,
                nowEpochMs = timeProvider.nowEpochMs()
            )
        }
    }

    fun selectAdjacentSlot(delta: Int) {
        val list = uiState.value.sortedActiveSlots
        if (list.size <= 1) return
        val currentIdx = uiState.value.selectedSlot?.let { sel ->
            list.indexOfFirst { it.id == sel.id }
        }?.coerceAtLeast(0) ?: 0
        val nextIdx = (currentIdx + delta + list.size) % list.size
        selectSlot(list[nextIdx].id)
    }

    fun startResumeOnRamp() {
        val slot = uiState.value.selectedSlot ?: return
        quickResumeSlot(slot.id)
    }

    fun keepGoing() {
        viewModelScope.launch {
            repository.transitionToKeepGoing()
            transient.value = transient.value.copy(nowEpochMs = timeProvider.nowEpochMs())
        }
    }

    fun togglePauseTimer() {
        viewModelScope.launch {
            repository.togglePauseActiveSession()
            transient.value = transient.value.copy(nowEpochMs = timeProvider.nowEpochMs())
        }
    }

    fun cancelActiveTimer() {
        viewModelScope.launch {
            repository.cancelActiveSession()
            transient.value = transient.value.copy(
                nowEpochMs = timeProvider.nowEpochMs(),
                statusMessage = "Timer cleared. Save slot unchanged.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun openSaveSheet(slotId: String? = null) {
        val targetId = slotId ?: uiState.value.selectedSlot?.id ?: return
        transient.value = transient.value.copy(
            isSaveSheetVisible = true,
            saveSheetSlotId = targetId,
            nowEpochMs = timeProvider.nowEpochMs()
        )
    }

    fun closeSaveSheet() {
        transient.value = transient.value.copy(
            isSaveSheetVisible = false,
            saveSheetSlotId = null
        )
    }

    fun commitSaveSession(
        slotId: String,
        whatIDid: String,
        nextMove: String,
        easiestAction: String?
    ) {
        viewModelScope.launch {
            val saved = repository.saveSessionAndLeave(
                slotId = slotId,
                whatIDid = whatIDid,
                nextMove = nextMove,
                easiestAction = easiestAction
            )
            transient.value = transient.value.copy(
                isSaveSheetVisible = false,
                saveSheetSlotId = null,
                nowEpochMs = timeProvider.nowEpochMs(),
                statusMessage = if (saved != null) "Saved." else "Could not save slot.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun openCreateSlotEditor() {
        transient.value = transient.value.copy(
            editorState = SlotEditorState(
                editingSlotId = null,
                iconKey = "box"
            )
        )
    }

    fun openEditSlotEditor(slot: SlotEntity) {
        transient.value = transient.value.copy(
            editorState = SlotEditorState(
                editingSlotId = slot.id,
                title = slot.title,
                iconKey = slot.iconKey,
                nextMove = slot.nextMove,
                easiestAction = slot.easiestAction,
                lastDid = slot.lastDid
            )
        )
    }

    fun closeSlotEditor() {
        transient.value = transient.value.copy(editorState = null)
    }

    fun saveSlotEditor(
        editingSlotId: String?,
        title: String,
        iconKey: String,
        nextMove: String,
        easiestAction: String,
        lastDid: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            if (editingSlotId == null) {
                repository.createSlot(
                    title = title,
                    iconKey = iconKey,
                    nextMove = nextMove.ifBlank { "Pick up where you left off." },
                    easiestAction = easiestAction.ifBlank { nextMove.ifBlank { "Touch the setup for ten seconds." } },
                    lastDid = lastDid
                )
                transient.value = transient.value.copy(
                    editorState = null,
                    currentScreen = ConsoleScreen.SLOT_DETAIL,
                    statusMessage = "Slot created.",
                    statusActionLabel = null,
                    undoArchivePayload = null
                )
            } else {
                repository.updateSlotDetails(
                    slotId = editingSlotId,
                    title = title,
                    iconKey = iconKey,
                    lastDid = lastDid,
                    nextMove = nextMove,
                    easiestAction = easiestAction
                )
                transient.value = transient.value.copy(
                    editorState = null,
                    statusMessage = "Slot updated.",
                    statusActionLabel = null,
                    undoArchivePayload = null
                )
            }
        }
    }

    fun moveSlotUp(slotId: String) {
        viewModelScope.launch {
            repository.moveActiveSlot(slotId, -1)
        }
    }

    fun moveSlotDown(slotId: String) {
        viewModelScope.launch {
            repository.moveActiveSlot(slotId, +1)
        }
    }

    fun archiveSlot(slotId: String) {
        val prevSelected = uiState.value.settings.selectedSlotId
        viewModelScope.launch {
            repository.archiveSlot(slotId)
            transient.value = transient.value.copy(
                statusMessage = "Slot archived. History preserved.",
                statusActionLabel = "UNDO",
                undoArchivePayload = UndoArchivePayload(
                    slotId = slotId,
                    previousSelectedSlotId = prevSelected
                )
            )
        }
    }

    fun undoLastArchive() {
        val payload = transient.value.undoArchivePayload ?: return
        viewModelScope.launch {
            repository.restoreSlot(payload.slotId)
            if (payload.previousSelectedSlotId != null) {
                repository.selectSlot(payload.previousSelectedSlotId)
            }
            transient.value = transient.value.copy(
                statusMessage = "Slot restored.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun restoreSlot(slotId: String) {
        viewModelScope.launch {
            repository.restoreSlot(slotId)
            transient.value = transient.value.copy(
                statusMessage = "Slot restored.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun updateGapThresholdDays(days: Int) {
        viewModelScope.launch {
            repository.updateGapThresholdDays(days)
            transient.value = transient.value.copy(
                statusMessage = "Gap threshold set to $days day${if (days == 1) "" else "s"}.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun attachPickedPhoto(slotId: String, uri: Uri) {
        viewModelScope.launch {
            val savedFileName = photoStorage.copyFromPickerUri(uri, slotId)
            if (savedFileName == null) {
                transient.value = transient.value.copy(
                    statusMessage = "Could not copy that photo.",
                    statusActionLabel = null,
                    undoArchivePayload = null
                )
                return@launch
            }
            val oldFile = repository.setSlotPhoto(slotId, savedFileName)
            if (oldFile != null && oldFile != savedFileName) {
                photoStorage.deletePhoto(oldFile)
            }
            transient.value = transient.value.copy(
                photoStats = photoStorage.getLocalPhotoStats(),
                statusMessage = "Photo saved locally.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun removeSlotPhoto(slotId: String) {
        viewModelScope.launch {
            val oldFile = repository.setSlotPhoto(slotId, null)
            photoStorage.deletePhoto(oldFile)
            transient.value = transient.value.copy(
                photoViewerSlotId = null,
                photoStats = photoStorage.getLocalPhotoStats(),
                statusMessage = "Photo removed.",
                statusActionLabel = null,
                undoArchivePayload = null
            )
        }
    }

    fun openPhotoViewer(slotId: String) {
        transient.value = transient.value.copy(photoViewerSlotId = slotId)
    }

    fun closePhotoViewer() {
        transient.value = transient.value.copy(photoViewerSlotId = null)
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repository.exportBackupJson()
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Unable to open destination file.")
                repository.recordSuccessfulExport()
                transient.value = transient.value.copy(
                    statusMessage = "Text backup exported. Photos stay on device.",
                    statusActionLabel = null,
                    undoArchivePayload = null,
                    lastImportMessage = "Exported versioned JSON backup (text only, photos excluded).",
                    lastImportIsError = false
                )
            } catch (e: Exception) {
                transient.value = transient.value.copy(
                    statusMessage = "Export failed: ${e.message ?: "unknown error"}",
                    statusActionLabel = null,
                    undoArchivePayload = null,
                    lastImportMessage = "Export failed: ${e.message ?: "unknown error"}",
                    lastImportIsError = true
                )
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("Unable to read selected file.")
                val result = repository.importBackupJson(raw)
                result.fold(
                    onSuccess = { summary ->
                        val msg = summary.toUserMessage()
                        transient.value = transient.value.copy(
                            statusMessage = msg,
                            statusActionLabel = null,
                            undoArchivePayload = null,
                            lastImportMessage = msg,
                            lastImportIsError = false,
                            nowEpochMs = timeProvider.nowEpochMs()
                        )
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Invalid backup file."
                        transient.value = transient.value.copy(
                            statusMessage = msg,
                            statusActionLabel = null,
                            undoArchivePayload = null,
                            lastImportMessage = msg,
                            lastImportIsError = true
                        )
                    }
                )
            } catch (e: Exception) {
                val msg = "Import failed: ${e.message ?: "could not read file"}"
                transient.value = transient.value.copy(
                    statusMessage = msg,
                    statusActionLabel = null,
                    undoArchivePayload = null,
                    lastImportMessage = msg,
                    lastImportIsError = true
                )
            }
        }
    }

    fun consumeStatusMessage() {
        transient.value = transient.value.copy(
            statusMessage = null,
            statusActionLabel = null,
            undoArchivePayload = null
        )
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val db = ContinueDatabase.getInstance(application)
            val repo = ContinueRepository(db, SystemTimeProvider)
            val storage = PhotoStorage(application)
            return ContinueViewModel(application, repo, storage, SystemTimeProvider) as T
        }
    }
}
