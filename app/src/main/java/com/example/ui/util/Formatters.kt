package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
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

fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/ث"

fun formatDurationSeconds(sec: Long): String {
    if (sec <= 0) return "0د"
    val hrs = sec / 3600
    val mins = (sec % 3600) / 60
    val rem = sec % 60
    return when {
        hrs > 0 -> "${hrs}س ${mins}د"
        mins > 0 -> "${mins}د ${rem}ث"
        else -> "${rem}ث"
    }
}

fun formatTimestamp(millis: Long): String {
    if (millis <= 0) return "-"
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    return fmt.format(Date(millis))
}
