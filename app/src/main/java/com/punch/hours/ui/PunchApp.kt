package com.punch.hours.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.punch.hours.*
import kotlinx.coroutines.delay
import java.io.File
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val money = NumberFormat.getCurrencyInstance(Locale.US)
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, MMM d")
private val shortFmt = DateTimeFormatter.ofPattern("MMM d")
private fun t(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(timeFmt)

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000 - System.currentTimeMillis() % 1000); now = System.currentTimeMillis() } }
    return now
}

@Composable
fun PunchApp() {
    PunchTheme {
        val data by Repo.data.collectAsStateWithLifecycle()
        val now = rememberNow()
        var tab by rememberSaveable { mutableIntStateOf(0) }
        Scaffold(
            containerColor = P.bg,
            bottomBar = {
                NavigationBar(containerColor = P.bg) {
                    listOf(Triple("Clock", Icons.Filled.Home, 0), Triple("Reports", Icons.Filled.DateRange, 1), Triple("Settings", Icons.Filled.Settings, 2))
                        .forEach { (label, icon, i) ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(icon, label) }, label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = P.green, selectedTextColor = P.green, indicatorColor = P.card2),
                            )
                        }
                }
            },
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                Header(data)
                when (tab) {
                    0 -> ClockScreen(data, now)
                    1 -> ReportsScreen(data, now)
                    else -> SettingsScreen(data)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun Header(data: AppData) {
    val a = data.active
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Punch", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(".", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.green)
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(if (a == null) Color(0xFF555555) else if (a.onBreak) P.amber else P.green))
        Spacer(Modifier.width(8.dp))
        Text(if (a == null) "Off the clock" else if (a.onBreak) "On break" else "On the clock", color = P.muted, fontSize = 13.sp)
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(P.card).padding(16.dp), content = content)
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(P.card2).padding(12.dp)) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, fontSize = 12.sp, color = P.muted)
    }
}

@Composable
private fun BigButton(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg)) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// ---------------- Clock ----------------
@Composable
private fun ClockScreen(data: AppData, now: Long) {
    val ctx = LocalContext.current
    val a = data.active
    var note by rememberSaveable(a?.id) { mutableStateOf(a?.note ?: "") }
    LaunchedEffect(a?.note) { if (a != null && a.note != note) note = a.note }
    var editing by remember { mutableStateOf<Shift?>(null) }
    var adding by remember { mutableStateOf(false) }
    Card {
        Text(clockText(a?.workMs(now) ?: 0L), fontSize = 56.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Text(
            if (a == null) "Tap Clock in to start your shift"
            else "Clocked in at ${t(a.start)}" + if (a.breaks.isNotEmpty()) " · breaks ${a.breakMs(now) / 60000} min" else "",
            color = P.muted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        if (a != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton({ editing = a }) { Text("Edit clock-in time", fontSize = 13.sp) }
        }
        Spacer(Modifier.height(if (a != null) 4.dp else 14.dp))
        if (a == null) {
            BigButton("Clock in", P.green, P.greenInk) { Repo.clockIn(note); }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton(if (a.onBreak) "End break" else "Start break", P.amber, P.amberInk, Modifier.weight(1f)) { Repo.toggleBreak() }
                BigButton("Clock out", P.red, P.redInk, Modifier.weight(1f)) { Repo.clockOut(note); note = "" }
            }
        }
        OutlinedTextField(
            note, { note = it; Repo.setActiveNote(it) }, Modifier.fillMaxWidth().padding(top = 12.dp),
            label = { Text("Note for this shift (optional)") }, singleLine = true,
        )
    }

    val today = now.toLocalDate()
    val todayMs = data.shifts.filter { it.start.toLocalDate() == today }.sumOf { it.workMs(now) }
    val w = summarize(data, weekStartOf(today, data.settings.weekStart), now)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Stat(hoursText(todayMs), "Today (hrs)", Modifier.weight(1f))
        Stat(hoursText(w.total), "This week", Modifier.weight(1f))
        Stat(if (data.settings.rate > 0) money.format(w.pay) else "—", "Week pay", Modifier.weight(1f))
    }
    val thr = (data.settings.otAfterHours * HOUR_MS).toLong()
    Card {
        Row { Text("Overtime this week", fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); Text("${hoursText(w.total)} / ${data.settings.otAfterHours} hrs", color = P.muted, fontSize = 13.sp) }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { if (thr > 0) (w.total.toFloat() / thr).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
            color = if (w.overtime > 0) P.amber else P.green, trackColor = P.card2, drawStopIndicator = {},
        )
        Spacer(Modifier.height(6.dp))
        Text(if (w.overtime > 0) "${hoursText(w.overtime)} hrs of overtime so far" else "${hoursText(maxOf(0L, thr - w.total))} hrs until overtime", color = P.muted, fontSize = 13.sp)
    }
    OutlinedButton({ adding = true }, Modifier.fillMaxWidth().height(56.dp).padding(bottom = 0.dp), shape = RoundedCornerShape(14.dp)) {
        Text("+ Add hours manually", fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(12.dp))
    val recent = data.shifts.filter { it.end != null }.sortedByDescending { it.start }.take(5)
    Card {
        Row { Text("Recent shifts", fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); Text("Tap to edit", color = P.muted, fontSize = 13.sp) }
        if (recent.isEmpty()) Text("No shifts yet. Clock in or add hours manually.", color = P.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), textAlign = TextAlign.Center)
        recent.forEach { sh -> ShiftRow(sh, sh.workMs(now), 0, now) { editing = sh } }
    }

    if (adding || editing != null) ShiftDialog(ctx, editing, data.active != null, now) { adding = false; editing = null }
}

@Composable
private fun ShiftRow(sh: Shift, work: Long, overtime: Long, now: Long, onClick: () -> Unit) {
    HorizontalDivider(color = P.line)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sh.start.toLocalDate().format(dayFmt), fontWeight = FontWeight.Bold)
                if (overtime >= 18_000) Text("  OT ${hoursText(overtime)}", color = P.amber, fontSize = 11.sp)
                if (sh.end == null) Text("  Active", color = P.green, fontSize = 11.sp)
            }
            val brk = sh.breakMs(now) / 60000
            Text("${t(sh.start)} – ${sh.end?.let { t(it) } ?: "now"}" + if (brk > 0) " · ${brk}m break" else "", color = P.muted, fontSize = 13.sp)
            if (sh.note.isNotBlank()) Text(sh.note, color = P.muted, fontSize = 13.sp)
        }
        Text(hoursText(work), fontWeight = FontWeight.Bold); Text(" h", color = P.muted, fontSize = 13.sp)
    }
}

// ---------------- Reports ----------------
@Composable
private fun ReportsScreen(data: AppData, now: Long) {
    val ctx = LocalContext.current
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Shift?>(null) }
    var adding by remember { mutableStateOf(false) }
    val ws = weekStartOf(now.toLocalDate(), data.settings.weekStart).plusWeeks(offset.toLong())
    val w = summarize(data, ws, now)
    val exporter = rememberCsvExport()

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ offset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous week") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when (offset) { 0 -> "This week"; -1 -> "Last week"; else -> "Week of ${ws.format(shortFmt)}" }, fontWeight = FontWeight.Bold)
                Text("${ws.format(shortFmt)} – ${ws.plusDays(6).format(shortFmt)}, ${ws.plusDays(6).year}", color = P.muted, fontSize = 12.sp)
            }
            IconButton({ if (offset < 0) offset++ }, enabled = offset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next week") }
        }
        val max = maxOf(8 * HOUR_MS, w.days.maxOf { it.total })
        Row(Modifier.fillMaxWidth().height(120.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            w.days.forEach { d ->
                Column(Modifier.weight(1f).fillMaxHeight((d.total.toFloat() / max).coerceAtLeast(0.02f)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))) {
                    if (d.overtime > 0) Box(Modifier.fillMaxWidth().weight(d.overtime.toFloat()).background(P.amber))
                    Box(Modifier.fillMaxWidth().weight(maxOf(d.regular, 1L).toFloat()).background(if (d.total > 0) P.blue else P.card2))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            w.days.forEachIndexed { i, d ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ws.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), color = P.muted, fontSize = 11.sp)
                    Text(if (d.total > 0) hoursText(d.total) else "·", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
        Stat(hoursText(w.regular), "Regular hrs", Modifier.weight(1f)); Stat(hoursText(w.overtime), "Overtime hrs", Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Stat(hoursText(w.total), "Total hrs", Modifier.weight(1f)); Stat(if (data.settings.rate > 0) money.format(w.pay) else "Set rate", "Est. gross pay", Modifier.weight(1f))
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Shifts", fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f))
            FilledTonalButton({ adding = true }) { Text("+ Add") }
        }
        if (w.rows.isEmpty()) Text("No shifts this week", color = P.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), textAlign = TextAlign.Center)
        w.rows.reversed().forEach { r -> ShiftRow(r.shift, r.work, r.overtime, now) { editing = r.shift } }
    }
    OutlinedButton({ exporter(data, ws, ws.plusDays(6), "hours-week-$ws.csv") }, Modifier.fillMaxWidth().height(54.dp)) { Text("Export this week (CSV)") }

    if (adding || editing != null) ShiftDialog(ctx, editing, data.active != null, now) { adding = false; editing = null }
}

/**
 * Add or edit a shift. "Still clocked in" is offered for the running shift (to fix its
 * clock-in time) or when adding while nothing is running (forgot to tap Clock in).
 */
@Composable
private fun ShiftDialog(ctx: Context, shift: Shift?, hasActive: Boolean, now: Long, close: () -> Unit) {
    val isActive = shift != null && shift.end == null
    val canStill = isActive || (shift == null && !hasActive)
    var still by remember { mutableStateOf(isActive) }
    var date by remember { mutableStateOf(shift?.start?.toLocalDate() ?: now.toLocalDate()) }
    var tin by remember { mutableStateOf(shift?.let { Instant.ofEpochMilli(it.start).atZone(zone).toLocalTime() } ?: LocalTime.of(9, 0)) }
    var tout by remember { mutableStateOf(if (shift == null) LocalTime.of(17, 0) else Instant.ofEpochMilli(shift.end ?: now).atZone(zone).toLocalTime()) }
    var brk by remember { mutableStateOf(((shift?.breakMs(now) ?: (30 * 60000L)) / 60000).toString()) }
    var note by remember { mutableStateOf(shift?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this shift?") },
            confirmButton = { TextButton({ Repo.delete(shift!!.id); close() }) { Text("Delete", color = P.red) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } })
        return
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (shift == null) "Add hours" else if (isActive) "Edit current shift" else "Edit shift") },
        text = {
            Column {
                if (canStill) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { still = !still }) {
                    Checkbox(still, { still = it }); Text("Still clocked in")
                }
                OutlinedButton({ DatePickerDialog(ctx, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) }, date.year, date.monthValue - 1, date.dayOfMonth).show() }, Modifier.fillMaxWidth()) {
                    Text(date.format(dayFmt))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton({ TimePickerDialog(ctx, { _, h, m -> tin = LocalTime.of(h, m) }, tin.hour, tin.minute, false).show() }, Modifier.weight(1f)) { Text("In ${tin.format(timeFmt)}") }
                    if (!still) OutlinedButton({ TimePickerDialog(ctx, { _, h, m -> tout = LocalTime.of(h, m) }, tout.hour, tout.minute, false).show() }, Modifier.weight(1f)) { Text("Out ${tout.format(timeFmt)}") }
                }
                if (!(still && isActive)) OutlinedTextField(brk, { brk = it.filter(Char::isDigit) }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Unpaid break (minutes)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Note") }, singleLine = true)
                Text(if (still) "The shift keeps running from this clock-in time." else "If clock out is earlier than clock in, the shift runs past midnight.", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                if (shift != null) TextButton({ confirmDelete = true }) { Text("Delete shift", color = P.red) }
            }
        },
        confirmButton = {
            TextButton({
                val start = date.atTime(tin).atZone(zone).toInstant().toEpochMilli()
                if (canStill && still) {
                    if (start > System.currentTimeMillis()) { Toast.makeText(ctx, "Clock-in time is in the future", Toast.LENGTH_SHORT).show(); return@TextButton }
                    val current = shift?.let { s -> Repo.data.value.shifts.firstOrNull { it.id == s.id } }
                    val breaks = if (current != null && current.end == null) current.breaks.filter { it.start >= start }
                        else (brk.toLongOrNull() ?: 0).let { m -> if (m > 0) listOf(Break(start, start + m * 60000)) else emptyList() }
                    Repo.upsert(Shift(shift?.id ?: Repo.newId(), start, null, breaks, note.trim()))
                    close(); return@TextButton
                }
                var end = date.atTime(tout).atZone(zone).toInstant().toEpochMilli()
                if (end <= start) end += 86_400_000L
                val bm = (brk.toLongOrNull() ?: 0) * 60000
                if (bm >= end - start) { Toast.makeText(ctx, "Break is longer than the shift", Toast.LENGTH_SHORT).show(); return@TextButton }
                Repo.upsert(Shift(shift?.id ?: Repo.newId(), start, end, if (bm > 0) listOf(Break(start, start + bm)) else emptyList(), note.trim()))
                close()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(close) { Text("Cancel") } },
    )
}

// ---------------- Settings ----------------
@Composable
private fun SettingsScreen(data: AppData) {
    val s = data.settings
    var rate by remember { mutableStateOf(if (s.rate > 0) s.rate.toString() else "") }
    var otAfter by remember { mutableStateOf(s.otAfterHours.toString()) }
    var otMult by remember { mutableStateOf(s.otMultiplier.toString()) }
    var from by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var to by remember { mutableStateOf(LocalDate.now()) }
    var wipe by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val exporter = rememberCsvExport()
    val dec = KeyboardOptions(keyboardType = KeyboardType.Decimal)

    Card {
        Text("Pay", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(rate, { rate = it; Repo.updateSettings(Repo.data.value.settings.copy(rate = it.toDoubleOrNull() ?: 0.0)) },
            Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Hourly rate ($)") }, singleLine = true, keyboardOptions = dec)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedTextField(otAfter, { otAfter = it; it.toDoubleOrNull()?.let { v -> Repo.updateSettings(Repo.data.value.settings.copy(otAfterHours = v)) } },
                Modifier.weight(1f), label = { Text("OT after (hrs/wk)") }, singleLine = true, keyboardOptions = dec)
            OutlinedTextField(otMult, { otMult = it; it.toDoubleOrNull()?.let { v -> Repo.updateSettings(Repo.data.value.settings.copy(otMultiplier = v)) } },
                Modifier.weight(1f), label = { Text("OT multiplier") }, singleLine = true, keyboardOptions = dec)
        }
        Text("Week starts on", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.SATURDAY).forEach { d ->
                FilterChip(selected = s.weekStart == d, onClick = { Repo.updateSettings(s.copy(weekStart = d)) },
                    label = { Text(d.getDisplayName(TextStyle.FULL, Locale.getDefault())) })
            }
        }
    }
    Card {
        Text("Export", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton({ DatePickerDialog(ctx, { _, y, m, d -> from = LocalDate.of(y, m + 1, d) }, from.year, from.monthValue - 1, from.dayOfMonth).show() }, Modifier.weight(1f)) { Text("From ${from.format(shortFmt)}") }
            OutlinedButton({ DatePickerDialog(ctx, { _, y, m, d -> to = LocalDate.of(y, m + 1, d) }, to.year, to.monthValue - 1, to.dayOfMonth).show() }, Modifier.weight(1f)) { Text("To ${to.format(shortFmt)}") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            FilledTonalButton({ exporter(data, from, to, "hours-$from-to-$to.csv") }, Modifier.weight(1f)) { Text("Export range") }
            FilledTonalButton({ exporter(data, LocalDate.of(2000, 1, 1), LocalDate.of(2100, 1, 1), "hours-all.csv") }, Modifier.weight(1f)) { Text("Export all") }
        }
        Text("Hours are saved on this phone. Export regularly to keep a backup.", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
    Card {
        Text("Danger zone", fontWeight = FontWeight.SemiBold)
        TextButton({ wipe = true }) { Text("Delete all shifts", color = P.red) }
    }
    if (wipe) AlertDialog(onDismissRequest = { wipe = false },
        title = { Text("Delete ALL shifts?") }, text = { Text("This cannot be undone.") },
        confirmButton = { TextButton({ Repo.deleteAll(); wipe = false }) { Text("Delete all", color = P.red) } },
        dismissButton = { TextButton({ wipe = false }) { Text("Cancel") } })
}

// ---------------- CSV export: pick Save or Share ----------------
@Composable
private fun rememberCsvExport(): (AppData, LocalDate, LocalDate, String) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) } // name, text
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val p = pending ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(p.second.toByteArray()) }
            Toast.makeText(ctx, "Saved ${p.first}", Toast.LENGTH_SHORT).show()
        }
        pending = null
    }
    var choose by remember { mutableStateOf<Pair<String, String>?>(null) }
    choose?.let { p ->
        AlertDialog(onDismissRequest = { choose = null },
            title = { Text("Export ${p.first}") },
            text = { Text("${p.second.lines().size - 3} shifts") },
            confirmButton = {
                TextButton({
                    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
                    val f = File(dir, p.first).apply { writeText(p.second) }
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/csv")
                        .putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, p.first)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share hours"))
                    choose = null
                }) { Text("Share") }
            },
            dismissButton = { TextButton({ pending = p; saver.launch(p.first); choose = null }) { Text("Save to files") } })
    }
    return { data, from, to, name ->
        val text = Csv.build(data, from, to)
        if (text == null) Toast.makeText(ctx, "No shifts in that range", Toast.LENGTH_SHORT).show() else choose = name to text
    }
}
