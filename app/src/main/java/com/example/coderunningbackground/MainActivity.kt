package com.example.coderunningbackground

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: RecordingsAdapter
    private lateinit var tvTimer: TextView
    private lateinit var tvPath: TextView
    private var mediaPlayer: MediaPlayer? = null

    // مستقبل لتحديث العداد من الخدمة
    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val time = intent?.getStringExtra(AudioRecordService.EXTRA_TIME)
            if (time != null) {
                tvTimer.text = time
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val btnStart = findViewById<Button>(R.id.btnStart)
        val btnStop = findViewById<Button>(R.id.btnStop)
        tvTimer = findViewById(R.id.tvTimer)
        tvPath = findViewById(R.id.tvPath)
        recyclerView = findViewById(R.id.rvRecordings)

        // عرض مسار الحفظ للمستخدم
        val path = getExternalFilesDir(null)?.absolutePath ?: "غير معروف"
        tvPath.text = "مكان الحفظ: $path"

        setupRecyclerView()

        btnStart.setOnClickListener {
            if (checkPermissions()) {
                val intent = Intent(this, AudioRecordService::class.java).apply { action = "START" }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
                Toast.makeText(this, "بدأ التسجيل", Toast.LENGTH_SHORT).show()
            } else {
                requestPermissions()
            }
        }

        btnStop.setOnClickListener {
            val intent = Intent(this, AudioRecordService::class.java).apply { action = "STOP" }
            startService(intent)
            tvTimer.text = "00:00:00" // تصفير العداد
            Toast.makeText(this, "تم الحفظ", Toast.LENGTH_SHORT).show()

            // تحديث القائمة
            recyclerView.postDelayed({ loadRecordings() }, 500)
        }
    }

    override fun onResume() {
        super.onResume()
        // تسجيل المستقبل عند فتح التطبيق
        val filter = IntentFilter(AudioRecordService.TIMER_ACTION)
        // لأندرويد 13+ يجب تحديد نوع التصدير
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timerReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(timerReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        // إلغاء التسجيل لتوفير الموارد (الخدمة ستستمر بالعمل في الخلفية)
        try {
            unregisterReceiver(timerReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ... (نفس دوال setupRecyclerView, loadRecordings, playAudio, Permissions السابقة) ...
    // تأكد من نسخ دالة loadRecordings وباقي الدوال من الكود السابق هنا

    private fun setupRecyclerView() {
        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = RecordingsAdapter(emptyList()) { file -> playAudio(file) }
        recyclerView.adapter = adapter
        loadRecordings()
    }

    private fun loadRecordings() {
        val directory = getExternalFilesDir(null)
        val files = directory?.listFiles { file -> file.extension == "mp3" }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
        adapter.updateFiles(files)
    }

    private fun playAudio(file: File) {
        mediaPlayer?.release()
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            prepare()
            start()
        }
        Toast.makeText(this, "تشغيل: ${file.name}", Toast.LENGTH_SHORT).show()
    }

    private fun checkPermissions(): Boolean {
        val recordPermission = ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
        val notificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            PackageManager.PERMISSION_GRANTED
        }
        return recordPermission == PackageManager.PERMISSION_GRANTED && notificationPermission == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        ActivityCompat.requestPermissions(this, permissions.toTypedArray(), 101)
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaPlayer?.release()
    }
}

// ... (تأكد من وجود كلاس RecordingsAdapter هنا أيضاً كما في الرسالة السابقة) ...
class RecordingsAdapter(
    private var files: List<File>,
    private val onClick: (File) -> Unit
) : RecyclerView.Adapter<RecordingsAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvFileName)
        val btnPlay: View = view.findViewById(R.id.btnPlay)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_recording, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val file = files[position]
        holder.tvName.text = file.name
        holder.btnPlay.setOnClickListener { onClick(file) }
    }

    override fun getItemCount() = files.size

    fun updateFiles(newFiles: List<File>) {
        files = newFiles
        notifyDataSetChanged()
    }
}