package com.example.sypayy.utils

import android.content.Context
import android.os.StatFs
import java.io.File
import java.util.Locale

object TimeFormatters {
    fun formatMs(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val tenths = (clamped % 1000L) / 100L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d.%d", hours, minutes, seconds, tenths)
        } else {
            String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
        }
    }

    fun formatMsCompact(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSeconds = clamped / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatUs(us: Long): String = formatMs(us / 1000L)

    fun formatSrtTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val hours = clamped / 3_600_000L
        val minutes = (clamped % 3_600_000L) / 60_000L
        val seconds = (clamped % 60_000L) / 1_000L
        val millis = clamped % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun parseSrtTimestamp(raw: String): Long? {
        val cleaned = raw.trim().replace('.', ',')
        val parts = cleaned.split(":", ",")
        if (parts.size != 4) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val s = parts[2].toLongOrNull() ?: return null
        val ms = parts[3].padEnd(3, '0').take(3).toLongOrNull() ?: return null
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }
}

object StorageUtils {
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun getAvailableInternalBytes(context: Context): Long {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
    }

    fun isLowStorageForExport(context: Context, estimatedBytes: Long = 150L * 1024L * 1024L): Boolean {
        return getAvailableInternalBytes(context) < estimatedBytes
    }

    fun getExportsDir(context: Context): File {
        return File(context.filesDir, "exports").apply { mkdirs() }
    }

    fun getVoiceoversDir(context: Context): File {
        return File(context.filesDir, "voiceovers").apply { mkdirs() }
    }

    fun getThumbnailsDir(context: Context): File {
        return File(context.cacheDir, "thumbnails").apply { mkdirs() }
    }

    fun getSubtitlesDir(context: Context): File {
        return File(context.filesDir, "subtitles").apply { mkdirs() }
    }

    fun calculateCacheSizeBytes(context: Context): Long {
        return folderSize(context.cacheDir)
    }

    fun clearCache(context: Context): Boolean {
        return context.cacheDir.listFiles()?.all { it.deleteRecursively() } ?: true
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
