package com.example.hydratrack

import android.Manifest
import android.app.TimePickerDialog
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF193F3D)
private val Teal = Color(0xFF178879)
private val Mint = Color(0xFFE5F5ED)
private val Paper = Color(0xFFF5FAF6)
private val Muted = Color(0xFF78908A)
private val Peach = Color(0xFFF2A184)

private data class WaterEntry(val id: Long, val amount: Int, val time: Long)
private fun keyFor(t: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(t))
private fun clockFor(t: Long) = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(t))
private fun dayFor(t: Long) = SimpleDateFormat("EEE", Locale.getDefault()).format(Date(t))
private fun dateFor(t: Long) = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(t))
private fun intervalLabel(m: Int) = when { m < 60 -> "$m minutes"; m == 60 -> "1 hour"; m % 60 == 0 -> (m / 60).toString() + " hours"; else -> "$m minutes" }
private fun clockLabel(m: Int): String {
    val h = (m / 60) % 24
    val suffix = if (h < 12) "AM" else "PM"
    val shown = if (h % 12 == 0) 12 else h % 12
    return String.format(Locale.getDefault(), "%d:%02d %s", shown, m % 60, suffix)
}

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        if (prefs.getBoolean("reminders", false)) {
            ReminderScheduler.schedule(this, prefs.getInt("interval_minutes", 60))
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderNotifications.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        val loaded = mutableListOf<WaterEntry>()
        try {
            val a = JSONArray(prefs.getString("entries", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                loaded.add(WaterEntry(o.getLong("id"), o.getInt("amount"), o.getLong("time")))
            }
        } catch (_: Exception) { }

        setContent {
            var entries by remember { mutableStateOf(loaded.toList()) }
            var goal by remember { mutableIntStateOf(prefs.getInt("goal", 2000)) }
            var tab by remember { mutableIntStateOf(0) }
            var reminders by remember { mutableStateOf(prefs.getBoolean("reminders", false)) }
            var interval by remember { mutableIntStateOf(prefs.getInt("interval_minutes", 60)) }
            var mode by remember { mutableStateOf(prefs.getString("active_mode", "Any time") ?: "Any time") }
            var start by remember { mutableIntStateOf(prefs.getInt("start_minutes", 480)) }
            var end by remember { mutableIntStateOf(prefs.getInt("end_minutes", 1320)) }
            var custom by remember { mutableStateOf("") }
            var goalInput by remember { mutableStateOf(prefs.getInt("goal", 2000).toString()) }
            var showClearConfirm by remember { mutableStateOf(false) }
            var edit by remember { mutableStateOf<WaterEntry?>(null) }
            var editText by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }
            val today = keyFor(System.currentTimeMillis())
            val todayEntries = entries.filter { keyFor(it.time) == today }.sortedByDescending { it.time }
            val total = todayEntries.sumOf { it.amount }

            fun persist(list: List<WaterEntry>) {
                entries = list.sortedByDescending { it.time }
                val a = JSONArray()
                entries.forEach { e -> a.put(JSONObject().put("id", e.id).put("amount", e.amount).put("time", e.time)) }
                prefs.edit().putString("entries", a.toString()).apply()
            }
            fun add(ml: Int) {
                if (ml in 1..5000) {
                    val now = System.currentTimeMillis()
                    persist(entries + WaterEntry(now, ml, now))
                    custom = ""
                }
            }
            fun saveReminder() {
                prefs.edit().putBoolean("reminders", reminders).putInt("interval_minutes", interval)
                    .putString("active_mode", mode).putInt("start_minutes", start).putInt("end_minutes", end).apply()
                if (reminders) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        if (!alarmManager.canScheduleExactAlarms()) {
                            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:$packageName")))
                        }
                    }
                    ReminderScheduler.schedule(this@MainActivity, interval)
                } else ReminderScheduler.cancel(this@MainActivity)
            }

            MaterialTheme(colorScheme = lightColorScheme(primary = Teal, background = Paper)) {
                Surface(Modifier.fillMaxSize(), color = Paper) {
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(40.dp).background(Mint, CircleShape), contentAlignment = Alignment.Center) { Text("●", color = Teal) }
                                Spacer(Modifier.width(10.dp))
                                Text("HydraTrack", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text("STAY HYDRATED", color = Muted, fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Spacer(Modifier.height(20.dp))
                            when (tab) {
                                0 -> {
                                    Text("YOUR DAILY PAUSE", color = Teal, fontSize = 11.sp, letterSpacing = 2.sp)
                                    Text("Hello!", color = Ink, fontSize = 38.sp)
                                    Text("A little water goes a long way.", color = Muted)
                                    Spacer(Modifier.height(18.dp))
                                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF197E70)), shape = RoundedCornerShape(25.dp)) {
                                        Column(Modifier.fillMaxWidth().padding(20.dp)) {
                                            Text("DAILY HYDRATION  •  TODAY", color = Mint, fontSize = 12.sp)
                                            Spacer(Modifier.height(12.dp))
                                            Text("$total ml", color = Color.White, fontSize = 36.sp)
                                            Text("of $goal ml daily goal", color = Mint)
                                            Text((goal - total).coerceAtLeast(0).toString() + " ml left to reach your goal", color = Color.White)
                                            Spacer(Modifier.height(14.dp))
                                            LinearProgressIndicator(progress = { (total.toFloat() / goal).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(9.dp), color = Mint, trackColor = Color(0xFF65B7A7))
                                            Text((total * 100 / goal).coerceAtMost(100).toString() + "% of your goal", color = Mint)
                                            TextButton(onClick = { tab = 3 }) { Text("View progress ↗", color = Color.White) }
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                            Text("QUICK ADD", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("A glass, right now?", color = Ink, fontSize = 26.sp)
                                            Text("Choose your usual pour.", color = Muted)
                                            Spacer(Modifier.height(12.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf(150, 250, 350).forEachIndexed { i, ml ->
                                                    Column(Modifier.weight(1f).background(listOf(Mint, Color(0xFFFFF4E3), Color(0xFFFFEEE8))[i], RoundedCornerShape(17.dp)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text("●", color = listOf(Teal, Color(0xFFE8B75E), Peach)[i])
                                                        TextButton(onClick = { add(ml) }, contentPadding = PaddingValues(0.dp)) { Text("$ml", color = Ink, fontSize = 21.sp) }
                                                        Text("ml", color = Muted, fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                            TextButton(onClick = { tab = 1 }) { Text("Enter a different amount ↗", color = Teal) }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Mint)) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text("YOUR RHYTHM", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Today's sips", color = Ink, fontSize = 24.sp)
                                            if (todayEntries.isEmpty()) Text("Your entries will appear here.", color = Muted)
                                            todayEntries.take(3).forEach { e -> EntryLine(e, { edit = e; editText = e.amount.toString() }, { persist(entries.filterNot { it.id == e.id }) }, true) }
                                            TextButton(onClick = { tab = 2 }) { Text("Set a reminder ↗", color = Teal) }
                                        }
                                    }
                                }
                                1 -> {
                                    Text("WATER INTAKE", color = Teal, fontSize = 11.sp, letterSpacing = 2.sp)
                                    Text("Log a glass.", color = Ink, fontSize = 36.sp)
                                    Text("Keep a little record of every sip.", color = Muted)
                                    Spacer(Modifier.height(18.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.padding(18.dp)) {
                                            Text("QUICK POUR", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("How much did you drink?", color = Ink, fontSize = 24.sp)
                                            Text("Tap a familiar amount or add your own.", color = Muted)
                                            Spacer(Modifier.height(12.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                listOf(150, 250, 350, 500).forEach { ml ->
                                                    Button(onClick = { add(ml) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(2.dp)) { Text("$ml", fontSize = 12.sp) }
                                                }
                                            }
                                            OutlinedTextField(value = custom, onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) custom = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Enter an amount in ml") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                                            Button(onClick = { add(custom.toIntOrNull() ?: 0) }, modifier = Modifier.fillMaxWidth()) { Text("Add to today  +") }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text("TODAY SO FAR", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Your entries", color = Ink, fontSize = 25.sp)
                                            Text("$total ml • " + todayEntries.size + " entries", color = Muted)
                                            todayEntries.forEach { e -> EntryLine(e, { edit = e; editText = e.amount.toString() }, { persist(entries.filterNot { it.id == e.id }) }) }
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text("Daily goal", color = Ink, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(1500, 2000, 2500, 3000).forEach { g ->
                                            FilterChip(selected = goal == g, onClick = { goal = g; prefs.edit().putInt("goal", g).apply() }, label = { Text((g / 1000.0).toString() + "L") })
                                        }
                                    }
                                }
                                2 -> {
                                    Text("A LITTLE AT A TIME", color = Teal, fontSize = 11.sp, letterSpacing = 2.sp)
                                    Text("Find your rhythm.", color = Ink, fontSize = 34.sp)
                                    Text("Gentle reminders, on your terms.", color = Muted)
                                    Spacer(Modifier.height(16.dp))
                                    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Mint)) {
                                        Column(Modifier.padding(18.dp)) {
                                            Text(if (reminders) "● Reminders on" else "○ Reminders paused", color = Teal)
                                            Text("Make hydration part of the background.", color = Ink, fontSize = 25.sp)
                                            Text("We'll send a gentle nudge during the hours you choose.", color = Muted)
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(if (reminders) "Pause reminders" else "Turn reminders on", modifier = Modifier.weight(1f), color = Teal)
                                                Switch(checked = reminders, onCheckedChange = { reminders = it; saveReminder(); note = if (it) "Reminders turned on." else "Reminders paused." })
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.padding(18.dp)) {
                                            Text("REMINDER SETTINGS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Set a gentle pace", color = Ink, fontSize = 26.sp)
                                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                                            var open by remember { mutableStateOf(false) }
                                            Text("Remind me every", color = Ink)
                                            Box {
                                                OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                                                    Text(intervalLabel(interval), color = Ink)
                                                    Spacer(Modifier.weight(1f))
                                                    Text("⌄", color = Teal)
                                                }
                                                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                                                    listOf(1, 2, 5, 10, 15, 30, 45, 60, 90, 120, 180, 240).forEach { m ->
                                                        DropdownMenuItem(text = { Text(intervalLabel(m)) }, onClick = { interval = m; open = false; saveReminder(); note = "Reminder interval saved." })
                                                    }
                                                }
                                            }
                                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                                            Text("Active hours", color = Ink)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                listOf("Any time", "Daytime", "Custom").forEach { item ->
                                                    FilterChip(selected = mode == item, onClick = { mode = item; saveReminder() }, label = { Text(item, fontSize = 10.sp) })
                                                }
                                            }
                                            if (mode == "Daytime") Text("Reminders are limited to 8:00 AM – 9:00 PM.", color = Muted, fontSize = 12.sp)
                                            if (mode == "Custom") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Column(Modifier.weight(1f)) {
                                                        Text("From", color = Muted, fontSize = 11.sp)
                                                        OutlinedButton(onClick = { chooseTime(start) { start = it; saveReminder() } }, modifier = Modifier.fillMaxWidth()) { Text(clockLabel(start), color = Ink, fontSize = 11.sp) }
                                                    }
                                                    Column(Modifier.weight(1f)) {
                                                        Text("Until", color = Muted, fontSize = 11.sp)
                                                        OutlinedButton(onClick = { chooseTime(end) { end = it; saveReminder() } }, modifier = Modifier.fillMaxWidth()) { Text(clockLabel(end), color = Ink, fontSize = 11.sp) }
                                                    }
                                                }
                                            }
                                            Text("Uses your phone's local time. Reminders stay quiet outside your chosen hours.", color = Muted, fontSize = 11.sp)
                                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                                            Text("Notification sound", color = Ink)
                                            Text("Sound follows your Android notification settings for HydraTrack.", color = Muted, fontSize = 12.sp)
                                            if (note.isNotBlank()) Text(note, color = Teal, fontSize = 12.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text("For testing, choose 1 minute. Allow HydraTrack under Android Settings > Apps > Special app access > Alarms & reminders. Android may still delay alarms during battery-saving modes.", color = Muted, fontSize = 11.sp)
                                }
                                4 -> {
                                    Text("MAKE IT YOURS", color = Teal, fontSize = 11.sp, letterSpacing = 2.sp)
                                    Text("Settings.", color = Ink, fontSize = 36.sp)
                                    Text("Manage your daily goal and saved information.", color = Muted)
                                    Spacer(Modifier.height(16.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                            Text("DAILY WATER GOAL", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Set your own target", color = Ink, fontSize = 23.sp)
                                            OutlinedTextField(
                                                value = goalInput,
                                                onValueChange = { value -> if (value.length <= 5 && value.all(Char::isDigit)) goalInput = value },
                                                modifier = Modifier.fillMaxWidth(),
                                                label = { Text("Daily goal in ml") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Button(onClick = {
                                                val value = goalInput.toIntOrNull()
                                                if (value != null && value in 250..10000) {
                                                    goal = value
                                                    prefs.edit().putInt("goal", goal).apply()
                                                    note = "Daily goal updated."
                                                } else note = "Enter a goal from 250 to 10,000 ml."
                                            }, modifier = Modifier.fillMaxWidth()) { Text("Save daily goal") }
                                            Text("Your goal is a personal tracking target, not medical advice.", color = Muted, fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                            Text("YOUR DATA", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Keep a copy of your records", color = Ink, fontSize = 22.sp)
                                            Text("Export your saved water entries as a shareable CSV text.", color = Muted)
                                            Spacer(Modifier.height(10.dp))
                                            Button(onClick = {
                                                val csv = buildString {
                                                    append("Date,Time,Amount (ml)\n")
                                                    entries.sortedBy { it.time }.forEach { e ->
                                                        append(SimpleDateFormat("yyyy-MM-dd,h:mm a,", Locale.getDefault()).format(Date(e.time)))
                                                        append(e.amount).append("\n")
                                                    }
                                                }
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/csv"
                                                    putExtra(Intent.EXTRA_SUBJECT, "HydraTrack water history")
                                                    putExtra(Intent.EXTRA_TEXT, csv)
                                                }
                                                startActivity(Intent.createChooser(share, "Export water history"))
                                            }, modifier = Modifier.fillMaxWidth()) { Text("Export water history") }
                                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                                            Text("Clear all water records", color = Peach, fontWeight = FontWeight.SemiBold)
                                            Text("This removes saved intake entries from this phone.", color = Muted, fontSize = 12.sp)
                                            OutlinedButton(onClick = { showClearConfirm = true }, modifier = Modifier.fillMaxWidth()) { Text("Clear records", color = Peach) }
                                        }
                                    }
                                    if (note.isNotBlank()) Text(note, color = Teal, modifier = Modifier.padding(top = 8.dp))
                                }
                                3 -> {
                                    Text("LOOKING BACK", color = Teal, fontSize = 11.sp, letterSpacing = 2.sp)
                                    Text("Your progress.", color = Ink, fontSize = 36.sp)
                                    Text("Every small step is worth noticing.", color = Muted)
                                    val week = (6 downTo 0).map { back ->
                                        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -back); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                                        val stamp = c.timeInMillis
                                        Pair(stamp, entries.filter { keyFor(it.time) == keyFor(stamp) }.sumOf { it.amount })
                                    }
                                    val avg = week.sumOf { it.second } / 7
                                    val met = week.count { it.second >= goal }
                                    val best = week.maxOfOrNull { it.second } ?: 0
                                    Spacer(Modifier.height(16.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.padding(18.dp)) {
                                            Text("WEEK AT A GLANCE", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("Water, day by day", color = Ink, fontSize = 25.sp)
                                            Spacer(Modifier.height(14.dp))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                                                week.forEach { d ->
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                                        Box(Modifier.width(23.dp).height(115.dp).background(Color(0xFFEDF4F0), RoundedCornerShape(8.dp)), contentAlignment = Alignment.BottomCenter) {
                                                            Box(Modifier.fillMaxWidth().fillMaxHeight((d.second.toFloat() / goal).coerceIn(0f, 1f)).background(Teal, RoundedCornerShape(8.dp)))
                                                        }
                                                        Text(dayFor(d.first), color = Muted, fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SmallStat("DAILY AVERAGE", "$avg ml", "last 7 days", Mint, Modifier.weight(1f))
                                        SmallStat("GOAL DAYS", "$met / 7", "days you met goal", Color(0xFFFFEEE8), Modifier.weight(1f))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    SmallStat("YOUR BEST DAY", "$best ml", "highest intake this week", Color(0xFFEAF1FC), Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(12.dp))
                                    Card(shape = RoundedCornerShape(24.dp)) {
                                        Column(Modifier.padding(16.dp)) {
                                            Text("DAILY RECORDS", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                                            Text("The little details", color = Ink, fontSize = 25.sp)
                                            week.asReversed().forEach { d ->
                                                Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Column(Modifier.width(52.dp)) { Text(dayFor(d.first), color = Ink); Text(dateFor(d.first), color = Muted, fontSize = 10.sp) }
                                                    Box(Modifier.weight(1f).height(7.dp).background(Color(0xFFEDF4F0), CircleShape)) {
                                                        Box(Modifier.fillMaxWidth((d.second.toFloat() / goal).coerceIn(0f, 1f)).fillMaxHeight().background(Teal, CircleShape))
                                                    }
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(d.second.toString() + " ml", color = Ink, fontSize = 11.sp)
                                                }
                                                HorizontalDivider()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        NavigationBar(containerColor = Color.White) {
                            listOf("Home", "Log water", "Reminders", "History", "Settings").forEachIndexed { i, label ->
                                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text("0" + (i + 1), color = if (tab == i) Peach else Muted, fontSize = 10.sp) }, label = { Text(label, fontSize = 10.sp) })
                            }
                        }
                    }
                }
            }

            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    title = { Text("Clear all records?") },
                    text = { Text("This permanently removes all saved water entries from this phone. Your daily goal and reminder settings will stay.") },
                    confirmButton = {
                        TextButton(onClick = {
                            persist(emptyList())
                            showClearConfirm = false
                            note = "All water records cleared."
                        }) { Text("Clear records", color = Peach) }
                    },
                    dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
                )
            }

            val selected = edit
            if (selected != null) {
                AlertDialog(
                    onDismissRequest = { edit = null },
                    title = { Text("Edit water entry") },
                    text = { OutlinedTextField(value = editText, onValueChange = { editText = it.filter(Char::isDigit).take(4) }, label = { Text("Amount in ml") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) },
                    confirmButton = { TextButton(onClick = { val n = editText.toIntOrNull() ?: 0; if (n in 1..5000) persist(entries.map { if (it.id == selected.id) it.copy(amount = n) else it }); edit = null }) { Text("Save") } },
                    dismissButton = { TextButton(onClick = { edit = null }) { Text("Cancel") } }
                )
            }
        }
    }

    private fun chooseTime(current: Int, picked: (Int) -> Unit) {
        TimePickerDialog(this, { _, h, m -> picked(h * 60 + m) }, current / 60, current % 60, false).show()
    }
}

@Composable
private fun EntryLine(e: WaterEntry, edit: () -> Unit, remove: () -> Unit, compact: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Color(0xFFF8FCF9), RoundedCornerShape(14.dp)).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp).background(Mint, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Text("●", color = Teal) }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) { Text(e.amount.toString() + " ml", color = Ink); Text("Water • " + clockFor(e.time), color = Muted, fontSize = 10.sp) }
        TextButton(onClick = edit) { Text("Edit", color = Teal) }
        if (!compact) TextButton(onClick = remove) { Text("Remove", color = Peach) }
    }
}

@Composable
private fun SmallStat(title: String, value: String, detail: String, bg: Color, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = bg)) {
        Column(Modifier.padding(13.dp)) {
            Text(title, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            Text(value, color = Ink, fontSize = 23.sp)
            Text(detail, color = Muted, fontSize = 10.sp)
        }
    }
}
