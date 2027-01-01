package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ContinueRepository(
    private val database: ContinueDatabase,
    private val clock: TimeProvider = SystemTimeProvider,
    private val cardImages: PhotoStorage? = null
) {
    val dao = database.continueDao()

    val slots: Flow<List<SlotEntity>> = dao.observeSlots()
    val records: Flow<List<SessionRecordEntity>> = dao.observeRecords()
    val sets: Flow<List<FutureSet>> = dao.observeSets()
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()
    val settings: Flow<AppSettingsEntity> = dao.observeSettings().map { it ?: AppSettingsEntity() }

    private fun now() = clock.nowEpochMs()
    private fun newId() = UUID.randomUUID().toString()

    suspend fun currentSettings() = dao.settings() ?: AppSettingsEntity()

    suspend fun changeSettings(change: (AppSettingsEntity) -> AppSettingsEntity) =
        database.withTransaction { dao.saveSettings(change(currentSettings())) }

    // Seeded rows count as never edited, so a restored backup always wins over them.
    suspend fun ensureInitialized(starters: Map<String, List<List<String>>> = emptyMap()) = database.withTransaction {
        val settings = currentSettings()
        if (settings.seeded) return@withTransaction
        listOf(
            SlotEntity(
                id = GYM_ID, title = "Gym", iconKey = "gym", sortOrder = 0,
                nextMove = "Cap on, shoes on.", easiestAction = "Cap on, shoes on. Walk out the door.",
                createdAtEpochMs = now(), updatedAtEpochMs = 0L
            ),
            SlotEntity(
                id = GUITAR_ID, title = "Guitar", iconKey = "guitar", sortOrder = 1,
                nextMove = "Pick it up and play one chord.", easiestAction = "Pick it up. That's all.",
                createdAtEpochMs = now(), updatedAtEpochMs = 0L
            )
        ).forEach { slot ->
            dao.insertSlot(slot)
            starters[slot.id].orEmpty().forEachIndexed { i, parts ->
                val id = "starter-${slot.id}-$i"
                dao.insertSet(FutureSetEntity(id, slot.id, createdAtEpochMs = now() - i, updatedAtEpochMs = 0L))
                parts.forEachIndexed { p, text -> dao.putPart(FuturePartEntity("$id-$p", id, p, text)) }
            }
        }
        dao.saveSettings(settings.copy(seeded = true))
    }

    // Slots

    suspend fun createSlot(title: String, iconKey: String, nextMove: String, easiest: String, lastDid: String): SlotEntity {
        val slot = SlotEntity(
            id = newId(), title = title.trim(), iconKey = iconKey.ifBlank { "box" }, lastDid = lastDid.trim(),
            nextMove = nextMove.trim(), easiestAction = easiest.trim(), sortOrder = dao.nextSortOrder(),
            createdAtEpochMs = now(), updatedAtEpochMs = now()
        )
        dao.insertSlot(slot)
        return slot
    }

    suspend fun changeSlot(id: String, change: (SlotEntity) -> SlotEntity) = database.withTransaction {
        dao.slot(id)?.let { dao.updateSlot(change(it).copy(updatedAtEpochMs = now())) }
    }

    suspend fun setSlotPhoto(slotId: String, fileName: String?): String? {
        val previous = dao.slot(slotId)?.photoFileName
        changeSlot(slotId) { it.copy(photoFileName = fileName) }
        return previous
    }

    suspend fun moveSlot(id: String, delta: Int) = database.withTransaction {
        val active = dao.slots().filter { !it.isArchived }.toMutableList()
        val from = active.indexOfFirst { it.id == id }
        val to = from + delta
        if (from == -1 || to !in active.indices) return@withTransaction
        active.add(to, active.removeAt(from))
        active.forEachIndexed { i, slot ->
            if (slot.sortOrder != i) dao.updateSlot(slot.copy(sortOrder = i, updatedAtEpochMs = now()))
        }
    }

    // Going and coming back

    suspend fun markShown(setId: String) {
        dao.set(setId)?.let { dao.updateSet(it.set.copy(lastShownAtEpochMs = now())) }
    }

    suspend fun go(slotId: String, setId: String?) {
        dao.slot(slotId)?.let { dao.updateSlot(it.copy(goSetId = setId, goAtEpochMs = now())) }
    }

    /** Logs it and returns the record with the set whose ending is now unlocked, if there is one. */
    suspend fun didIt(slotId: String): Pair<SessionRecordEntity, FutureSet?>? = database.withTransaction {
        val slot = dao.slot(slotId) ?: return@withTransaction null
        val earned = FutureRules.earned(slot, dao.setsFor(slotId), now())
        val record = SessionRecordEntity(newId(), slotId, now(), nextMoveSet = slot.nextMove)
        dao.insertRecord(record)
        dao.updateSlot(
            slot.copy(lastSavedAtEpochMs = now(), goSetId = null, goAtEpochMs = null, updatedAtEpochMs = now())
        )
        earned?.let { dao.updateSet(it.set.copy(lastDoneAtEpochMs = now())) }
        record to earned
    }

    /** Blank fields leave the old notes alone. */
    suspend fun noteWhereIStopped(recordId: String, stopped: String, nextMove: String) = database.withTransaction {
        val record = dao.record(recordId) ?: return@withTransaction
        val slot = dao.slot(record.slotId) ?: return@withTransaction
        val did = stopped.trim()
        val next = nextMove.trim().ifEmpty { slot.nextMove }
        dao.updateRecord(record.copy(whatIDid = did, nextMoveSet = next))
        dao.updateSlot(slot.copy(lastDid = did.ifEmpty { slot.lastDid }, nextMove = next, updatedAtEpochMs = now()))
    }

    // Sets

    suspend fun createSet(slotId: String, parts: List<Pair<String, String?>>, createdAt: Long = now()): String =
        database.withTransaction {
            val id = newId()
            dao.insertSet(FutureSetEntity(id, slotId, createdAtEpochMs = createdAt, updatedAtEpochMs = now()))
            parts.forEachIndexed { i, (text, image) -> dao.putPart(FuturePartEntity(newId(), id, i, text, image)) }
            id
        }

    suspend fun createSets(slotId: String, sets: List<List<String>>) = database.withTransaction {
        val t = now()
        sets.forEachIndexed { i, parts -> createSet(slotId, parts.map { it to null }, t - i) }
    }

    private suspend fun touch(setId: String) {
        dao.set(setId)?.let { dao.updateSet(it.set.copy(updatedAtEpochMs = now())) }
    }

    suspend fun star(setId: String, on: Boolean) {
        dao.set(setId)?.let { dao.updateSet(it.set.copy(starred = on, updatedAtEpochMs = now())) }
    }

    suspend fun addParts(setId: String, images: List<String?>) = database.withTransaction {
        val start = (dao.set(setId)?.parts?.maxOfOrNull { it.position } ?: -1) + 1
        images.forEachIndexed { i, image -> dao.putPart(FuturePartEntity(newId(), setId, start + i, "", image)) }
        touch(setId)
    }

    /** New pictures go to parts that have none yet, in order, and then become parts of their own. */
    suspend fun attachImages(setId: String, images: List<String>) = database.withTransaction {
        val left = images.toMutableList()
        dao.set(setId)?.parts?.filter { it.imageFile == null }?.forEach { part ->
            if (left.isNotEmpty()) dao.putPart(part.copy(imageFile = left.removeAt(0)))
        }
        addParts(setId, left)
    }

    suspend fun changePart(partId: String, change: (FuturePartEntity) -> FuturePartEntity) = database.withTransaction {
        val part = dao.part(partId) ?: return@withTransaction
        dao.putPart(change(part))
        touch(part.setId)
    }

    suspend fun removePart(partId: String) = database.withTransaction {
        val part = dao.part(partId) ?: return@withTransaction
        dao.deletePart(partId)
        touch(part.setId)
    }

    suspend fun movePart(partId: String, delta: Int) = database.withTransaction {
        val part = dao.part(partId) ?: return@withTransaction
        val parts = dao.set(part.setId)?.parts?.toMutableList() ?: return@withTransaction
        val from = parts.indexOfFirst { it.id == partId }
        val to = from + delta
        if (to !in parts.indices) return@withTransaction
        parts.add(to, parts.removeAt(from))
        parts.forEachIndexed { i, p -> if (p.position != i) dao.putPart(p.copy(position = i)) }
        touch(part.setId)
    }

    suspend fun deleteIfEmpty(setId: String) {
        if (dao.set(setId)?.filled?.isEmpty() == true) dao.deleteSet(setId)
    }

    /** Pictures no card uses any more: deleted cards, and shares that were never finished. */
    suspend fun cleanImages() {
        val images = cardImages ?: return
        val used = dao.sets().flatMap { s -> s.rawParts.mapNotNull { it.imageFile } }.toSet()
        images.names().filter { it !in used }.forEach(images::deletePhoto)
    }

    // Backup

    suspend fun exportBackupJson(): String = BackupJsonCodec.encode(
        BackupPayload(
            exportedAtEpochMs = now(),
            gapThresholdDays = currentSettings().gapThresholdDays,
            slots = dao.slots().map { s ->
                BackupSlot(
                    s.id, s.title, s.iconKey, s.lastDid, s.nextMove, s.easiestAction, s.lastSavedAtEpochMs,
                    s.isArchived, s.sortOrder, s.createdAtEpochMs, s.updatedAtEpochMs
                )
            },
            records = dao.records().map { r ->
                BackupRecord(r.id, r.slotId, r.recordedAtEpochMs, r.durationSeconds, r.whatIDid, r.nextMoveSet)
            }
        )
    )

    suspend fun importBackupJson(rawJson: String): Result<ImportSummary> {
        val payload = when (val parsed = BackupJsonCodec.decode(rawJson)) {
            is BackupParseResult.Error -> return Result.failure(IllegalArgumentException(parsed.message))
            is BackupParseResult.Success -> parsed.payload
        }
        return runCatching {
            database.withTransaction {
                var added = 0; var updated = 0; var same = 0; var records = 0; var skipped = 0
                payload.slots.forEach { s ->
                    val old = dao.slot(s.id)
                    val base = old ?: SlotEntity(
                        id = s.id, title = s.title, iconKey = s.iconKey, nextMove = s.nextMove,
                        createdAtEpochMs = s.createdAtEpochMs, updatedAtEpochMs = s.updatedAtEpochMs
                    )
                    val merged = base.copy(
                        title = s.title, iconKey = s.iconKey, lastDid = s.lastDid, nextMove = s.nextMove,
                        easiestAction = s.easiestAction, isArchived = s.isArchived, sortOrder = s.sortOrder,
                        lastSavedAtEpochMs = listOfNotNull(base.lastSavedAtEpochMs, s.lastSavedAtEpochMs).maxOrNull(),
                        updatedAtEpochMs = s.updatedAtEpochMs
                    )
                    when {
                        old == null -> { dao.insertSlot(merged); added++ }
                        s.updatedAtEpochMs > old.updatedAtEpochMs -> { dao.updateSlot(merged); updated++ }
                        else -> same++
                    }
                }
                val known = dao.slots().map { it.id }.toSet()
                payload.records.forEach { r ->
                    val isNew = r.slotId in known && dao.insertRecord(
                        SessionRecordEntity(r.id, r.slotId, r.recordedAtEpochMs, r.durationSeconds, r.whatIDid, r.nextMoveSet)
                    ) != -1L
                    if (isNew) records++ else skipped++
                }
                dao.slots().forEach { s ->
                    val latest = listOfNotNull(s.lastSavedAtEpochMs, dao.latestRecordTime(s.id)).maxOrNull()
                    if (latest != s.lastSavedAtEpochMs) dao.updateSlot(s.copy(lastSavedAtEpochMs = latest))
                }
                ImportSummary(added, updated, same, records, skipped, payload.schemaVersion)
            }
        }
    }

    /** Cards and reminders from a private backup. Returns how many sets were added or updated. */
    suspend fun importCards(sets: List<FutureSet>, reminders: List<ReminderEntity>): Int = database.withTransaction {
        val known = dao.slots().map { it.id }.toSet()
        var count = 0
        sets.filter { it.set.slotId in known }.forEach { s ->
            val old = dao.set(s.id)
            if (old != null && old.set.updatedAtEpochMs >= s.set.updatedAtEpochMs) return@forEach
            if (old == null) dao.insertSet(s.set) else { dao.updateSet(s.set); dao.deleteParts(s.id) }
            s.rawParts.forEach { dao.putPart(it) }
            count++
        }
        reminders.filter { it.slotId in known && dao.reminder(it.id) == null }.forEach { dao.putReminder(it) }
        count
    }

    companion object {
        const val GYM_ID = "slot-gym"
        const val GUITAR_ID = "slot-guitar"
    }
}
