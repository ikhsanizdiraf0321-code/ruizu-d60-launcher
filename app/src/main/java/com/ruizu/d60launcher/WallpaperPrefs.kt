package com.ruizu.d60launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object WallpaperPrefs {
    private const val PREF_NAME = "ruizu_d60_wallpaper_prefs"
    private const val KEY_HOME_WP = "home_wallpaper_path"
    private const val KEY_LOCK_WP = "lock_wallpaper_path"
    private const val KEY_LOCK_ENABLED = "lock_screen_enabled"

    fun isLockScreenEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCK_ENABLED, true)

    fun setLockScreenEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LOCK_ENABLED, enabled)
            .apply()
    }

    fun saveWallpaper(context: Context, uri: Uri, isLockScreen: Boolean): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val targetName = if (isLockScreen) "lock_wallpaper.jpg" else "home_wallpaper.jpg"
            val outFile = File(context.filesDir, targetName)

            val bitmap = BitmapFactory.decodeStream(input)
            input.close()
            if (bitmap == null) return false

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bitmap.recycle()

            val key = if (isLockScreen) KEY_LOCK_WP else KEY_HOME_WP
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, outFile.absolutePath)
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearWallpaper(context: Context, isLockScreen: Boolean) {
        val key = if (isLockScreen) KEY_LOCK_WP else KEY_HOME_WP
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val path = prefs.getString(key, null)
        if (path != null) {
            runCatching { File(path).delete() }
        }
        prefs.edit().remove(key).apply()
    }

    fun loadWallpaperBitmap(context: Context, isLockScreen: Boolean): Bitmap? {
        val key = if (isLockScreen) KEY_LOCK_WP else KEY_HOME_WP
        val path = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(key, null) ?: return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }
}
