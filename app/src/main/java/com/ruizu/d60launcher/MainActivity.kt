package com.ruizu.d60launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var ivHomeWallpaper: ImageView
    private lateinit var rvMenu: RecyclerView
    private lateinit var tvBattery: TextView

    private var pendingWallpaperIsLockScreen = false
    private val screenReceiver = ScreenReceiver()
    private var isScreenReceiverRegistered = false

    private val pickWallpaperLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@registerForActivityResult
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val ok = WallpaperPrefs.saveWallpaper(this, uri, pendingWallpaperIsLockScreen)
            if (ok) {
                if (!pendingWallpaperIsLockScreen) {
                    applyHomeWallpaper()
                }
                val targetName = if (pendingWallpaperIsLockScreen) "Layar Kunci" else "Beranda"
                Toast.makeText(this, "Wallpaper $targetName diperbarui", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Gagal memuat gambar wallpaper", Toast.LENGTH_SHORT).show()
            }
        }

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

        ivHomeWallpaper = findViewById(R.id.ivHomeWallpaper)
        rvMenu = findViewById(R.id.rvMenu)
        tvBattery = findViewById(R.id.tvBattery)

        registerScreenReceiver()
        setupHeaderEscape()
        setupMenuGrid()
        applyHomeWallpaper()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        applyHomeWallpaper()
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(batteryReceiver) }
    }

    override fun onDestroy() {
        unregisterScreenReceiver()
        super.onDestroy()
    }

    private fun registerScreenReceiver() {
        if (isScreenReceiverRegistered) return
        runCatching {
            registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
            isScreenReceiverRegistered = true
        }
    }

    private fun unregisterScreenReceiver() {
        if (!isScreenReceiverRegistered) return
        runCatching { unregisterReceiver(screenReceiver) }
        isScreenReceiverRegistered = false
    }

    private fun hideSystemBars() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private fun applyHomeWallpaper() {
        val bmp = WallpaperPrefs.loadWallpaperBitmap(this, isLockScreen = false)
        if (bmp != null) {
            ivHomeWallpaper.setImageBitmap(bmp)
        } else {
            ivHomeWallpaper.setImageDrawable(null)
        }
    }

    private fun setupHeaderEscape() {
        val headerView = findViewById<View>(R.id.headerContainer)
        headerView.setOnLongClickListener {
            showLauncherOptionsDialog()
            true
        }
    }

    private fun showLauncherOptionsDialog() {
        val autoLockEnabled = WallpaperPrefs.isLockScreenEnabled(this)
        val autoLockLabel = if (autoLockEnabled) {
            "Auto Lock Layar Mati: ON (Matikan)"
        } else {
            "Auto Lock Layar Mati: OFF (Aktifkan)"
        }

        val options = arrayOf(
            "Kunci Layar Sekarang",
            autoLockLabel,
            "Pilih Pemutar Musik",
            "Ganti Wallpaper Beranda",
            "Ganti Wallpaper Layar Kunci",
            "Reset Wallpaper Beranda",
            "Reset Wallpaper Layar Kunci",
            "Buka Settings Android"
        )
        AlertDialog.Builder(this)
            .setTitle("Opsi Launcher")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> startActivity(Intent(this, LockScreenActivity::class.java))
                    1 -> {
                        val nextState = !autoLockEnabled
                        WallpaperPrefs.setLockScreenEnabled(this, nextState)
                        Toast.makeText(
                            this,
                            if (nextState) "Auto lock layar mati diaktifkan" else "Auto lock layar mati dimatikan",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    2 -> showMusicPickerDialog()
                    3 -> {
                        pendingWallpaperIsLockScreen = false
                        pickWallpaperLauncher.launch(arrayOf("image/*"))
                    }
                    4 -> {
                        pendingWallpaperIsLockScreen = true
                        pickWallpaperLauncher.launch(arrayOf("image/*"))
                    }
                    5 -> {
                        WallpaperPrefs.clearWallpaper(this, isLockScreen = false)
                        applyHomeWallpaper()
                        Toast.makeText(this, "Wallpaper beranda direset", Toast.LENGTH_SHORT).show()
                    }
                    6 -> {
                        WallpaperPrefs.clearWallpaper(this, isLockScreen = true)
                        Toast.makeText(this, "Wallpaper layar kunci direset", Toast.LENGTH_SHORT).show()
                    }
                    7 -> startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .show()
    }

    private fun setupMenuGrid() {
        val menus = listOf(
            LauncherMenuItem("Music", R.drawable.ic_launcher_music) { openMusicPlayerOrPicker() },
            LauncherMenuItem("Folder", R.drawable.ic_launcher_folder) { openFileManager() },
            LauncherMenuItem("Clock", R.drawable.ic_launcher_clock) {
                startActivity(Intent(this, LockScreenActivity::class.java))
            },
            LauncherMenuItem("Pictures", R.drawable.ic_launcher_gallery) { openGallery() },
            LauncherMenuItem("Calc", R.drawable.ic_launcher_calculator) { openCalculator() },
            LauncherMenuItem("Settings", R.drawable.ic_launcher_settings) { showLauncherOptionsDialog() }
        )
        rvMenu.layoutManager = GridLayoutManager(this, 3)
        rvMenu.adapter = MenuAdapter(menus)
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
                Toast.makeText(this, "Tersimpan: ${labels[which]}", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun openFileManager() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "*/*" }
        runCatching { startActivity(Intent.createChooser(intent, "Folder")) }
            .onFailure { Toast.makeText(this, "File manager tidak tersedia", Toast.LENGTH_SHORT).show() }
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
        runCatching { startActivity(Intent.createChooser(intent, "Pictures")) }
            .onFailure { Toast.makeText(this, "Galeri tidak tersedia", Toast.LENGTH_SHORT).show() }
    }

    private fun openCalculator() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
        }
        runCatching { startActivity(intent) }
            .onFailure { Toast.makeText(this, "Kalkulator tidak tersedia", Toast.LENGTH_SHORT).show() }
    }

    private fun sendMediaKey(keyCode: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
