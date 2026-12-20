package com.punch.hours

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

const val HOUR_MS = 3_600_000L

data class Break(val start: Long, val end: Long?)

data class Shift(
    val id: String,
    val start: Long,
    val end: Long?,
    val breaks: List<Break> = emptyList(),
    val note: String = "",
) {
    val isActive get() = end == null
    val onBreak get() = breaks.isNotEmpty() && breaks.last().end == null
    fun breakMs(now: Long) = breaks.sumOf { (it.end ?: now) - it.start }
    fun workMs(now: Long) = maxOf(0L, ((end ?: now) - start) - breakMs(now))
}

data class Settings(
    val rate: Double = 0.0,
    val otAfterHours: Double = 40.0,
    val otMultiplier: Double = 1.5,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
)

data class AppData(val shifts: List<Shift> = emptyList(), val settings: Settings = Settings()) {
    val active: Shift? get() = shifts.firstOrNull { it.isActive }
}

/** One shift inside a week, split into regular and overtime milliseconds. */
data class WeekRow(val shift: Shift, val work: Long, val regular: Long, val overtime: Long)

data class DayTotal(val regular: Long, val overtime: Long) { val total get() = regular + overtime }

data class WeekSummary(
    val start: LocalDate,
    val rows: List<WeekRow>,
    val days: List<DayTotal>,
    val regular: Long,
    val overtime: Long,
    val pay: Double,
) { val total get() = regular + overtime }

val zone: ZoneId get() = ZoneId.systemDefault()
fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
fun LocalDate.startMs(): Long = atStartOfDay(zone).toInstant().toEpochMilli()

fun weekStartOf(date: LocalDate, weekStart: DayOfWeek): LocalDate {
    val diff = (date.dayOfWeek.value - weekStart.value + 7) % 7
    return date.minusDays(diff.toLong())
}

/**
 * Weekly overtime: shifts are counted in time order, and once the week's total
 * passes the threshold, every further minute is overtime. A shift belongs to the
 * week (and day) it started in.
 */
fun summarize(data: AppData, weekStart: LocalDate, now: Long): WeekSummary {
    val s = data.settings
    val from = weekStart.startMs()
    val to = weekStart.plusDays(7).startMs()
    val threshold = (s.otAfterHours.coerceAtLeast(0.0) * HOUR_MS).toLong()
    var cumulative = 0L
    val days = MutableList(7) { DayTotal(0, 0) }
    val rows = data.shifts.filter { it.start in from until to }.sortedBy { it.start }.map { sh ->
        val work = sh.workMs(now)
        val regular = (threshold - cumulative).coerceIn(0L, work)
        val overtime = work - regular
        cumulative += work
        val di = ChronoUnit.DAYS.between(weekStart, sh.start.toLocalDate()).toInt()
        if (di in 0..6) days[di] = DayTotal(days[di].regular + regular, days[di].overtime + overtime)
        WeekRow(sh, work, regular, overtime)
    }
    val regular = rows.sumOf { it.regular }
    val overtime = rows.sumOf { it.overtime }
    val pay = regular.toDouble() / HOUR_MS * s.rate + overtime.toDouble() / HOUR_MS * s.rate * s.otMultiplier
    return WeekSummary(weekStart, rows, days, regular, overtime, pay)
}

fun hoursText(ms: Long) = String.format(java.util.Locale.US, "%.2f", ms.toDouble() / HOUR_MS)

fun clockText(ms: Long): String {
    val s = ms / 1000
    return String.format("%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}
