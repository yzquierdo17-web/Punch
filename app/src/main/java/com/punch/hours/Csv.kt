package com.punch.hours

import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Csv {
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    /** CSV of every shift that started on or after [from] and on or before [to]. Null when there are none. */
    fun build(data: AppData, from: LocalDate, to: LocalDate, now: Long = System.currentTimeMillis()): String? {
        val fromMs = from.startMs()
        val toMs = to.plusDays(1).startMs()
        val list = data.shifts.filter { it.start in fromMs until toMs }.sortedBy { it.start }
        if (list.isEmpty()) return null

        // Overtime depends on the whole week, so summarize each week the range touches.
        val byId = list.map { weekStartOf(it.start.toLocalDate(), data.settings.weekStart) }.distinct()
            .flatMap { summarize(data, it, now).rows }.associateBy { it.shift.id }

        val s = data.settings
        val sb = StringBuilder("Date,Clock in,Clock out,Break (min),Hours,Regular hrs,Overtime hrs,Pay,Note\n")
        var reg = 0L; var ot = 0L; var pay = 0.0
        for (sh in list) {
            val r = byId[sh.id] ?: WeekRow(sh, sh.workMs(now), sh.workMs(now), 0)
            val p = r.regular.toDouble() / HOUR_MS * s.rate + r.overtime.toDouble() / HOUR_MS * s.rate * s.otMultiplier
            reg += r.regular; ot += r.overtime; pay += p
            sb.append(listOf(
                sh.start.toLocalDate().toString(),
                fmt(sh.start),
                sh.end?.let { fmt(it) } ?: "in progress",
                (sh.breakMs(now) / 60000).toString(),
                hoursText(r.work), hoursText(r.regular), hoursText(r.overtime),
                String.format(Locale.US, "%.2f", p),
                sh.note,
            ).joinToString(",") { q(it) }).append('\n')
        }
        sb.append("TOTAL,,,,${hoursText(reg + ot)},${hoursText(reg)},${hoursText(ot)},${String.format(Locale.US, "%.2f", pay)},\n")
        return sb.toString()
    }

    private fun fmt(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(timeFmt)

    /** Quote when needed, and stop spreadsheets from treating notes as formulas. */
    private fun q(v: String): String {
        val formula = v.isNotEmpty() && v[0] in "=+-@"
        val needs = formula || v.any { it == ',' || it == '"' || it == '\n' }
        if (!needs) return v
        return "\"" + (if (formula) "'" else "") + v.replace("\"", "\"\"") + "\""
    }
}
