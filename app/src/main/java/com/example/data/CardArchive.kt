package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** The private backup: one zip with the notes, the cards, the reminders and every picture. */
object CardArchive {
    class Contents(val notes: String, val sets: List<FutureSet>, val reminders: List<ReminderEntity>, val slotPhotos: Map<String, String>)

    private val SAFE_NAME = Regex("[A-Za-z0-9_-]+\\.jpg")

    fun write(
        out: OutputStream, notes: String, sets: List<FutureSet>, reminders: List<ReminderEntity>, images: PhotoStorage,
        slotPhotos: Map<String, String> = emptyMap(), photos: PhotoStorage? = null
    ) {
        ZipOutputStream(out).use { zip ->
            fun text(name: String, body: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray()); zip.closeEntry()
            }
            fun picture(folder: String, name: String, from: PhotoStorage) {
                val file = from.file(name)?.takeIf { it.exists() } ?: return
                zip.putNextEntry(ZipEntry("$folder/$name"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            text("notes.json", notes)
            text("cards.json", encode(sets, reminders, slotPhotos))
            sets.flatMap { s -> s.rawParts.mapNotNull { it.imageFile } }.distinct().forEach { picture("images", it, images) }
            if (photos != null) slotPhotos.values.forEach { picture("photos", it, photos) }
        }
    }

    /** Pictures are unpacked under their own names. */
    fun read(input: InputStream, images: PhotoStorage, photos: PhotoStorage? = null): Contents {
        var notes: String? = null
        var cards: String? = null
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "notes.json" -> notes = zip.readBytes().decodeToString()
                    entry.name == "cards.json" -> cards = zip.readBytes().decodeToString()
                    entry.name.startsWith("images/") -> unpack(zip, entry, images)
                    entry.name.startsWith("photos/") && photos != null -> unpack(zip, entry, photos)
                }
            }
        }
        if (notes == null || cards == null) error("This isn't a Continue backup.")
        return decode(notes, cards)
    }

    private fun unpack(zip: ZipInputStream, entry: ZipEntry, into: PhotoStorage) {
        val name = entry.name.substringAfter('/')
        val file = (if (SAFE_NAME.matches(name)) into.file(name) else null) ?: return
        if (file.exists()) return
        val temp = File(file.parentFile, "$name.part")
        temp.outputStream().use { zip.copyTo(it) }
        temp.renameTo(file)
    }

    private fun encode(sets: List<FutureSet>, reminders: List<ReminderEntity>, slotPhotos: Map<String, String>): String = JSONObject()
        .put("version", 1)
        .put("sets", JSONArray(sets.map { s ->
            JSONObject()
                .put("id", s.id).put("slotId", s.set.slotId).put("starred", s.set.starred)
                .put("created", s.set.createdAtEpochMs).put("updated", s.set.updatedAtEpochMs)
                .put("shown", s.set.lastShownAtEpochMs).put("done", s.set.lastDoneAtEpochMs)
                .put("parts", JSONArray(s.parts.map { p ->
                    JSONObject().put("id", p.id).put("text", p.text).put("image", p.imageFile)
                }))
        }))
        .put("reminders", JSONArray(reminders.map { r ->
            JSONObject().put("id", r.id).put("slotId", r.slotId).put("minute", r.minuteOfDay)
                .put("days", r.daysMask).put("on", r.enabled)
        }))
        .put("slotPhotos", JSONObject(slotPhotos))
        .toString()

    private fun decode(notes: String, raw: String): Contents {
        val root = JSONObject(raw)
        check(root.optInt("version") == 1) { "This backup is from a newer Continue." }
        fun JSONObject.time(key: String) = if (isNull(key)) null else optLong(key)
        fun JSONArray?.objects() = (0 until (this?.length() ?: 0)).map { this!!.getJSONObject(it) }
        val sets = root.optJSONArray("sets").objects().map { s ->
            val id = s.getString("id")
            FutureSet(
                FutureSetEntity(
                    id, s.getString("slotId"), s.optBoolean("starred"), s.optLong("created"), s.optLong("updated"),
                    s.time("shown"), s.time("done")
                ),
                s.optJSONArray("parts").objects().mapIndexed { i, p ->
                    val image = if (p.isNull("image")) null else p.getString("image").takeIf(SAFE_NAME::matches)
                    FuturePartEntity(p.getString("id"), id, i, p.optString("text"), image)
                }
            )
        }
        val reminders = root.optJSONArray("reminders").objects().map { r ->
            ReminderEntity(
                r.getString("id"), r.getString("slotId"), r.getInt("minute").coerceIn(0, 1439),
                r.optInt("days", ReminderEntity.ALL_DAYS), r.optBoolean("on", true)
            )
        }
        val photos = root.optJSONObject("slotPhotos")
        val slotPhotos = photos?.keys()?.asSequence().orEmpty().associateWith { photos!!.getString(it) }.filterValues(SAFE_NAME::matches)
        return Contents(notes, sets, reminders, slotPhotos)
    }
}
