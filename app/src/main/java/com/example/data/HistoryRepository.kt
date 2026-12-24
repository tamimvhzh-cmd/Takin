package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom

class HistoryRepository(
    private val linkDao: SharedLinkDao,
    private val eventDao: ActivityEventDao
) {
    private val random = SecureRandom()
    private val tokenChars = "abcdefghjkmnpqrstuvwxyz23456789"

    val allLinks: Flow<List<SharedLinkEntity>> = linkDao.observeAllLinks()
    val allEvents: Flow<List<ActivityEventEntity>> = eventDao.observeAllEvents()

    val stats: Flow<HistoryStats> = allLinks.map { links ->
        val now = System.currentTimeMillis()
        HistoryStats(
            totalLinks = links.size,
            cloudLinks = links.count { it.isCloudLink },
            activeLinks = links.count { it.isServeable(now) },
            totalDownloads = links.sumOf { it.downloadCount },
            totalBytesServed = links.sumOf { it.bytesServed },
            pinnedCount = links.count { it.isPinned }
        )
    }

    fun observeLink(id: Long): Flow<SharedLinkEntity?> = linkDao.observeLinkById(id)

    fun observeEventsForLink(linkId: Long): Flow<List<ActivityEventEntity>> =
        eventDao.observeEventsForLink(linkId)

    suspend fun getLinkByToken(token: String): SharedLinkEntity? = linkDao.getLinkByToken(token)

    suspend fun createLink(
        displayTitle: String,
        originalFileName: String,
        category: FileCategory,
        mimeType: String,
        sizeBytes: Long,
        sourceUri: String?,
        cachedFilePath: String?,
        packageName: String? = null,
        versionName: String? = null,
        publicUrl: String? = null,
        hostProvider: String? = null,
        isCloudLink: Boolean = false,
        expiresAtOverride: Long? = null,
        expiryPreset: ExpiryPreset,
        maxDownloads: Int?
    ): SharedLinkEntity {
        val now = System.currentTimeMillis()
        val token = generateUniqueToken()
        val expiresAt = if (isCloudLink) {
            expiresAtOverride
        } else {
            expiryPreset.durationMillis?.let { now + it }
        }
        val entity = SharedLinkEntity(
            token = token,
            displayTitle = displayTitle.trim().ifBlank { originalFileName },
            originalFileName = originalFileName,
            category = category.name,
            mimeType = mimeType.ifBlank { "application/octet-stream" },
            sizeBytes = sizeBytes,
            sourceUri = sourceUri,
            cachedFilePath = cachedFilePath,
            packageName = packageName,
            versionName = versionName,
            publicUrl = publicUrl,
            hostProvider = hostProvider,
            isCloudLink = isCloudLink,
            createdAt = now,
            expiresAt = expiresAt,
            maxDownloads = maxDownloads?.takeIf { it > 0 }
        )
        val id = linkDao.insert(entity)
        val saved = entity.copy(id = id)
        logEvent(
            linkId = id,
            linkTitle = saved.displayTitle,
            type = if (isCloudLink) ActivityEventType.UPLOADED else ActivityEventType.CREATED,
            detail = if (isCloudLink) {
                "${hostProvider ?: "Cloud"} · ${formatBytes(sizeBytes)} · পাবলিক ইন্টারনেট লিংক"
            } else {
                "${category.label} · ${formatBytes(sizeBytes)} · লোকাল Wi-Fi"
            }
        )
        return saved
    }

    suspend fun recordDownload(link: SharedLinkEntity, bytesSent: Long, clientInfo: String) {
        val now = System.currentTimeMillis()
        linkDao.recordDownload(link.id, bytesSent, now)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.DOWNLOADED,
            detail = "$clientInfo · ${formatBytes(bytesSent)}"
        )
    }

    suspend fun togglePin(link: SharedLinkEntity) {
        val newPin = !link.isPinned
        linkDao.setPinned(link.id, newPin)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = if (newPin) ActivityEventType.PINNED else ActivityEventType.UNPINNED,
            detail = if (newPin) "হিস্ট্রির উপরে পিন করা হয়েছে" else "পিন সরানো হয়েছে"
        )
    }

    suspend fun togglePause(link: SharedLinkEntity) {
        val newPause = !link.isPaused
        linkDao.setPaused(link.id, newPause)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = if (newPause) ActivityEventType.PAUSED else ActivityEventType.RESUMED,
            detail = if (newPause) "লিংক সাময়িকভাবে পজ করা হয়েছে" else "লিংক আবার চালু করা হয়েছে"
        )
    }

    suspend fun setExpiry(link: SharedLinkEntity, preset: ExpiryPreset) {
        val newExpiry = preset.durationMillis?.let { System.currentTimeMillis() + it }
        linkDao.setExpiresAt(link.id, newExpiry)
        if (link.isPaused) linkDao.setPaused(link.id, false)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.EXTENDED,
            detail = if (newExpiry == null) "মেয়াদ স্থায়ী করা হয়েছে" else "মেয়াদ ${preset.label} নির্ধারণ করা হয়েছে"
        )
    }

    suspend fun extendByMillis(link: SharedLinkEntity, extraMillis: Long, label: String) {
        val base = maxOf(System.currentTimeMillis(), link.expiresAt ?: System.currentTimeMillis())
        val newExpiry = base + extraMillis
        linkDao.setExpiresAt(link.id, newExpiry)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.EXTENDED,
            detail = "$label সময় বাড়ানো হয়েছে"
        )
    }

    suspend fun expireNow(link: SharedLinkEntity) {
        linkDao.setExpiresAt(link.id, System.currentTimeMillis() - 1000L)
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.EXPIRED,
            detail = "ম্যানুয়ালি মেয়াদ শেষ করা হয়েছে"
        )
    }

    suspend fun renameLink(link: SharedLinkEntity, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        linkDao.rename(link.id, trimmed)
    }

    suspend fun logCopy(link: SharedLinkEntity, url: String) {
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.COPIED,
            detail = url
        )
    }

    suspend fun logShare(link: SharedLinkEntity) {
        logEvent(
            linkId = link.id,
            linkTitle = link.displayTitle,
            type = ActivityEventType.SHARED,
            detail = "অ্যান্ড্রয়েড শেয়ার মেনুতে পাঠানো হয়েছে"
        )
    }

    suspend fun logServerEvent(started: Boolean, detail: String) {
        logEvent(
            linkId = null,
            linkTitle = "Wi-Fi সার্ভার",
            type = if (started) ActivityEventType.SERVER_STARTED else ActivityEventType.SERVER_STOPPED,
            detail = detail
        )
    }

    suspend fun deleteLink(link: SharedLinkEntity) {
        link.cachedFilePath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists() && f.absolutePath.contains("shared_cache")) f.delete()
            }
        }
        linkDao.deleteById(link.id)
        logEvent(
            linkId = null,
            linkTitle = link.displayTitle,
            type = ActivityEventType.DELETED,
            detail = "${link.originalFileName} মুছে ফেলা হয়েছে"
        )
    }

    suspend fun purgeExpiredLinks(): Int {
        val now = System.currentTimeMillis()
        val expired = linkDao.getAllLinksOnce().filter { it.expiresAt != null && it.expiresAt <= now }
        expired.forEach { deleteLink(it) }
        return expired.size
    }

    suspend fun clearTimeline() {
        eventDao.clearAll()
    }

    suspend fun exportHistoryAsJson(baseUrl: String): String {
        val links = linkDao.getAllLinksOnce()
        val array = JSONArray()
        links.forEach { link ->
            array.put(
                JSONObject().apply {
                    put("id", link.id)
                    put("title", link.displayTitle)
                    put("fileName", link.originalFileName)
                    put("category", link.category)
                    put("sizeBytes", link.sizeBytes)
                    put("type", if (link.isCloudLink) "Cloud Internet" else "Local Wi-Fi")
                    put("provider", link.hostProvider ?: "Wi-Fi Local")
                    put("url", link.publicUrl ?: "$baseUrl/d/${link.token}")
                    put("downloads", link.downloadCount)
                    put("bytesServed", link.bytesServed)
                    put("pinned", link.isPinned)
                    put("status", link.computeStatus().label)
                    put("createdAt", formatTimestamp(link.createdAt))
                    put("expiresAt", link.expiresAt?.let(::formatTimestamp) ?: "স্থায়ী")
                }
            )
        }
        return JSONObject().apply {
            put("app", "Tamim Downloader")
            put("exportedAt", formatTimestamp(System.currentTimeMillis()))
            put("totalLinks", links.size)
            put("links", array)
        }.toString(2)
    }

    suspend fun exportHistoryAsCsv(baseUrl: String): String {
        val links = linkDao.getAllLinksOnce()
        val sb = StringBuilder()
        sb.appendLine("Title,File,Category,Type,Provider,Size,Downloads,Status,Pinned,URL,Created,Expires")
        links.forEach { link ->
            fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    esc(link.displayTitle),
                    esc(link.originalFileName),
                    esc(link.fileCategory().label),
                    esc(if (link.isCloudLink) "Cloud" else "Local Wi-Fi"),
                    esc(link.hostProvider ?: "Wi-Fi"),
                    esc(formatBytes(link.sizeBytes)),
                    link.downloadCount.toString(),
                    esc(link.computeStatus().label),
                    link.isPinned.toString(),
                    esc(link.publicUrl ?: "$baseUrl/d/${link.token}"),
                    esc(formatTimestamp(link.createdAt)),
                    esc(link.expiresAt?.let(::formatTimestamp) ?: "Never")
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private suspend fun logEvent(
        linkId: Long?,
        linkTitle: String?,
        type: ActivityEventType,
        detail: String
    ) {
        eventDao.insert(
            ActivityEventEntity(
                linkId = linkId,
                linkTitle = linkTitle,
                eventType = type.name,
                detail = detail,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    private suspend fun generateUniqueToken(): String {
        repeat(10) {
            val candidate = buildString(6) {
                repeat(6) { append(tokenChars[random.nextInt(tokenChars.length)]) }
            }
            if (linkDao.getLinkByToken(candidate) == null) return candidate
        }
        return java.util.UUID.randomUUID().toString().take(8)
    }
}
