package com.example.coderunningbackground

import android.app.*
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class AudioRecordService : Service() {

    private var mediaRecorder: MediaRecorder? = null
    private val CHANNEL_ID = "audio_record_channel"

    // متغيرات العداد
    private var timerJob: Job? = null
    private var secondsElapsed = 0L

    companion object {
        const val TIMER_ACTION = "com.example.coderunningbackground.TIMER_UPDATE"
        const val EXTRA_TIME = "extra_time"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "START" -> {
                startForegroundNotification()
                startRecording()
                startTimer()
            }
            "STOP" -> {
                stopRecording()
                stopTimer()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startTimer() {
        secondsElapsed = 0L
        timerJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                delay(1000)
                secondsElapsed++
                val timeString = formatSeconds(secondsElapsed)

                // إرسال الوقت للواجهة
                val intent = Intent(TIMER_ACTION)
                intent.putExtra(EXTRA_TIME, timeString)
                sendBroadcast(intent)

                // تحديث الإشعار بالوقت (اختياري)
                updateNotification(timeString)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
        secondsElapsed = 0
    }

    private fun formatSeconds(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }

    private fun startForegroundNotification() {
        createNotificationChannel()
        val notification = buildNotification("00:00:00")
        startForeground(1, notification)
    }

    private fun updateNotification(time: String) {
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(1, buildNotification(time))
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("جاري التسجيل...")
            .setContentText("المدة: $text")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true) // لمنع الإزعاج عند التحديث
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Recording Service", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startRecording() {
        // تسمية الملف بالتاريخ والوقت
        val timeStamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date())
        val fileName = "REC_$timeStamp.mp3"

        // استخدام المجلد المخصص للمستندات الصوتية
        val file = File(getExternalFilesDir(null), fileName)

        mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(file.absolutePath)
            try {
                prepare()
                start()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }
    }

    private fun stopRecording() {
        mediaRecorder?.apply {
            try {
                stop()
                release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        mediaRecorder = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}