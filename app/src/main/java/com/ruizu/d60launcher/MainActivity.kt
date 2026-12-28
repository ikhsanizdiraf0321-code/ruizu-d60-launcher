package com.ruizu.d60launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var rvMenu: RecyclerView
    private lateinit var ivMusicApp: ImageView
    private lateinit var tvTrack: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var tvBattery: TextView

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return

            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) {
                tvBattery.text = "--%"
                return
            }

            val pct = (level * 100f / scale).toInt().coerceIn(0, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            tvBattery.text = if (isCharging) "⚡$pct%" else "$pct%"
            tvBattery.setTextColor(
                Color.parseColor(
                    when {
                        isCharging -> "#58A6FF"
                        pct <= 15 -> "#F85149"
                        pct <= 30 -> "#D29922"
                        else -> "#7CE38B"
                    }
                )
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rvMenu = findViewById(R.id.rvMenu)
        ivMusicApp = findViewById(R.id.ivMusicApp)
        tvTrack = findViewById(R.id.tvTrack)
        btnPlay = findViewById(R.id.btnPlay)
        tvBattery = findViewById(R.id.tvBattery)

        setupHeaderEscape()
        setupMenuGrid()
        setupNowPlayingBar()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        refreshNowPlayingStatus()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun hideSystemBars() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private fun setupHeaderEscape() {
        val headerView = findViewById<View>(R.id.headerContainer)
        headerView.setOnLongClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
            true
        }
    }

    private fun setupMenuGrid() {
        val menus = listOf(
            LauncherMenuItem("Music", "♪") { openMusicPlayerOrPicker() },
            LauncherMenuItem("Folder", "📁") { openFileManager() },
            LauncherMenuItem("Record", "🎙") { openSoundRecorder() },
            LauncherMenuItem("Radio/BT", "📶") { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            LauncherMenuItem("Apps", "⊞") { showMusicPickerDialog() },
            LauncherMenuItem("Settings", "⚙") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        )
        rvMenu.layoutManager = GridLayoutManager(this, 3)
        rvMenu.adapter = MenuAdapter(menus)
    }

    private fun setupNowPlayingBar() {
        val openPlayerListener = View.OnClickListener { openMusicPlayerOrPicker() }
        ivMusicApp.setOnClickListener(openPlayerListener)
        tvTrack.setOnClickListener(openPlayerListener)

        ivMusicApp.setOnLongClickListener {
            showMusicPickerDialog()
            true
        }

        tvTrack.setOnLongClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            btnPlay.postDelayed({ refreshNowPlayingStatus() }, 250)
            true
        }

        btnPlay.setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            btnPlay.postDelayed({ refreshNowPlayingStatus() }, 250)
        }

        refreshNowPlayingStatus()
    }

    private fun refreshNowPlayingStatus() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val playing = audioManager.isMusicActive
        val playerLabel = MusicPrefs.getMusicLabel(this)
        val stateText = if (playing) "Playing" else "Ready"

        tvTrack.text = "$stateText • $playerLabel"
        tvTrack.isSelected = true

        val appIcon = MusicPrefs.getMusicIcon(this)
        ivMusicApp.setImageDrawable(appIcon)
        if (MusicPrefs.getMusicPackage(this) != null) {
            ivMusicApp.clearColorFilter()
        } else {
            ivMusicApp.setColorFilter(Color.parseColor("#7CE38B"))
        }

        btnPlay.setImageResource(
            if (playing) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play
        )
    }

    private fun openMusicPlayerOrPicker() {
        val pkg = MusicPrefs.getMusicPackage(this)
        if (pkg != null) {
            val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                startActivity(launchIntent)
                return
            }
        }
        sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        showMusicPickerDialog()
    }

    private fun showMusicPickerDialog() {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = packageManager.queryIntentActivities(mainIntent, 0)
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

        val labels = mutableListOf("Reset (Media Key)")
        val packages = mutableListOf<String?>(null)
        apps.forEach {
            labels.add(it.loadLabel(packageManager).toString())
            packages.add(it.activityInfo.packageName)
        }

        AlertDialog.Builder(this)
            .setTitle("Pilih Pemutar Musik")
            .setItems(labels.toTypedArray()) { _, which ->
                MusicPrefs.setMusicPackage(this, packages[which])
                refreshNowPlayingStatus()
                Toast.makeText(this, "Tersimpan: ${labels[which]}", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun openFileManager() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
        runCatching { startActivity(Intent.createChooser(intent, "Folder")) }
            .onFailure { Toast.makeText(this, "File manager tidak tersedia", Toast.LENGTH_SHORT).show() }
    }

    private fun openSoundRecorder() {
        val intent = Intent("android.provider.MediaStore.RECORD_SOUND")
        runCatching { startActivity(intent) }
            .onFailure { Toast.makeText(this, "Perekam suara tidak tersedia", Toast.LENGTH_SHORT).show() }
    }

    private fun sendMediaKey(keyCode: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
