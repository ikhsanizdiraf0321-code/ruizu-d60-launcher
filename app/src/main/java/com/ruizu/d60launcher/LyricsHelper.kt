package com.ruizu.d60launcher

import android.content.Context
import android.os.Environment
import java.io.File

object LyricsHelper {

    fun findLocalLyrics(context: Context, title: String?, artist: String?): String? {
        val cleanTitle = title?.trim()?.lowercase().orEmpty()
        if (cleanTitle.isEmpty()) return null

        val candidateDirs = listOfNotNull(
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        ).distinct()

        val targetTokens = buildList {
            add(sanitize(cleanTitle))
            if (!artist.isNullOrBlank()) {
                add(sanitize("${artist.lowercase()} $cleanTitle"))
                add(sanitize("$cleanTitle ${artist.lowercase()}"))
            }
        }.filter { it.isNotBlank() }

        for (dir in candidateDirs) {
            if (!dir.exists() || !dir.isDirectory) continue
            val match = dir.walkTopDown()
                .maxDepth(2)
                .firstOrNull { file ->
                    file.isFile &&
                        (file.extension.equals("lrc", true) || file.extension.equals("txt", true)) &&
                        targetTokens.any { token -> sanitize(file.nameWithoutExtension).contains(token) }
                }
            if (match != null) {
                val raw = runCatching { match.readText() }.getOrNull() ?: continue
                val cleaned = stripLrcTimestamps(raw).trim()
                if (cleaned.isNotEmpty()) return cleaned
            }
        }
        return null
    }

    private fun stripLrcTimestamps(text: String): String =
        text.lines()
            .map { it.replace(Regex("""\[[0-9:.]+\]"""), "").trim() }
            .filter { it.isNotEmpty() && !it.startsWith("[ti:") && !it.startsWith("[ar:") }
            .joinToString("\n")

    private fun sanitize(input: String): String =
        input.lowercase().replace(Regex("""[^a-z0-9]+"""), " ").trim()
}
