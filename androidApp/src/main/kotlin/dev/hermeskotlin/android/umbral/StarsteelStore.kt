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
import org.json.JSONObject
import org.json.JSONArray
import dev.hermeskotlin.core.bots.FacetPreferences
import dev.hermeskotlin.core.bots.FacetIdentity
import dev.hermeskotlin.core.bots.FacetCut
import dev.hermeskotlin.core.bots.facetKey

internal data class HouseEntry(
    val id: String,
    val text: String,
    val realm: String,
    val stage: String,
    val day: String,
    val task: Boolean,
    val done: Boolean,
    val createdAt: Long,
    val category: String? = null,
    val subsection: String? = null,
    val inbox: Boolean = false,
    val pinOrder: Int? = null,
)

internal data class AgentEndpoint(
    val id: String, val sourceId: String, val agentId: String, val name: String, val publisher: String,
    val endpoint: String, val endpointType: String = "hermes", val permissions: List<String> = emptyList(),
    val cut: String = "Hex", val color: Int = 0x315FFF, val status: String = "Draft", val checkedAt: Long = 0,
    val enabled: Boolean = false, val error: String? = null, val profileId: String = "default",
)
internal data class OracleCatalog(
    val id: String, val name: String, val url: String, val enabled: Boolean = true,
    val cachedJson: String? = null, val savedAt: Long = 0, val error: String? = null,
)

internal fun List<AgentEndpoint>.disabledEndpoints(): Set<String> = filter { !it.enabled && it.status in listOf("Disconnected", "Review required", "Removed") }
    .map { it.endpoint }.toSet() - filter { it.enabled || it.status == "Sign-in required" }.map { it.endpoint }.toSet()

/** Local House records are separate from gateway settings, with no rolling capture limit. */
internal class StarsteelStore(context: Context, databaseName: String = "umbral-house.db") :
    SQLiteOpenHelper(context.applicationContext, databaseName, null, 2), FacetPreferences {
    private val mutex = Mutex()
    private val _entries = MutableStateFlow(readEntries())
    val entries = _entries.asStateFlow()
    private val _agents = MutableStateFlow(readAgents())
    val agents = _agents.asStateFlow()
    private val _catalogs = MutableStateFlow(readCatalogs())
    val catalogs = _catalogs.asStateFlow()
    private val _identities = MutableStateFlow(readIdentities())
    override val identities = _identities.asStateFlow()

    override fun saveIdentity(gateway: String, profile: String, identity: FacetIdentity) {
        writableDatabase.putRegistry(facetKey(gateway, profile), "facet", JSONObject().apply { put("cut", identity.cut.name); put("color", identity.color) })
        _identities.value = readIdentities()
    }

    private fun readIdentities() = readRegistry("facet").mapNotNull { (id, j) ->
        FacetCut.entries.firstOrNull { it.name == j.optString("cut") }?.let { id to FacetIdentity(it, j.optInt("color", 0x8B5CF6)) }
    }.toMap()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries (
            id TEXT PRIMARY KEY, text TEXT NOT NULL, realm TEXT NOT NULL, stage TEXT NOT NULL,
            day TEXT NOT NULL, task INTEGER NOT NULL, done INTEGER NOT NULL, created_at INTEGER NOT NULL,
            category TEXT, subsection TEXT, inbox INTEGER NOT NULL DEFAULT 0, pin_order INTEGER
        )""")
        db.execSQL("CREATE INDEX entries_day ON entries(day)")
        createExtras(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE entries ADD COLUMN category TEXT")
            db.execSQL("ALTER TABLE entries ADD COLUMN subsection TEXT")
            db.execSQL("ALTER TABLE entries ADD COLUMN inbox INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE entries ADD COLUMN pin_order INTEGER")
            db.execSQL("UPDATE entries SET realm='P95',subsection='67V' WHERE realm='67V'")
            db.execSQL("UPDATE entries SET realm='TVK' WHERE realm='WTHK'")
            createExtras(db)
        }
    }

    private fun createExtras(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS drafts (id TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS registry (id TEXT PRIMARY KEY, kind TEXT NOT NULL, value TEXT NOT NULL)")
    }

    suspend fun add(text: String, realm: String, stage: String, day: String, task: Boolean,
        category: String? = null, subsection: String? = null, inbox: Boolean = realm.isBlank()): String {
        require(text.isNotBlank()) { "Write a note first." }
        LocalDate.parse(day)
        require(category == null || Xanadu.entries.any { it.name == category })
        require(stage in on90Stages)
        val entry = HouseEntry(UUID.randomUUID().toString(), text.trim(), HouseRegistry.owner(realm), stage, day, task, false,
            System.currentTimeMillis(), category, subsection, inbox)
        mutate { insertOrThrow("entries", null, entry.values()) }
        return entry.id
    }

    suspend fun setDone(id: String, done: Boolean) = mutate {
        update("entries", ContentValues().apply { put("done", if (done) 1 else 0) }, "id = ?", arrayOf(id))
    }

    suspend fun update(entry: HouseEntry) = mutate {
        require(entry.text.isNotBlank())
        LocalDate.parse(entry.day)
        require(entry.category == null || Xanadu.entries.any { it.name == entry.category })
        require(entry.stage in on90Stages)
        update("entries", entry.copy(realm = HouseRegistry.owner(entry.realm)).values(), "id = ?", arrayOf(entry.id))
    }

    suspend fun pin(id: String, pinned: Boolean) = mutate {
        val next = (_entries.value.mapNotNull { it.pinOrder }.maxOrNull() ?: -1) + 1
        update("entries", ContentValues().apply { if (pinned) put("pin_order", next) else putNull("pin_order") }, "id = ?", arrayOf(id))
    }

    suspend fun movePin(id: String, offset: Int) = mutate {
        val pins = _entries.value.filter { it.pinOrder != null }.sortedBy { it.pinOrder }.toMutableList()
        val at = pins.indexOfFirst { it.id == id }; val to = at + offset
        if (at >= 0 && to in pins.indices) {
            val entry = pins.removeAt(at); pins.add(to, entry)
            beginTransaction()
            try {
                pins.forEachIndexed { i, p -> update("entries", ContentValues().apply { put("pin_order", i) }, "id = ?", arrayOf(p.id)) }
                setTransactionSuccessful()
            } finally { endTransaction() }
        }
    }

    fun draft(id: String): String = readableDatabase.query("drafts", arrayOf("value"), "id=?", arrayOf(id), null, null, null).use {
        if (it.moveToFirst()) it.getString(0) else ""
    }

    /** Small local writes complete before navigation or a send can discard the editor. */
    fun saveDraft(id: String, value: String) {
        writableDatabase.insertWithOnConflict("drafts", null, ContentValues().apply { put("id", id); put("value", value) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    suspend fun saveAgent(agent: AgentEndpoint) = mutate {
        val json = JSONObject().apply {
            put("sourceId", agent.sourceId); put("agentId", agent.agentId); put("name", agent.name); put("publisher", agent.publisher)
            put("endpoint", agent.endpoint); put("endpointType", agent.endpointType); put("permissions", JSONArray(agent.permissions))
            put("cut", agent.cut); put("color", agent.color); put("status", agent.status); put("checkedAt", agent.checkedAt)
            put("enabled", agent.enabled); put("error", agent.error); put("secretRef", "gateway/" + agent.id)
            put("profileId", agent.profileId)
        }
        putRegistry(agent.id, "agent", json)
    }

    suspend fun removeAgent(id: String) = mutate { delete("registry", "id=? AND kind='agent'", arrayOf(id)) }

    suspend fun saveCatalog(catalog: OracleCatalog) = mutate {
        putRegistry(catalog.id, "catalog", JSONObject().apply {
            put("name", catalog.name); put("url", catalog.url); put("enabled", catalog.enabled)
            put("cachedJson", catalog.cachedJson); put("savedAt", catalog.savedAt); put("error", catalog.error)
        })
    }

    private fun SQLiteDatabase.putRegistry(id: String, kind: String, value: JSONObject) {
        insertWithOnConflict("registry", null, ContentValues().apply { put("id", id); put("kind", kind); put("value", value.toString()) }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun readRegistry(kind: String): List<Pair<String, JSONObject>> = buildList {
        readableDatabase.query("registry", arrayOf("id", "value"), "kind=?", arrayOf(kind), null, null, "id").use { c ->
            while (c.moveToNext()) runCatching { c.getString(0) to JSONObject(c.getString(1)) }.getOrNull()?.let(::add)
        }
    }
    private fun readAgents() = readRegistry("agent").map { (id, j) ->
        val permissions = j.optJSONArray("permissions") ?: JSONArray()
        AgentEndpoint(id, j.optString("sourceId"), j.optString("agentId"), j.optString("name"), j.optString("publisher"), j.optString("endpoint"),
            j.optString("endpointType", "hermes"), (0 until permissions.length()).map { permissions.getString(it) },
            j.optString("cut", "Hex"), j.optInt("color", 0x315FFF), j.optString("status", "Draft"), j.optLong("checkedAt"),
            j.optBoolean("enabled"), j.optString("error").takeUnless { it.isBlank() || it == "null" }, j.optString("profileId", "default"))
    }
    private fun readCatalogs() = readRegistry("catalog").map { (id, j) -> OracleCatalog(id, j.optString("name"), j.optString("url"),
        j.optBoolean("enabled"), j.optString("cachedJson").takeUnless { it.isBlank() || it == "null" }, j.optLong("savedAt"),
        j.optString("error").takeUnless { it.isBlank() || it == "null" }) }

    /** Idempotent: older captures survive, and revisiting Launch never duplicates them. */
    suspend fun importCaptures(captures: List<QuickCapture>) {
        if (captures.isEmpty()) return
        mutate {
            beginTransaction()
            try {
                captures.forEach { capture ->
                    if (capture.text.isNotBlank()) {
                        val day = Instant.ofEpochMilli(capture.createdAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                        val entry = HouseEntry("legacy/${capture.id}", capture.text, HouseRegistry.owner(capture.realm), "Seed", day, false, false, capture.createdAtMillis,
                            subsection = "67V".takeIf { capture.realm == "67V" })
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
            _agents.value = readAgents()
            _catalogs.value = readCatalogs()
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
            val category = cursor.getColumnIndexOrThrow("category")
            val subsection = cursor.getColumnIndexOrThrow("subsection")
            val inbox = cursor.getColumnIndexOrThrow("inbox")
            val pin = cursor.getColumnIndexOrThrow("pin_order")
            while (cursor.moveToNext()) add(HouseEntry(cursor.getString(id), cursor.getString(text), cursor.getString(realm),
                cursor.getString(stage), cursor.getString(day), cursor.getInt(task) != 0, cursor.getInt(done) != 0, cursor.getLong(created),
                cursor.getString(category), cursor.getString(subsection), cursor.getInt(inbox) != 0, if (cursor.isNull(pin)) null else cursor.getInt(pin)))
        }
    }

    private fun HouseEntry.values() = ContentValues().apply {
        put("id", id); put("text", text); put("realm", realm); put("stage", stage); put("day", day)
        put("task", if (task) 1 else 0); put("done", if (done) 1 else 0); put("created_at", createdAt)
        put("category", category); put("subsection", subsection); put("inbox", if (inbox) 1 else 0)
        if (pinOrder == null) putNull("pin_order") else put("pin_order", pinOrder)
    }
}
