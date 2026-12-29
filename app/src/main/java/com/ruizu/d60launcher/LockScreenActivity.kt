package com.ruizu.d60launcher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockScreenActivity : AppCompatActivity() {

    private lateinit var tvLockBattery: TextView
    private lateinit var ivLockMusicIcon: ImageView
    private lateinit var tvLockTrackTitle: TextView
    private lateinit var tvLockTrackArtist: TextView
    private lateinit var tvLockLyrics: TextView
    private lateinit var btnLockPlayPause: ImageButton

    private val handler = Handler(Looper.getMainLooper())
    private var lastTrackKey: String? = null

    private val pollRunnable = object : Runnable {
        override fun run() {
            refreshNowPlaying()
            handler.postDelayed(this, 2000L)
        }
    }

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
        ivLockMusicIcon = findViewById(R.id.ivLockMusicIcon)
        tvLockTrackTitle = findViewById(R.id.tvLockTrackTitle)
        tvLockTrackArtist = findViewById(R.id.tvLockTrackArtist)
        tvLockLyrics = findViewById(R.id.tvLockLyrics)
        btnLockPlayPause = findViewById(R.id.btnLockPlayPause)

        val bmp = WallpaperPrefs.loadWallpaperBitmap(this, isLockScreen = true)
            ?: WallpaperPrefs.loadWallpaperBitmap(this, isLockScreen = false)
        if (bmp != null) ivWallpaper.setImageBitmap(bmp)

        findViewById<View>(R.id.btnUnlock).setOnClickListener { finish() }
        ivWallpaper.setOnClickListener { finish() }

        ivLockMusicIcon.setOnClickListener { openPreferredPlayer() }
        findViewById<ImageButton>(R.id.btnLockPrev).setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
        btnLockPlayPause.setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            handler.postDelayed({ refreshNowPlaying() }, 250L)
        }
        findViewById<ImageButton>(R.id.btnLockNext).setOnClickListener {
            sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            handler.postDelayed({ refreshNowPlaying() }, 350L)
        }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        refreshNowPlaying()
        handler.postDelayed(pollRunnable, 2000L)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(pollRunnable)
        runCatching { unregisterReceiver(batteryReceiver) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            finish()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun resolvePreferredPackage(): String? {
        val saved = MusicPrefs.getMusicPackage(this)
        if (!saved.isNullOrBlank()) return saved
        val candidates = listOf(
            "com.rremix.aplayer",
            "com.aplayer.music",
            "app.aplayer"
        )
        return candidates.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null }
    }

    private fun openPreferredPlayer() {
        val pkg = resolvePreferredPackage() ?: return
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        startActivity(intent)
    }

    private fun findActiveController(): MediaController? {
        val preferredPkg = resolvePreferredPackage()
        val controllers = try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            manager.getActiveSessions(ComponentName(this, MediaListenerService::class.java))
        } catch (_: Exception) {
            emptyList()
        }
        if (controllers.isEmpty()) return null
        return controllers.firstOrNull { it.packageName.contains("aplayer", ignoreCase = true) }
            ?: controllers.firstOrNull { it.packageName == preferredPkg }
            ?: controllers.first()
    }

    private fun refreshNowPlaying() {
        val controller = findActiveController()
        val metadata = controller?.metadata
        val title = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)?.trim()
        val artist = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)?.trim()

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val isPlaying = controller?.playbackState?.state == PlaybackState.STATE_PLAYING ||
            audioManager.isMusicActive

        btnLockPlayPause.setImageResource(
            if (isPlaying) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play
        )

        val pkg = controller?.packageName ?: resolvePreferredPackage()
        if (pkg != null) {
            val icon = runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()
            if (icon != null) ivLockMusicIcon.setImageDrawable(icon)
        }

        if (!title.isNullOrEmpty()) {
            tvLockTrackTitle.text = title
            tvLockTrackArtist.text = if (!artist.isNullOrEmpty()) artist else "APlayer"
            tvLockTrackTitle.isSelected = true

            val trackKey = "$title|$artist"
            if (trackKey != lastTrackKey) {
                lastTrackKey = trackKey
                val lyrics = LyricsHelper.findLocalLyrics(this, title, artist)
                tvLockLyrics.text = lyrics ?: "Lirik tidak tersedia di perangkat"
            }
        } else {
            lastTrackKey = null
            tvLockTrackTitle.text = "APlayer"
            tvLockTrackArtist.text = if (isPlaying) "Sedang memutar" else "Siap diputar"
            tvLockLyrics.text = "Lirik tidak tersedia di perangkat"
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
