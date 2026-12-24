package com.example.data

import android.graphics.drawable.Drawable
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class FileCategory(val label: String) {
    PHOTO("ছবি"),
    VIDEO("ভিডিও"),
    APK("APK"),
    APP_APK("অ্যাপ"),
    DOCUMENT("ডকুমেন্ট"),
    AUDIO("অডিও"),
    ARCHIVE("জিপ/ফাইল"),
    OTHER("ফাইল")
}

enum class LinkMode(val label: String) {
    PUBLIC_CLOUD("ইন্টারনেট লিংক"),
    LOCAL_WIFI("লোকাল Wi-Fi")
}

enum class ActivityEventType(val label: String) {
    CREATED("লিংক তৈরি হয়েছে"),
    UPLOADED("ক্লাউডে আপলোড সম্পন্ন"),
    DOWNLOADED("ডাউনলোড / ওপেন হয়েছে"),
    COPIED("লিংক কপি হয়েছে"),
    SHARED("শেয়ার করা হয়েছে"),
    PAUSED("পজ করা হয়েছে"),
    RESUMED("চালু করা হয়েছে"),
    PINNED("পিন করা হয়েছে"),
    UNPINNED("আনপিন করা হয়েছে"),
    EXTENDED("মেয়াদ বাড়ানো হয়েছে"),
    EXPIRED("মেয়াদ শেষ"),
    DELETED("মুছে ফেলা হয়েছে"),
    SERVER_STARTED("সার্ভার চালু হয়েছে"),
    SERVER_STOPPED("সার্ভার বন্ধ হয়েছে")
}

enum class LinkStatus(val label: String) {
    ACTIVE("সক্রিয়"),
    EXPIRING_SOON("শীঘ্রই শেষ"),
    PAUSED("পজ করা"),
    EXPIRED("মেয়াদ শেষ"),
    LIMIT_REACHED("লিমিট শেষ")
}

enum class ExpiryPreset(val label: String, val durationMillis: Long?) {
    ONE_HOUR("১ ঘণ্টা", 60L * 60L * 1000L),
    TWELVE_HOURS("১২ ঘণ্টা", 12L * 60L * 60L * 1000L),
    TWENTY_FOUR_HOURS("২৪ ঘণ্টা", 24L * 60L * 60L * 1000L),
    THREE_DAYS("৩ দিন", 3L * 24L * 60L * 60L * 1000L),
    SEVEN_DAYS("৭ দিন", 7L * 24L * 60L * 60L * 1000L),
    NEVER("স্থায়ী", null)
}

enum class SortOption(val label: String) {
    NEWEST("নতুন আগে"),
    MOST_DOWNLOADED("বেশি ডাউনলোড"),
    LARGEST_SIZE("বড় ফাইল আগে"),
    EXPIRING_FIRST("শীঘ্রই শেষ হবে"),
    NAME_AZ("নাম অনুযায়ী")
}

enum class HistoryFilter(val label: String) {
    ALL("সব"),
    CLOUD("ইন্টারনেট"),
    PINNED("পিন করা"),
    ACTIVE("সক্রিয়"),
    EXPIRING_SOON("শীঘ্রই শেষ"),
    EXPIRED("মেয়াদ শেষ"),
    PHOTOS("ছবি"),
    VIDEOS("ভিডিও"),
    APKS("APK/অ্যাপ"),
    FILES("ফাইল")
}

data class PendingSelection(
    val id: String,
    val displayName: String,
    val originalFileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val category: FileCategory,
    val sourceUri: Uri? = null,
    val localFilePath: String? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val appIcon: Drawable? = null
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val apkPath: String,
    val apkSizeBytes: Long,
    val isSystemApp: Boolean,
    val icon: Drawable?
)

data class ServerState(
    val isRunning: Boolean = false,
    val isStarting: Boolean = false,
    val hostIp: String = "0.0.0.0",
    val port: Int = 8080,
    val activeTransfers: Int = 0,
    val errorMessage: String? = null,
    val isWifiConnected: Boolean = false
) {
    fun baseUrl(): String = "http://$hostIp:$port"
    fun linkUrl(token: String): String = "http://$hostIp:$port/d/$token"
}

data class HistoryStats(
    val totalLinks: Int = 0,
    val cloudLinks: Int = 0,
    val activeLinks: Int = 0,
    val totalDownloads: Int = 0,
    val totalBytesServed: Long = 0L,
    val pinnedCount: Int = 0
)

fun SharedLinkEntity.computeStatus(now: Long = System.currentTimeMillis()): LinkStatus {
    if (isPaused) return LinkStatus.PAUSED
    if (maxDownloads != null && downloadCount >= maxDownloads) return LinkStatus.LIMIT_REACHED
    if (expiresAt != null && expiresAt <= now) return LinkStatus.EXPIRED
    if (expiresAt != null && (expiresAt - now) <= 2L * 60L * 60L * 1000L) return LinkStatus.EXPIRING_SOON
    return LinkStatus.ACTIVE
}

fun SharedLinkEntity.isServeable(now: Long = System.currentTimeMillis()): Boolean {
    return computeStatus(now).let { it == LinkStatus.ACTIVE || it == LinkStatus.EXPIRING_SOON }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
        "$bytes B"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
}

fun formatCountdown(expiresAt: Long?, now: Long = System.currentTimeMillis()): String {
    if (expiresAt == null) return "স্থায়ী লিংক"
    val remaining = expiresAt - now
    if (remaining <= 0L) return "মেয়াদ শেষ"
    val minutes = remaining / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        days >= 1L -> "${days}দিন ${hours % 24L}ঘণ্টা বাকি"
        hours >= 1L -> "${hours}ঘণ্টা ${minutes % 60L}মি বাকি"
        minutes >= 1L -> "${minutes}মি বাকি"
        else -> "${(remaining / 1000L).coerceAtLeast(1L)}সে বাকি"
    }
}

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val diff = (now - timestamp).coerceAtLeast(0L)
    val seconds = diff / 1000L
    val minutes = seconds / 60L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        seconds < 45L -> "এইমাত্র"
        minutes < 60L -> "${minutes}মি আগে"
        hours < 24L -> "${hours}ঘণ্টা আগে"
        days == 1L -> "গতকাল"
        days < 7L -> "${days}দিন আগে"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestamp))
    }
}

fun formatTimestamp(timestamp: Long): String {
    return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.US).format(Date(timestamp))
}

fun dayGroupLabel(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    val dateFmt = SimpleDateFormat("yyyyMMdd", Locale.US)
    val today = dateFmt.format(Date(now))
    val yesterday = dateFmt.format(Date(now - 86_400_000L))
    val target = dateFmt.format(Date(timestamp))
    return when (target) {
        today -> "আজ"
        yesterday -> "গতকাল"
        else -> SimpleDateFormat("EEEE, MMM d", Locale.US).format(Date(timestamp))
    }
}

fun classifyFile(fileName: String, mimeType: String?): FileCategory {
    val lowerName = fileName.lowercase(Locale.US)
    val lowerMime = mimeType?.lowercase(Locale.US).orEmpty()
    return when {
        lowerName.endsWith(".apk") || lowerName.endsWith(".xapk") || lowerName.endsWith(".apks") ||
            lowerMime == "application/vnd.android.package-archive" -> FileCategory.APK
        lowerMime.startsWith("image/") ||
            lowerName.endsWithAny(".jpg", ".jpeg", ".png", ".webp", ".gif", ".heic", ".bmp") -> FileCategory.PHOTO
        lowerMime.startsWith("video/") ||
            lowerName.endsWithAny(".mp4", ".mkv", ".mov", ".webm", ".avi", ".3gp") -> FileCategory.VIDEO
        lowerMime.startsWith("audio/") ||
            lowerName.endsWithAny(".mp3", ".m4a", ".wav", ".flac", ".ogg", ".aac") -> FileCategory.AUDIO
        lowerName.endsWithAny(".zip", ".rar", ".7z", ".tar", ".gz", ".bz2") ||
            lowerMime.contains("zip") || lowerMime.contains("compressed") -> FileCategory.ARCHIVE
        lowerMime.startsWith("text/") || lowerMime == "application/pdf" ||
            lowerName.endsWithAny(".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".csv", ".json", ".xml") -> FileCategory.DOCUMENT
        else -> FileCategory.OTHER
    }
}

fun sanitizeFileName(raw: String): String {
    val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "_").trim()
    return cleaned.ifBlank { "shared_file" }
}

private fun String.endsWithAny(vararg suffixes: String): Boolean {
    return suffixes.any { this.endsWith(it) }
}
