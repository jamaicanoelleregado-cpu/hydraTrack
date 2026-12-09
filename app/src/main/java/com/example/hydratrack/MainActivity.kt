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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private val Blue = Color(0xFF2878D0)
private val PaleBlue = Color(0xFFEAF4FF)

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Color.White)) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("HydraTrack", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Blue)
                        Text("Your daily water companion", color = Color.Gray)
                        Spacer(Modifier.height(28.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().background(PaleBlue, RoundedCornerShape(24.dp)).padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("TODAY'S WATER INTAKE", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                Text("$amount ml", fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Blue)
                                Text("of $goal ml goal", color = Color.DarkGray)
                                Spacer(Modifier.height(16.dp))
                                LinearProgressIndicator(
                                    progress = { (amount.toFloat() / goal).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(10.dp),
                                    color = Blue,
                                    trackColor = Color.White
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("${(amount * 100 / goal).coerceAtMost(100)}% completed", color = Blue)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        Text("Add water", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(150, 250, 500).forEach { ml ->
                                Button(onClick = {
                                    amount += ml
                                    prefs.edit().putInt("amount", amount).apply()
                                }, modifier = Modifier.weight(1f)) { Text("+${ml}ml") }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Text("Daily goal", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1500, 2000, 2100, 2500).forEach { ml ->
                                FilterChip(
                                    selected = goal == ml,
                                    onClick = { goal = ml; prefs.edit().putInt("goal", goal).apply() },
                                    label = { Text("${ml / 1000.0}L") }
                                )
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("Hourly reminders", fontWeight = FontWeight.SemiBold)
                                Text("Get a reminder to drink water", color = Color.Gray, fontSize = 12.sp)
                            }
                            Switch(checked = reminders, onCheckedChange = { enabled ->
                                reminders = enabled
                                prefs.edit().putBoolean("reminders", enabled).apply()
                                if (enabled) ReminderScheduler.schedule(this@MainActivity)
                                else ReminderScheduler.cancel(this@MainActivity)
                            })
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = {
                            amount = 0
                            prefs.edit().putInt("amount", 0).apply()
                        }) { Text("Reset today's total") }
                        Spacer(Modifier.weight(1f))
                        Text("Small sips throughout the day add up.", color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
