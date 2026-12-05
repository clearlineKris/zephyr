package dev.hermeskotlin.android.umbral

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dev.hermeskotlin.core.settings.QuickCapture
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class HouseEntry(
    val id: String,
    val text: String,
    val realm: String,
    val stage: String,
    val day: String,
    val task: Boolean,
    val done: Boolean,
    val createdAt: Long,
)

/** Local House records are separate from gateway settings, with no rolling capture limit. */
internal class StarsteelStore(context: Context, databaseName: String = "umbral-house.db") :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, 1) {
    private val mutex = Mutex()
    private val _entries = MutableStateFlow(readEntries())
    val entries = _entries.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries (
            id TEXT PRIMARY KEY, text TEXT NOT NULL, realm TEXT NOT NULL, stage TEXT NOT NULL,
            day TEXT NOT NULL, task INTEGER NOT NULL, done INTEGER NOT NULL, created_at INTEGER NOT NULL
        )""")
        db.execSQL("CREATE INDEX entries_day ON entries(day)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    suspend fun add(text: String, realm: String, stage: String, day: String, task: Boolean): String {
        require(text.isNotBlank()) { "Write a note first." }
        LocalDate.parse(day)
        val entry = HouseEntry(UUID.randomUUID().toString(), text.trim(), realm, stage, day, task, false, System.currentTimeMillis())
        mutate { insertOrThrow("entries", null, entry.values()) }
        return entry.id
    }

    suspend fun setDone(id: String, done: Boolean) = mutate {
        update("entries", ContentValues().apply { put("done", if (done) 1 else 0) }, "id = ?", arrayOf(id))
    }

    /** Idempotent: older captures survive, and revisiting Launch never duplicates them. */
    suspend fun importCaptures(captures: List<QuickCapture>) {
        if (captures.isEmpty()) return
        mutate {
            beginTransaction()
            try {
                captures.forEach { capture ->
                    if (capture.text.isNotBlank()) {
                        val day = Instant.ofEpochMilli(capture.createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                        val entry = HouseEntry("legacy/${capture.id}", capture.text, capture.realm, "Seed", day, false, false, capture.createdAtMillis)
                        insertWithOnConflict("entries", null, entry.values(), SQLiteDatabase.CONFLICT_IGNORE)
                    }
                }
                setTransactionSuccessful()
            } finally { endTransaction() }
        }
    }

    private suspend fun mutate(write: SQLiteDatabase.() -> Unit) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writableDatabase.write()
            _entries.value = readEntries()
        }
    }

    private fun readEntries(): List<HouseEntry> = buildList {
        readableDatabase.query("entries", null, null, null, null, null, "created_at DESC, id ASC").use { cursor ->
            val id = cursor.getColumnIndexOrThrow("id")
            val text = cursor.getColumnIndexOrThrow("text")
            val realm = cursor.getColumnIndexOrThrow("realm")
            val stage = cursor.getColumnIndexOrThrow("stage")
            val day = cursor.getColumnIndexOrThrow("day")
            val task = cursor.getColumnIndexOrThrow("task")
            val done = cursor.getColumnIndexOrThrow("done")
            val created = cursor.getColumnIndexOrThrow("created_at")
            while (cursor.moveToNext()) add(HouseEntry(cursor.getString(id), cursor.getString(text), cursor.getString(realm),
                cursor.getString(stage), cursor.getString(day), cursor.getInt(task) != 0, cursor.getInt(done) != 0, cursor.getLong(created)))
        }
    }

    private fun HouseEntry.values() = ContentValues().apply {
        put("id", id); put("text", text); put("realm", realm); put("stage", stage); put("day", day)
        put("task", if (task) 1 else 0); put("done", if (done) 1 else 0); put("created_at", createdAt)
    }
}
