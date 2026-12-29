package com.ruizu.d60launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.BatteryManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockScreenActivity : AppCompatActivity() {

    private lateinit var tvLockBattery: TextView

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level < 0 || scale <= 0) {
                tvLockBattery.text = "--%"
                return
            }
            val pct = (level * 100f / scale).toInt().coerceIn(0, 100)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            tvLockBattery.text = if (charging) "⚡$pct%" else "$pct%"
            tvLockBattery.setTextColor(
                Color.parseColor(
                    when {
                        charging -> "#58A6FF"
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
        setContentView(R.layout.activity_lock_screen)

        val ivWallpaper = findViewById<ImageView>(R.id.ivLockWallpaper)
        tvLockBattery = findViewById(R.id.tvLockBattery)

        val bmp = WallpaperPrefs.loadWallpaperBitmap(this, isLockScreen = true)
            ?: WallpaperPrefs.loadWallpaperBitmap(this, isLockScreen = false)
        if (bmp != null) {
            ivWallpaper.setImageBitmap(bmp)
        }

        findViewById<View>(R.id.btnUnlock).setOnClickListener { unlock() }
        ivWallpaper.setOnClickListener { unlock() }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(batteryReceiver) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            unlock()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun unlock() {
        finish()
    }
}
