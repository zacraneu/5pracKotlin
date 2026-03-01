package com.example.timerapp

import android.app.*
import android.content.*
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*

const val CHANNEL_ID = "timer_channel"
const val NOTIFICATION_ID = 1
const val ACTION_TICK = "com.example.timer.TICK"
const val EXTRA_SECONDS = "extra_seconds"

class MainActivity : ComponentActivity() {
    private var seconds = mutableStateOf(0)

    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            seconds.value = intent?.getIntExtra(EXTRA_SECONDS, 0) ?: 0
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val filter = IntentFilter(ACTION_TICK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                101
            )
            registerReceiver(timerReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(timerReceiver, filter)
        }

        setContent {
            TimerScreen(
                seconds = seconds.value,
                onStart = { startTimerService() },
                onStop = { stopTimerService() }
            )
        }
    }

    private fun startTimerService() {
        val intent = Intent(this, TimerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopTimerService() {
        stopService(Intent(this, TimerService::class.java))
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(timerReceiver)
    }
}

class TimerService : Service() {
    private var seconds = 0
    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification(0)
        startForeground(NOTIFICATION_ID, notification)

        job?.cancel()
        job = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                delay(1000)
                seconds++
                updateNotification(seconds)
                broadcastUpdate(seconds)
            }
        }
        return START_STICKY
    }

    private fun broadcastUpdate(value: Int) {
        val intent = Intent(ACTION_TICK)
        intent.putExtra(EXTRA_SECONDS, value)
        sendBroadcast(intent)
    }

    private fun updateNotification(currentSeconds: Int) {
        val notification = createNotification(currentSeconds)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotification(value: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Таймер запущен")
            .setContentText("Прошло $value секунд")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Timer Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }
}

@Composable
fun TimerScreen(seconds: Int, onStart: () -> Unit, onStop: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$seconds",
            fontSize = 80.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(text = "секунд", fontSize = 24.sp, modifier = Modifier.padding(bottom = 32.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = onStart) { Text("Старт") }
            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Стоп") }
        }
    }
}