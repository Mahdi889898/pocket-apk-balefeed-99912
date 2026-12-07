package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.BotPost
import com.example.data.model.MediaType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatRelativePersianTime(post: BotPost): String {
    val epochSeconds = post.baleDateEpoch
    if (epochSeconds <= 0L) return "هم‌اکنون"
    val nowSeconds = System.currentTimeMillis() / 1000L
    val diff = (nowSeconds - epochSeconds).coerceAtLeast(0L)
    return when {
        diff < 60L -> "لحظاتی پیش"
        diff < 3600L -> "${diff / 60L} دقیقه پیش"
        diff < 86400L -> "${diff / 3600L} ساعت پیش"
        diff < 604800L -> "${diff / 86400L} روز پیش"
        else -> {
            val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
            fmt.format(Date(epochSeconds * 1000L))
        }
    }
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
}

fun formatDuration(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return ""
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

fun mediaTypeLabel(type: MediaType): String = when (type) {
    MediaType.TEXT -> "پیام متنی"
    MediaType.PHOTO -> "تصویر"
    MediaType.VIDEO -> "ویدیو"
    MediaType.DOCUMENT -> "فایل"
    MediaType.AUDIO -> "صوت"
    MediaType.VOICE -> "پیام صوتی"
}

fun mediaTypeIcon(type: MediaType): ImageVector = when (type) {
    MediaType.TEXT -> Icons.Rounded.TextFields
    MediaType.PHOTO -> Icons.Rounded.Image
    MediaType.VIDEO -> Icons.Rounded.Videocam
    MediaType.DOCUMENT -> Icons.Rounded.Description
    MediaType.AUDIO -> Icons.Rounded.AudioFile
    MediaType.VOICE -> Icons.Rounded.Mic
}
