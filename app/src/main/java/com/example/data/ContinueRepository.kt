package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ContinueRepository(
    private val database: ContinueDatabase,
    private val timeProvider: TimeProvider = SystemTimeProvider
) {
    private val dao = database.continueDao()

    val allSlots: Flow<List<SlotEntity>> = dao.observeAllSlots()
    val activeSlots: Flow<List<SlotEntity>> = dao.observeActiveSlots()
    val allRecords: Flow<List<SessionRecordEntity>> = dao.observeAllRecords()
    val activeSession: Flow<ActiveSessionEntity?> = dao.observeActiveSession()
    val settings: Flow<AppSettingsEntity> = dao.observeSettings().map {
        it ?: AppSettingsEntity()
    }

    fun observeRecordsForSlot(slotId: String): Flow<List<SessionRecordEntity>> =
        dao.observeRecordsForSlot(slotId)

    suspend fun ensureInitialized() {
        database.withTransaction {
            val currentSettings = dao.getSettingsOnce()
            if (dao.countSlots() == 0) {
                val now = timeProvider.nowEpochMs()
                val day = GapCalculator.MILLIS_PER_DAY
                val writingId = SAMPLE_WRITING_ID
                val guitarId = SAMPLE_GUITAR_ID
                val gymId = SAMPLE_GYM_ID

                val sampleSlots = listOf(
                    SlotEntity(
                        id = writingId,
                        title = "Writing",
                        iconKey = "writing",
                        lastDid = "Drafted the scene break on page 14 before the coffee cooled.",
                        nextMove = "Open the blue notebook. Read the two lines above the fold.",
                        easiestAction = "Open the blue notebook to the ribbon and write today's date.",
                        lastSavedAtEpochMs = now - 4 * day,
                        totalSessions = 1,
                        isArchived = false,
                        sortOrder = 0,
                        createdAtEpochMs = now - 10 * day,
                        updatedAtEpochMs = now - 4 * day
                    ),
                    SlotEntity(
                        id = guitarId,
                        title = "Guitar",
                        iconKey = "guitar",
                        lastDid = "Looped the Em–G–D–C switch slowly at 68 bpm for four bars.",
                        nextMove = "Lift the acoustic off the stand. Fret Em and strum down four times.",
                        easiestAction = "Touch the guitar neck and pluck the open low E string once.",
                        lastSavedAtEpochMs = now - 1 * day,
                        totalSessions = 1,
                        isArchived = false,
                        sortOrder = 1,
                        createdAtEpochMs = now - 8 * day,
                        updatedAtEpochMs = now - 1 * day
                    ),
                    SlotEntity(
                        id = gymId,
                        title = "Gym",
                        iconKey = "gym",
                        lastDid = "Goblet squat 3x8 at 16 kg and two easy dead hangs.",
                        nextMove = "Set shoes by the door. Pick up the lightest dumbbell for five warm-up reps.",
                        easiestAction = "Unroll the mat and do three slow bodyweight squats.",
                        lastSavedAtEpochMs = now - 2 * day,
                        totalSessions = 1,
                        isArchived = false,
                        sortOrder = 2,
                        createdAtEpochMs = now - 7 * day,
                        updatedAtEpochMs = now - 2 * day
                    )
                )
                sampleSlots.forEach { dao.insertSlotIgnore(it) }

                val sampleRecords = listOf(
                    SessionRecordEntity(
                        id = SAMPLE_REC_WRITING_ID,
                        slotId = writingId,
                        recordedAtEpochMs = now - 4 * day,
                        durationSeconds = 420L,
                        usedTimer = true,
                        whatIDid = "Drafted the scene break on page 14 before the coffee cooled.",
                        nextMoveSet = "Open the blue notebook. Read the two lines above the fold.",
                        easiestActionAtSave = "Open the blue notebook to the ribbon and write today's date.",
                        wasReentryAfterGap = false,
                        gapDaysBeforeSession = 0,
                        photoAttachedAtSave = false
                    ),
                    SessionRecordEntity(
                        id = SAMPLE_REC_GUITAR_ID,
                        slotId = guitarId,
                        recordedAtEpochMs = now - 1 * day,
                        durationSeconds = 180L,
                        usedTimer = true,
                        whatIDid = "Looped the Em–G–D–C switch slowly at 68 bpm for four bars.",
                        nextMoveSet = "Lift the acoustic off the stand. Fret Em and strum down four times.",
                        easiestActionAtSave = "Touch the guitar neck and pluck the open low E string once.",
                        wasReentryAfterGap = false,
                        gapDaysBeforeSession = 0,
                        photoAttachedAtSave = false
                    ),
                    SessionRecordEntity(
                        id = SAMPLE_REC_GYM_ID,
                        slotId = gymId,
                        recordedAtEpochMs = now - 2 * day,
                        durationSeconds = 0L,
                        usedTimer = false,
                        whatIDid = "Goblet squat 3x8 at 16 kg and two easy dead hangs.",
                        nextMoveSet = "Set shoes by the door. Pick up the lightest dumbbell for five warm-up reps.",
                        easiestActionAtSave = "Unroll the mat and do three slow bodyweight squats.",
                        wasReentryAfterGap = false,
                        gapDaysBeforeSession = 0,
                        photoAttachedAtSave = false
                    )
                )
                sampleRecords.forEach { dao.insertRecordIgnore(it) }

                if (currentSettings == null) {
                    dao.saveSettings(
                        AppSettingsEntity(
                            selectedSlotId = writingId,
                            gapThresholdDays = AppSettingsEntity.DEFAULT_GAP_THRESHOLD_DAYS
                        )
                    )
                }
            } else if (currentSettings == null) {
                val firstActive = dao.getActiveSlotsOnce().firstOrNull()?.id
                dao.saveSettings(
                    AppSettingsEntity(
                        selectedSlotId = firstActive,
                        gapThresholdDays = AppSettingsEntity.DEFAULT_GAP_THRESHOLD_DAYS
                    )
                )
            }
        }
    }

    suspend fun selectSlot(slotId: String) {
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(selectedSlotId = slotId))
    }

    suspend fun updateGapThresholdDays(days: Int) {
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(gapThresholdDays = days.coerceIn(1, 365)))
    }

    suspend fun setNightAmberMode(enabled: Boolean) {
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(nightAmberMode = enabled))
    }

    suspend fun setOnRampChimeEnabled(enabled: Boolean) {
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(onRampChimeEnabled = enabled))
    }

    suspend fun setOverviewSortMode(mode: String) {
        val normalized = when (mode) {
            OverviewSortMode.RECENT, OverviewSortMode.QUIET -> mode
            else -> OverviewSortMode.MANUAL
        }
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(overviewSortMode = normalized))
    }

    suspend fun recordSuccessfulExport(): Long {
        val now = timeProvider.nowEpochMs()
        val current = dao.getSettingsOnce() ?: AppSettingsEntity()
        dao.saveSettings(current.copy(lastExportedAtEpochMs = now))
        return now
    }

    suspend fun moveActiveSlot(slotId: String, delta: Int): Boolean {
        if (delta == 0) return false
        return database.withTransaction {
            val active = dao.getActiveSlotsOnce().toMutableList()
            val currentIdx = active.indexOfFirst { it.id == slotId }
            if (currentIdx == -1) return@withTransaction false
            val targetIdx = currentIdx + delta
            if (targetIdx !in active.indices) return@withTransaction false

            val moved = active.removeAt(currentIdx)
            active.add(targetIdx, moved)

            val now = timeProvider.nowEpochMs()
            active.forEachIndexed { index, slot ->
                if (slot.sortOrder != index) {
                    dao.updateSlot(slot.copy(sortOrder = index, updatedAtEpochMs = now))
                }
            }
            true
        }
    }

    suspend fun startOnRamp(slotId: String): ActiveSessionEntity {
        val now = timeProvider.nowEpochMs()
        val session = ActiveSessionEntity(
            slotId = slotId,
            phase = SessionPhase.ON_RAMP,
            startedAtEpochMs = now,
            onRampStartedAtEpochMs = now,
            keepGoingStartedAtEpochMs = null,
            pausedAtEpochMs = null,
            accumulatedPausedMs = 0L,
            onRampDurationMs = ActiveSessionEntity.DEFAULT_ON_RAMP_MS
        )
        dao.saveActiveSession(session)
        selectSlot(slotId)
        return session
    }

    suspend fun transitionToKeepGoing() {
        val existing = dao.getActiveSessionOnce() ?: return
        val now = timeProvider.nowEpochMs()
        val extraPaused = existing.pausedAtEpochMs?.let { (now - it).coerceAtLeast(0L) } ?: 0L
        dao.saveActiveSession(
            existing.copy(
                phase = SessionPhase.KEEP_GOING,
                keepGoingStartedAtEpochMs = existing.keepGoingStartedAtEpochMs ?: now,
                pausedAtEpochMs = null,
                accumulatedPausedMs = existing.accumulatedPausedMs + extraPaused
            )
        )
    }

    suspend fun togglePauseActiveSession() {
        val existing = dao.getActiveSessionOnce() ?: return
        val now = timeProvider.nowEpochMs()
        val updated = if (existing.pausedAtEpochMs == null) {
            existing.copy(pausedAtEpochMs = now)
        } else {
            val pausedDelta = (now - existing.pausedAtEpochMs).coerceAtLeast(0L)
            existing.copy(
                pausedAtEpochMs = null,
                accumulatedPausedMs = existing.accumulatedPausedMs + pausedDelta
            )
        }
        dao.saveActiveSession(updated)
    }

    suspend fun cancelActiveSession() {
        dao.clearActiveSession()
    }

    suspend fun saveSessionAndLeave(
        slotId: String,
        whatIDid: String,
        nextMove: String,
        easiestAction: String? = null,
        explicitDurationSeconds: Long? = null,
        usedTimer: Boolean = false
    ): SessionRecordEntity? {
        return database.withTransaction {
            val slot = dao.getSlotById(slotId) ?: return@withTransaction null
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            val now = timeProvider.nowEpochMs()
            val active = dao.getActiveSessionOnce()

            val computedUsedTimer = usedTimer || (active != null && active.slotId == slotId)
            val durationSeconds = when {
                explicitDurationSeconds != null -> explicitDurationSeconds.coerceAtLeast(0L)
                active != null && active.slotId == slotId -> (active.elapsedActiveMs(now) / 1000L).coerceAtLeast(0L)
                else -> 0L
            }

            val gapDays = GapCalculator.fullDaysElapsed(slot.lastSavedAtEpochMs, now) ?: 0
            val wasReentry = GapCalculator.isGapReentry(
                lastSavedAtEpochMs = slot.lastSavedAtEpochMs,
                nowEpochMs = now,
                thresholdDays = settings.gapThresholdDays
            )

            val cleanedNextMove = nextMove.trim().ifEmpty { slot.nextMove }
            val cleanedWhatIDid = whatIDid.trim().ifEmpty {
                if (computedUsedTimer && durationSeconds >= 60L) {
                    "Picked up for ${durationSeconds / 60L} min."
                } else {
                    "Saved quick check-in."
                }
            }
            val cleanedEasiest = easiestAction?.trim()?.ifEmpty { null } ?: slot.easiestAction

            val record = SessionRecordEntity(
                id = UUID.randomUUID().toString(),
                slotId = slot.id,
                recordedAtEpochMs = now,
                durationSeconds = durationSeconds,
                usedTimer = computedUsedTimer,
                whatIDid = cleanedWhatIDid,
                nextMoveSet = cleanedNextMove,
                easiestActionAtSave = cleanedEasiest,
                wasReentryAfterGap = wasReentry,
                gapDaysBeforeSession = gapDays,
                photoAttachedAtSave = !slot.photoFileName.isNullOrBlank()
            )
            dao.insertRecordIgnore(record)

            val totalCount = dao.countRecordsForSlot(slot.id)
            dao.updateSlot(
                slot.copy(
                    lastDid = cleanedWhatIDid,
                    nextMove = cleanedNextMove,
                    easiestAction = cleanedEasiest,
                    lastSavedAtEpochMs = now,
                    totalSessions = totalCount,
                    updatedAtEpochMs = now
                )
            )
            if (active != null && active.slotId == slotId) {
                dao.clearActiveSession()
            }
            record
        }
    }

    suspend fun createSlot(
        title: String,
        iconKey: String,
        nextMove: String,
        easiestAction: String,
        lastDid: String = ""
    ): SlotEntity {
        return database.withTransaction {
            val now = timeProvider.nowEpochMs()
            val cleanNext = nextMove.trim()
            val cleanEasiest = easiestAction.trim().ifEmpty { cleanNext }
            val slot = SlotEntity(
                id = UUID.randomUUID().toString(),
                title = title.trim(),
                iconKey = iconKey.ifBlank { "box" },
                lastDid = lastDid.trim(),
                nextMove = cleanNext,
                easiestAction = cleanEasiest,
                photoFileName = null,
                lastSavedAtEpochMs = null,
                totalSessions = 0,
                isArchived = false,
                sortOrder = dao.nextSortOrder(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            dao.insertSlotIgnore(slot)
            dao.saveSettings(
                (dao.getSettingsOnce() ?: AppSettingsEntity()).copy(selectedSlotId = slot.id)
            )
            slot
        }
    }

    suspend fun updateSlotDetails(
        slotId: String,
        title: String,
        iconKey: String,
        lastDid: String,
        nextMove: String,
        easiestAction: String
    ) {
        val existing = dao.getSlotById(slotId) ?: return
        val now = timeProvider.nowEpochMs()
        dao.updateSlot(
            existing.copy(
                title = title.trim().ifEmpty { existing.title },
                iconKey = iconKey.ifBlank { existing.iconKey },
                lastDid = lastDid.trim(),
                nextMove = nextMove.trim().ifEmpty { existing.nextMove },
                easiestAction = easiestAction.trim().ifEmpty { nextMove.trim().ifEmpty { existing.easiestAction } },
                updatedAtEpochMs = now
            )
        )
    }

    suspend fun setSlotPhoto(slotId: String, newPhotoFileName: String?): String? {
        val existing = dao.getSlotById(slotId) ?: return null
        val previous = existing.photoFileName
        dao.updateSlot(
            existing.copy(
                photoFileName = newPhotoFileName,
                updatedAtEpochMs = timeProvider.nowEpochMs()
            )
        )
        return previous
    }

    suspend fun archiveSlot(slotId: String) {
        database.withTransaction {
            val slot = dao.getSlotById(slotId) ?: return@withTransaction
            dao.updateSlot(
                slot.copy(
                    isArchived = true,
                    updatedAtEpochMs = timeProvider.nowEpochMs()
                )
            )
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            if (settings.selectedSlotId == slotId) {
                val nextActive = dao.getActiveSlotsOnce().firstOrNull()?.id
                dao.saveSettings(settings.copy(selectedSlotId = nextActive))
            }
            val active = dao.getActiveSessionOnce()
            if (active != null && active.slotId == slotId) {
                dao.clearActiveSession()
            }
        }
    }

    suspend fun restoreSlot(slotId: String) {
        database.withTransaction {
            val slot = dao.getSlotById(slotId) ?: return@withTransaction
            dao.updateSlot(
                slot.copy(
                    isArchived = false,
                    updatedAtEpochMs = timeProvider.nowEpochMs()
                )
            )
            val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
            if (settings.selectedSlotId == null) {
                dao.saveSettings(settings.copy(selectedSlotId = slotId))
            }
        }
    }

    suspend fun exportBackupJson(): String {
        val slots = dao.getAllSlotsOnce()
        val records = dao.getAllRecordsOnce()
        val settings = dao.getSettingsOnce() ?: AppSettingsEntity()
        val payload = BackupPayload(
            exportedAtEpochMs = timeProvider.nowEpochMs(),
            gapThresholdDays = settings.gapThresholdDays,
            selectedSlotId = settings.selectedSlotId,
            slots = slots.map { s ->
                BackupSlot(
                    id = s.id,
                    title = s.title,
                    iconKey = s.iconKey,
                    lastDid = s.lastDid,
                    nextMove = s.nextMove,
                    easiestAction = s.easiestAction,
                    lastSavedAtEpochMs = s.lastSavedAtEpochMs,
                    totalSessions = s.totalSessions,
                    isArchived = s.isArchived,
                    sortOrder = s.sortOrder,
                    createdAtEpochMs = s.createdAtEpochMs,
                    updatedAtEpochMs = s.updatedAtEpochMs
                )
            },
            records = records.map { r ->
                BackupRecord(
                    id = r.id,
                    slotId = r.slotId,
                    recordedAtEpochMs = r.recordedAtEpochMs,
                    durationSeconds = r.durationSeconds,
                    usedTimer = r.usedTimer,
                    whatIDid = r.whatIDid,
                    nextMoveSet = r.nextMoveSet,
                    easiestActionAtSave = r.easiestActionAtSave,
                    wasReentryAfterGap = r.wasReentryAfterGap,
                    gapDaysBeforeSession = r.gapDaysBeforeSession,
                    photoAttachedAtSave = r.photoAttachedAtSave
                )
            }
        )
        return BackupJsonCodec.encode(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<ImportSummary> {
        val parsed = BackupJsonCodec.decode(rawJson)
        if (parsed is BackupParseResult.Error) {
            return Result.failure(IllegalArgumentException(parsed.message))
        }
        val payload = (parsed as BackupParseResult.Success).payload
        return try {
            val summary = database.withTransaction {
                var slotsAdded = 0
                var slotsUpdated = 0
                var slotsUnchanged = 0
                var recordsAdded = 0
                var recordsSkipped = 0

                val knownSlotIds = dao.getAllSlotsOnce().map { it.id }.toMutableSet()
                val affectedSlotIds = mutableSetOf<String>()

                payload.slots.forEach { incoming ->
                    val existing = dao.getSlotById(incoming.id)
                    if (existing == null) {
                        dao.insertSlotIgnore(
                            SlotEntity(
                                id = incoming.id,
                                title = incoming.title,
                                iconKey = incoming.iconKey,
                                lastDid = incoming.lastDid,
                                nextMove = incoming.nextMove,
                                easiestAction = incoming.easiestAction,
                                photoFileName = null,
                                lastSavedAtEpochMs = incoming.lastSavedAtEpochMs,
                                totalSessions = incoming.totalSessions,
                                isArchived = incoming.isArchived,
                                sortOrder = incoming.sortOrder,
                                createdAtEpochMs = incoming.createdAtEpochMs,
                                updatedAtEpochMs = incoming.updatedAtEpochMs
                            )
                        )
                        knownSlotIds += incoming.id
                        affectedSlotIds += incoming.id
                        slotsAdded++
                    } else if (incoming.updatedAtEpochMs > existing.updatedAtEpochMs) {
                        dao.updateSlot(
                            existing.copy(
                                title = incoming.title,
                                iconKey = incoming.iconKey,
                                lastDid = incoming.lastDid,
                                nextMove = incoming.nextMove,
                                easiestAction = incoming.easiestAction,
                                // Never wipe local photo path on text-only JSON reimport.
                                photoFileName = existing.photoFileName,
                                isArchived = incoming.isArchived,
                                sortOrder = incoming.sortOrder,
                                updatedAtEpochMs = incoming.updatedAtEpochMs
                            )
                        )
                        affectedSlotIds += incoming.id
                        slotsUpdated++
                    } else {
                        slotsUnchanged++
                    }
                }

                payload.records.forEach { incomingRec ->
                    if (incomingRec.slotId !in knownSlotIds) {
                        recordsSkipped++
                        return@forEach
                    }
                    val rowId = dao.insertRecordIgnore(
                        SessionRecordEntity(
                            id = incomingRec.id,
                            slotId = incomingRec.slotId,
                            recordedAtEpochMs = incomingRec.recordedAtEpochMs,
                            durationSeconds = incomingRec.durationSeconds,
                            usedTimer = incomingRec.usedTimer,
                            whatIDid = incomingRec.whatIDid,
                            nextMoveSet = incomingRec.nextMoveSet,
                            easiestActionAtSave = incomingRec.easiestActionAtSave,
                            wasReentryAfterGap = incomingRec.wasReentryAfterGap,
                            gapDaysBeforeSession = incomingRec.gapDaysBeforeSession,
                            photoAttachedAtSave = incomingRec.photoAttachedAtSave
                        )
                    )
                    if (rowId == -1L) {
                        recordsSkipped++
                    } else {
                        recordsAdded++
                        affectedSlotIds += incomingRec.slotId
                    }
                }

                affectedSlotIds.forEach { sid ->
                    val slot = dao.getSlotById(sid) ?: return@forEach
                    val exactCount = dao.countRecordsForSlot(sid)
                    val latestTs = dao.getLatestRecordTimestampForSlot(sid)
                    val mergedLatest = listOfNotNull(slot.lastSavedAtEpochMs, latestTs).maxOrNull()
                    if (slot.totalSessions != exactCount || slot.lastSavedAtEpochMs != mergedLatest) {
                        dao.updateSlot(
                            slot.copy(
                                totalSessions = exactCount,
                                lastSavedAtEpochMs = mergedLatest
                            )
                        )
                    }
                }

                val currentSettings = dao.getSettingsOnce() ?: AppSettingsEntity()
                val nextSelected = currentSettings.selectedSlotId
                    ?: payload.selectedSlotId?.takeIf { it in knownSlotIds }
                    ?: dao.getActiveSlotsOnce().firstOrNull()?.id
                dao.saveSettings(
                    currentSettings.copy(
                        selectedSlotId = nextSelected,
                        gapThresholdDays = if (currentSettings.gapThresholdDays > 0) {
                            currentSettings.gapThresholdDays
                        } else {
                            payload.gapThresholdDays
                        }
                    )
                )

                ImportSummary(
                    slotsAdded = slotsAdded,
                    slotsUpdated = slotsUpdated,
                    slotsUnchanged = slotsUnchanged,
                    recordsAdded = recordsAdded,
                    recordsSkipped = recordsSkipped,
                    sourceSchemaVersion = payload.schemaVersion
                )
            }
            Result.success(summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val SAMPLE_WRITING_ID = "slot-sample-writing"
        const val SAMPLE_GUITAR_ID = "slot-sample-guitar"
        const val SAMPLE_GYM_ID = "slot-sample-gym"
        private const val SAMPLE_REC_WRITING_ID = "rec-sample-writing-1"
        private const val SAMPLE_REC_GUITAR_ID = "rec-sample-guitar-1"
        private const val SAMPLE_REC_GYM_ID = "rec-sample-gym-1"
    }
}
