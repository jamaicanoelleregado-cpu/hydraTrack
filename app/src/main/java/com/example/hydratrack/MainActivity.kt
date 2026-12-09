package com.example.hydratrack

import android.Manifest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val Blue = Color(0xFF2878D0)
private val PaleBlue = Color(0xFFEAF4FF)

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderNotifications.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = getSharedPreferences("hydratrack", Context.MODE_PRIVATE)
        setContent {
            var amount by remember { mutableIntStateOf(prefs.getInt("amount", 0)) }
            var goal by remember { mutableIntStateOf(prefs.getInt("goal", 2000)) }
            var reminders by remember { mutableStateOf(prefs.getBoolean("reminders", false)) }
            var intervalText by remember { mutableStateOf(prefs.getInt("interval_minutes", 60).toString()) }
            var message by remember { mutableStateOf("") }

            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Color.White)) {
                Surface(Modifier.fillMaxSize(), color = Color.White) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("HydraTrack", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Blue)
                        Text("Your daily water companion", color = Color.Gray)
                        Spacer(Modifier.height(22.dp))
                        Box(Modifier.fillMaxWidth().background(PaleBlue, RoundedCornerShape(24.dp)).padding(22.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("TODAY'S WATER INTAKE", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Text("$amount ml", fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Blue)
                                Text("of $goal ml goal", color = Color.DarkGray)
                                Spacer(Modifier.height(16.dp))
                                LinearProgressIndicator(
                                    progress = { (amount.toFloat() / goal).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(10.dp),
                                    color = Blue, trackColor = Color.White
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("${(amount * 100 / goal).coerceAtMost(100)}% completed", color = Blue)
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        Text("Add water", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(150, 250, 500).forEach { ml ->
                                Button(onClick = { amount += ml; prefs.edit().putInt("amount", amount).apply() }, modifier = Modifier.weight(1f)) {
                                    Text("+${ml}ml")
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text("Daily goal", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1500, 2000, 2100, 2500).forEach { ml ->
                                FilterChip(
                                    selected = goal == ml,
                                    onClick = { goal = ml; prefs.edit().putInt("goal", goal).apply() },
                                    label = { Text("${ml / 1000.0}L") }
                                )
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(14.dp))
                        Text("Reminders", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Blue)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Water reminders", fontWeight = FontWeight.SemiBold)
                                Text("Receive notifications on a schedule", color = Color.Gray, fontSize = 12.sp)
                            }
                            Switch(checked = reminders, onCheckedChange = { enabled ->
                                reminders = enabled
                                prefs.edit().putBoolean("reminders", enabled).apply()
                                if (enabled) {
                                    val minutes = intervalText.toIntOrNull()?.takeIf { it in 15..1440 } ?: 60
                                    intervalText = minutes.toString()
                                    prefs.edit().putInt("interval_minutes", minutes).apply()
                                    ReminderScheduler.schedule(this@MainActivity, minutes)
                                } else ReminderScheduler.cancel(this@MainActivity)
                            })
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Remind me every", modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = intervalText,
                                onValueChange = { value -> if (value.length <= 4 && value.all { it.isDigit() }) intervalText = value; message = "" },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text("Minutes") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
                            )
                            Button(onClick = {
                                val minutes = intervalText.toIntOrNull()
                                if (minutes == null || minutes !in 15..1440) {
                                    message = "Enter 15 to 1,440 minutes."
                                } else {
                                    prefs.edit().putInt("interval_minutes", minutes).apply()
                                    if (reminders) ReminderScheduler.schedule(this@MainActivity, minutes)
                                    message = "Reminder interval saved."
                                }
                            }) { Text("Save") }
                        }
                        Text("Examples: 15 = 15 min • 60 = 1 hour • 120 = 2 hours", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.fillMaxWidth())
                        if (message.isNotEmpty()) Text(message, color = if (message.startsWith("Enter")) MaterialTheme.colorScheme.error else Blue, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Text("Android may delay reminders to save battery. The shortest repeating interval is 15 minutes.", color = Color.Gray, fontSize = 11.sp)
                        Spacer(Modifier.height(18.dp))
                        OutlinedButton(onClick = { amount = 0; prefs.edit().putInt("amount", 0).apply() }) { Text("Reset today's total") }
                        Spacer(Modifier.height(12.dp))
                        Text("Small sips throughout the day add up.", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}