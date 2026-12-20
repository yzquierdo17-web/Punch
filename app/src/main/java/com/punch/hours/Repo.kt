package com.punch.hours

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.util.UUID

/** Single source of truth, shared by the UI and the notification buttons. Saved as JSON on the device. */
object Repo {
    private const val PREFS = "punch"
    private const val KEY = "data"
    private lateinit var app: Context
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> get() = _data

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        _data.value = load()
    }

    // ---------- clock actions ----------
    fun clockIn(note: String) {
        if (_data.value.active != null) return
        commit(_data.value.copy(shifts = _data.value.shifts + Shift(newId(), System.currentTimeMillis(), null, emptyList(), note.trim())))
    }

    fun clockOut(note: String? = null) {
        val a = _data.value.active ?: return
        val now = System.currentTimeMillis()
        val breaks = if (a.onBreak) a.breaks.dropLast(1) + a.breaks.last().copy(end = now) else a.breaks
        replace(a.copy(end = now, breaks = breaks, note = note?.trim() ?: a.note))
    }

    fun toggleBreak() {
        val a = _data.value.active ?: return
        val now = System.currentTimeMillis()
        val breaks = if (a.onBreak) a.breaks.dropLast(1) + a.breaks.last().copy(end = now) else a.breaks + Break(now, null)
        replace(a.copy(breaks = breaks))
    }

    fun setActiveNote(note: String) {
        val a = _data.value.active ?: return
        if (a.note != note) replace(a.copy(note = note), notify = false)
    }

    // ---------- editing ----------
    fun upsert(shift: Shift) {
        val list = _data.value.shifts
        commit(_data.value.copy(shifts = if (list.any { it.id == shift.id }) list.map { if (it.id == shift.id) shift else it } else list + shift))
    }

    fun delete(id: String) = commit(_data.value.copy(shifts = _data.value.shifts.filterNot { it.id == id }))
    fun deleteAll() = commit(_data.value.copy(shifts = emptyList()))
    fun updateSettings(s: Settings) = commit(_data.value.copy(settings = s), notify = false)
    fun newId(): String = UUID.randomUUID().toString()

    private fun replace(shift: Shift, notify: Boolean = true) =
        commit(_data.value.copy(shifts = _data.value.shifts.map { if (it.id == shift.id) shift else it }), notify)

    private fun commit(d: AppData, notify: Boolean = true) {
        _data.value = d
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, toJson(d).toString()).apply()
        if (notify) Notifier.update(app, d)
    }

    // ---------- JSON ----------
    private fun load(): AppData = try {
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)?.let { fromJson(JSONObject(it)) } ?: AppData()
    } catch (e: Exception) { AppData() }

    private fun toJson(d: AppData) = JSONObject().apply {
        put("settings", JSONObject().apply {
            put("rate", d.settings.rate); put("otAfter", d.settings.otAfterHours)
            put("otMult", d.settings.otMultiplier); put("weekStart", d.settings.weekStart.value)
        })
        put("shifts", JSONArray().apply {
            d.shifts.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("start", s.start); put("end", s.end ?: JSONObject.NULL); put("note", s.note)
                    put("breaks", JSONArray().apply { s.breaks.forEach { b -> put(JSONObject().apply { put("s", b.start); put("e", b.end ?: JSONObject.NULL) }) } })
                })
            }
        })
    }

    private fun JSONObject.optLongOrNull(k: String): Long? = if (isNull(k)) null else optLong(k)

    private fun fromJson(o: JSONObject): AppData {
        val so = o.optJSONObject("settings") ?: JSONObject()
        val settings = Settings(
            rate = so.optDouble("rate", 0.0),
            otAfterHours = so.optDouble("otAfter", 40.0),
            otMultiplier = so.optDouble("otMult", 1.5),
            weekStart = DayOfWeek.of(so.optInt("weekStart", 1).coerceIn(1, 7)),
        )
        val arr = o.optJSONArray("shifts") ?: JSONArray()
        val shifts = (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            val ba = s.optJSONArray("breaks") ?: JSONArray()
            Shift(
                id = s.getString("id"),
                start = s.getLong("start"),
                end = s.optLongOrNull("end"),
                breaks = (0 until ba.length()).map { j -> ba.getJSONObject(j).let { b -> Break(b.getLong("s"), b.optLongOrNull("e")) } },
                note = s.optString("note", ""),
            )
        }
        return AppData(shifts, settings)
    }
}
