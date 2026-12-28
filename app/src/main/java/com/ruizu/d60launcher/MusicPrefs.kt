package com.ruizu.d60launcher

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat

object MusicPrefs {
    private const val PREF_NAME = "ruizu_d60_prefs"
    private const val KEY_MUSIC_PKG = "music_package_name"

    fun getMusicPackage(context: Context): String? =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MUSIC_PKG, null)
            ?.takeIf { it.isNotBlank() }

    fun setMusicPackage(context: Context, packageName: String?) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MUSIC_PKG, packageName)
            .apply()
    }

    fun getMusicLabel(context: Context): String {
        val pkg = getMusicPackage(context) ?: return "Media Key"
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    fun getMusicIcon(context: Context): Drawable? {
        val pkg = getMusicPackage(context)
            ?: return ContextCompat.getDrawable(context, android.R.drawable.ic_media_play)
        return try {
            context.packageManager.getApplicationIcon(pkg)
        } catch (_: PackageManager.NameNotFoundException) {
            ContextCompat.getDrawable(context, android.R.drawable.ic_media_play)
        }
    }
}
