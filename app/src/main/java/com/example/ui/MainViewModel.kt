package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TamimApp
import com.example.cloud.CloudUploadProgress
import com.example.data.ActivityEventEntity
import com.example.data.ExpiryPreset
import com.example.data.FileCategory
import com.example.data.HistoryFilter
import com.example.data.HistoryStats
import com.example.data.InstalledAppInfo
import com.example.data.LinkMode
import com.example.data.LinkStatus
import com.example.data.PendingSelection
import com.example.data.ServerSettings
import com.example.data.ServerState
import com.example.data.SharedLinkEntity
import com.example.data.SortOption
import com.example.data.computeStatus
import com.example.data.formatBytes
import com.example.server.LinkServerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TamimApp
    private val container = app.container
    private val repository = container.repository
    private val settingsStore = container.settingsStore
    private val fileInspector = container.fileInspector
    private val cloudUploader = container.cloudUploader
    private val httpServer = container.httpServer

    val serverState: StateFlow<ServerState> = httpServer.state

    val settings: StateFlow<ServerSettings> = settingsStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ServerSettings()
    )

    val allLinks: StateFlow<List<SharedLinkEntity>> = repository.allLinks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allEvents: StateFlow<List<ActivityEventEntity>> = repository.allEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val stats: StateFlow<HistoryStats> = repository.stats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryStats()
    )

    private val _nowTick = MutableStateFlow(System.currentTimeMillis())
    val nowTick: StateFlow<Long> = _nowTick.asStateFlow()

    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _historySort = MutableStateFlow(SortOption.NEWEST)
    val historySort: StateFlow<SortOption> = _historySort.asStateFlow()

    val filteredLinks: StateFlow<List<SharedLinkEntity>> = combine(
        allLinks,
        _historyQuery,
        _historyFilter,
        _historySort,
        _nowTick
    ) { links, query, filter, sort, now ->
        val q = query.trim().lowercase()
        val filtered = links.filter { link ->
            val matchesQuery = q.isEmpty() ||
                link.displayTitle.lowercase().contains(q) ||
                link.originalFileName.lowercase().contains(q) ||
                link.token.lowercase().contains(q) ||
                (link.publicUrl?.lowercase()?.contains(q) == true) ||
                (link.hostProvider?.lowercase()?.contains(q) == true) ||
                (link.packageName?.lowercase()?.contains(q) == true)

            if (!matchesQuery) return@filter false

            val status = link.computeStatus(now)
            val cat = link.fileCategory()
            when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.CLOUD -> link.isCloudLink
                HistoryFilter.PINNED -> link.isPinned
                HistoryFilter.ACTIVE -> status == LinkStatus.ACTIVE || status == LinkStatus.EXPIRING_SOON
                HistoryFilter.EXPIRING_SOON -> status == LinkStatus.EXPIRING_SOON
                HistoryFilter.EXPIRED -> status == LinkStatus.EXPIRED || status == LinkStatus.LIMIT_REACHED
                HistoryFilter.PHOTOS -> cat == FileCategory.PHOTO
                HistoryFilter.VIDEOS -> cat == FileCategory.VIDEO
                HistoryFilter.APKS -> cat == FileCategory.APK || cat == FileCategory.APP_APK
                HistoryFilter.FILES -> cat == FileCategory.DOCUMENT || cat == FileCategory.AUDIO ||
                    cat == FileCategory.ARCHIVE || cat == FileCategory.OTHER
            }
        }

        val comparator = when (sort) {
            SortOption.NEWEST -> compareByDescending<SharedLinkEntity> { it.isPinned }
                .thenByDescending { it.createdAt }
            SortOption.MOST_DOWNLOADED -> compareByDescending<SharedLinkEntity> { it.isPinned }
                .thenByDescending { it.downloadCount }
                .thenByDescending { it.createdAt }
            SortOption.LARGEST_SIZE -> compareByDescending<SharedLinkEntity> { it.isPinned }
                .thenByDescending { it.sizeBytes }
            SortOption.EXPIRING_FIRST -> compareByDescending<SharedLinkEntity> { it.isPinned }
                .thenBy { it.expiresAt ?: Long.MAX_VALUE }
            SortOption.NAME_AZ -> compareByDescending<SharedLinkEntity> { it.isPinned }
                .thenBy { it.displayTitle.lowercase() }
        }
        filtered.sortedWith(comparator)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _appSearchQuery = MutableStateFlow("")
    val appSearchQuery: StateFlow<String> = _appSearchQuery.asStateFlow()

    val filteredInstalledApps: StateFlow<List<InstalledAppInfo>> = combine(
        _installedApps,
        _appSearchQuery
    ) { apps, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _pendingSelections = MutableStateFlow<List<PendingSelection>>(emptyList())
    val pendingSelections: StateFlow<List<PendingSelection>> = _pendingSelections.asStateFlow()

    private val _isGeneratingLinks = MutableStateFlow(false)
    val isGeneratingLinks: StateFlow<Boolean> = _isGeneratingLinks.asStateFlow()

    private val _uploadProgress = MutableStateFlow<CloudUploadProgress?>(null)
    val uploadProgress: StateFlow<CloudUploadProgress?> = _uploadProgress.asStateFlow()

    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError: StateFlow<String?> = _uploadError.asStateFlow()

    private val _readyLinks = MutableStateFlow<List<SharedLinkEntity>>(emptyList())
    val readyLinks: StateFlow<List<SharedLinkEntity>> = _readyLinks.asStateFlow()

    private val _qrModalLink = MutableStateFlow<SharedLinkEntity?>(null)
    val qrModalLink: StateFlow<SharedLinkEntity?> = _qrModalLink.asStateFlow()

    private val _detailLinkId = MutableStateFlow<Long?>(null)
    val detailLinkId: StateFlow<Long?> = _detailLinkId.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val initialSettings = settingsStore.settings.first()
            _historySort.value = initialSettings.defaultSort
            if (initialSettings.autoStartServer) {
                startServer(initialSettings.preferredPort)
            }
            refreshCacheSize()
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                _nowTick.value = System.currentTimeMillis()
                httpServer.refreshIp()
            }
        }
    }

    fun observeLinkDetail(id: Long) = repository.observeLink(id)
    fun observeEventsForLink(id: Long) = repository.observeEventsForLink(id)

    fun startServer(portOverride: Int? = null) {
        viewModelScope.launch {
            val port = portOverride ?: settingsStore.settings.first().preferredPort
            val started = httpServer.start(port)
            LinkServerService.start(app, port)
            if (started) {
                _messages.emit("Wi-Fi সার্ভার চালু: ${httpServer.state.value.baseUrl()}")
            } else {
                _messages.emit(httpServer.state.value.errorMessage ?: "সার্ভার চালু করা যায়নি")
            }
        }
    }

    fun stopServer() {
        httpServer.stop()
        LinkServerService.stop(app)
        viewModelScope.launch { _messages.emit("Wi-Fi সার্ভার বন্ধ হয়েছে") }
    }

    fun refreshNetwork() {
        httpServer.refreshIp()
        viewModelScope.launch {
            _messages.emit("নেটওয়ার্ক রিফ্রেশ হয়েছে")
        }
    }

    fun setHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun setHistorySort(sort: SortOption) {
        _historySort.value = sort
        viewModelScope.launch { settingsStore.setDefaultSort(sort) }
    }

    fun setAppSearchQuery(query: String) {
        _appSearchQuery.value = query
    }

    fun loadInstalledAppsIfNeeded(force: Boolean = false) {
        if (!force && _installedApps.value.isNotEmpty()) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            val includeSystem = settingsStore.settings.first().includeSystemApps
            _installedApps.value = fileInspector.loadInstalledApps(includeSystem)
            _isLoadingApps.value = false
        }
    }

    fun toggleIncludeSystemApps(include: Boolean) {
        viewModelScope.launch {
            settingsStore.setIncludeSystemApps(include)
            _isLoadingApps.value = true
            _installedApps.value = fileInspector.loadInstalledApps(include)
            _isLoadingApps.value = false
        }
    }

    fun onMediaPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val inspected = uris.mapNotNull { fileInspector.inspectUri(it, persistPermission = false) }
            if (inspected.isEmpty()) {
                _messages.emit("নির্বাচিত ছবি/ভিডিও পড়া যাচ্ছে না")
                return@launch
            }
            _uploadError.value = null
            _pendingSelections.value = inspected
        }
    }

    fun onDocumentsPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val inspected = uris.mapNotNull { fileInspector.inspectUri(it, persistPermission = true) }
            if (inspected.isEmpty()) {
                _messages.emit("নির্বাচিত ফাইলটি পড়া যাচ্ছে না")
                return@launch
            }
            _uploadError.value = null
            _pendingSelections.value = inspected
        }
    }

    fun onInstalledAppsSelected(apps: List<InstalledAppInfo>) {
        if (apps.isEmpty()) return
        _uploadError.value = null
        _pendingSelections.value = apps.map { fileInspector.installedAppToSelection(it) }
    }

    fun dismissGenerateSheet() {
        if (_isGeneratingLinks.value) return
        _uploadError.value = null
        _uploadProgress.value = null
        _pendingSelections.value = emptyList()
    }

    fun dismissReadySheet() {
        _readyLinks.value = emptyList()
    }

    fun generateLinks(
        customTitle: String?,
        linkMode: LinkMode,
        expiryPreset: ExpiryPreset,
        maxDownloads: Int?,
        cacheMediaCopy: Boolean
    ) {
        val items = _pendingSelections.value
        if (items.isEmpty() || _isGeneratingLinks.value) return

        viewModelScope.launch {
            _isGeneratingLinks.value = true
            _uploadError.value = null
            _uploadProgress.value = null

            val created = ArrayList<SharedLinkEntity>()

            if (linkMode == LinkMode.PUBLIC_CLOUD) {
                for ((idx, item) in items.withIndex()) {
                    _uploadProgress.value = CloudUploadProgress(
                        fileName = item.originalFileName,
                        providerLabel = "সার্ভারের সাথে সংযোগ হচ্ছে...",
                        bytesUploaded = 0L,
                        totalBytes = item.sizeBytes,
                        itemIndex = idx + 1,
                        totalItems = items.size
                    )

                    val result = cloudUploader.upload(
                        localFilePath = item.localFilePath,
                        sourceUri = item.sourceUri,
                        fileName = item.originalFileName,
                        mimeType = item.mimeType,
                        category = item.category,
                        expiryPreset = expiryPreset,
                        itemIndex = idx + 1,
                        totalItems = items.size,
                        onProgress = { progress ->
                            _uploadProgress.value = progress
                        }
                    )

                    if (result.isFailure) {
                        val errMsg = result.exceptionOrNull()?.localizedMessage
                            ?: "আপলোড ব্যর্থ হয়েছে। ইন্টারনেট সংযোগ চেক করুন।"
                        _uploadError.value = errMsg
                        _uploadProgress.value = null
                        _isGeneratingLinks.value = false
                        _messages.emit(errMsg)
                        return@launch
                    }

                    val uploaded = result.getOrThrow()
                    val title = if (items.size == 1 && !customTitle.isNullOrBlank()) {
                        customTitle.trim()
                    } else {
                        item.displayName
                    }

                    val now = System.currentTimeMillis()
                    val expiresAt = uploaded.effectiveExpiryMillis?.let { now + it }

                    val saved = repository.createLink(
                        displayTitle = title,
                        originalFileName = item.originalFileName,
                        category = item.category,
                        mimeType = item.mimeType,
                        sizeBytes = uploaded.uploadedBytes.coerceAtLeast(item.sizeBytes),
                        sourceUri = item.sourceUri?.toString(),
                        cachedFilePath = item.localFilePath,
                        packageName = item.packageName,
                        versionName = item.versionName,
                        publicUrl = uploaded.downloadUrl,
                        hostProvider = uploaded.providerName,
                        isCloudLink = true,
                        expiresAtOverride = expiresAt,
                        expiryPreset = expiryPreset,
                        maxDownloads = maxDownloads
                    )
                    created.add(saved)
                }
            } else {
                // Optional local Wi-Fi mode
                if (!httpServer.state.value.isRunning) {
                    val port = settingsStore.settings.first().preferredPort
                    httpServer.start(port)
                    LinkServerService.start(app, port)
                }

                for (item in items) {
                    val title = if (items.size == 1 && !customTitle.isNullOrBlank()) {
                        customTitle.trim()
                    } else {
                        item.displayName
                    }

                    var cachedPath = item.localFilePath
                    var resolvedSize = item.sizeBytes
                    val shouldCache = cachedPath == null && item.sourceUri != null &&
                        (cacheMediaCopy || item.category == FileCategory.PHOTO || item.category == FileCategory.VIDEO)
                    if (shouldCache) {
                        val (path, copiedBytes) = fileInspector.cacheUriIfPossible(item.sourceUri!!, item.originalFileName)
                        if (path != null) {
                            cachedPath = path
                            if (copiedBytes > 0L) resolvedSize = copiedBytes
                        }
                    }

                    val saved = repository.createLink(
                        displayTitle = title,
                        originalFileName = item.originalFileName,
                        category = item.category,
                        mimeType = item.mimeType,
                        sizeBytes = resolvedSize,
                        sourceUri = item.sourceUri?.toString(),
                        cachedFilePath = cachedPath,
                        packageName = item.packageName,
                        versionName = item.versionName,
                        publicUrl = null,
                        hostProvider = "Wi-Fi Local",
                        isCloudLink = false,
                        expiryPreset = expiryPreset,
                        maxDownloads = maxDownloads
                    )
                    created.add(saved)
                }
            }

            _pendingSelections.value = emptyList()
            _uploadProgress.value = null
            _isGeneratingLinks.value = false
            _readyLinks.value = created
            refreshCacheSize()
            _messages.emit(
                if (created.size == 1) {
                    if (linkMode == LinkMode.PUBLIC_CLOUD) "পাবলিক ডাউনলোড লিংক তৈরি হয়েছে!" else "Wi-Fi ডাউনলোড লিংক তৈরি হয়েছে!"
                } else {
                    "${created.size}টি ডাউনলোড লিংক তৈরি হয়েছে!"
                }
            )
        }
    }

    fun showQrFor(link: SharedLinkEntity) {
        _qrModalLink.value = link
    }

    fun dismissQrModal() {
        _qrModalLink.value = null
    }

    fun openDetail(linkId: Long) {
        _detailLinkId.value = linkId
    }

    fun closeDetail() {
        _detailLinkId.value = null
    }

    fun currentUrlFor(link: SharedLinkEntity): String {
        return link.publicUrl?.takeIf { it.isNotBlank() } ?: httpServer.state.value.linkUrl(link.token)
    }

    fun copyLink(link: SharedLinkEntity) {
        val url = currentUrlFor(link)
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Tamim Download Link", url))
        viewModelScope.launch {
            repository.logCopy(link, url)
            _messages.emit("লিংক কপি হয়েছে! এখন যে কাউকে পাঠান")
        }
    }

    fun shareLink(context: Context, link: SharedLinkEntity) {
        val url = currentUrlFor(link)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, link.displayTitle)
            putExtra(
                Intent.EXTRA_TEXT,
                "${link.displayTitle} (${formatBytes(link.sizeBytes)}) ডাউনলোড করতে নিচের লিংকে ক্লিক করুন:\n$url\n\n— Tamim Downloader"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "ডাউনলোড লিংক শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        viewModelScope.launch { repository.logShare(link) }
    }

    fun openLinkInBrowser(context: Context, link: SharedLinkEntity) {
        viewModelScope.launch {
            if (!link.isCloudLink && !httpServer.state.value.isRunning) {
                val port = settingsStore.settings.first().preferredPort
                httpServer.start(port)
                LinkServerService.start(app, port)
            }
            val url = currentUrlFor(link)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { context.startActivity(intent) }.isSuccess
            if (opened && link.isCloudLink) {
                repository.recordDownload(link, link.sizeBytes, "ব্রাউজার ওপেন")
            } else if (!opened) {
                _messages.emit("লিংক খোলার জন্য কোনো ব্রাউজার পাওয়া যায়নি")
            }
        }
    }

    fun togglePin(link: SharedLinkEntity) {
        viewModelScope.launch {
            repository.togglePin(link)
            _messages.emit(if (!link.isPinned) "উপরে পিন করা হয়েছে" else "পিন সরানো হয়েছে")
        }
    }

    fun togglePause(link: SharedLinkEntity) {
        viewModelScope.launch {
            repository.togglePause(link)
            _messages.emit(if (!link.isPaused) "লিংক পজ করা হয়েছে" else "লিংক আবার চালু হয়েছে")
        }
    }

    fun setLinkExpiry(link: SharedLinkEntity, preset: ExpiryPreset) {
        viewModelScope.launch {
            repository.setExpiry(link, preset)
            _messages.emit("মেয়াদ ${preset.label} করা হয়েছে")
        }
    }

    fun extendLinkExpiry(link: SharedLinkEntity, extraMillis: Long, label: String) {
        viewModelScope.launch {
            repository.extendByMillis(link, extraMillis, label)
            _messages.emit("মেয়াদ $label বাড়ানো হয়েছে")
        }
    }

    fun expireLinkNow(link: SharedLinkEntity) {
        viewModelScope.launch {
            repository.expireNow(link)
            _messages.emit("লিংকের মেয়াদ শেষ করা হয়েছে")
        }
    }

    fun renameLink(link: SharedLinkEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameLink(link, newTitle)
            _messages.emit("নাম পরিবর্তন হয়েছে")
        }
    }

    fun deleteLink(link: SharedLinkEntity) {
        viewModelScope.launch {
            repository.deleteLink(link)
            if (_detailLinkId.value == link.id) _detailLinkId.value = null
            if (_qrModalLink.value?.id == link.id) _qrModalLink.value = null
            refreshCacheSize()
            _messages.emit("${link.displayTitle} মুছে ফেলা হয়েছে")
        }
    }

    fun purgeExpiredLinks() {
        viewModelScope.launch {
            val removed = repository.purgeExpiredLinks()
            refreshCacheSize()
            _messages.emit(
                if (removed > 0) "${removed}টি মেয়াদোত্তীর্ণ লিংক মুছে ফেলা হয়েছে"
                else "মুছে ফেলার মতো কোনো মেয়াদোত্তীর্ণ লিংক নেই"
            )
        }
    }

    fun clearTimeline() {
        viewModelScope.launch {
            repository.clearTimeline()
            _messages.emit("টাইমলাইন পরিষ্কার করা হয়েছে")
        }
    }

    fun updateDefaultLinkMode(mode: LinkMode) {
        viewModelScope.launch {
            settingsStore.setDefaultLinkMode(mode)
            _messages.emit("ডিফল্ট মোড: ${mode.label}")
        }
    }

    fun updatePreferredPort(port: Int) {
        viewModelScope.launch {
            val clamped = port.coerceIn(1024, 65535)
            settingsStore.setPreferredPort(clamped)
            if (httpServer.state.value.isRunning) {
                httpServer.stop()
                httpServer.start(clamped)
                LinkServerService.start(app, clamped)
            }
            _messages.emit("সার্ভার পোর্ট $clamped করা হয়েছে")
        }
    }

    fun updateDefaultExpiry(preset: ExpiryPreset) {
        viewModelScope.launch {
            settingsStore.setDefaultExpiry(preset)
            _messages.emit("ডিফল্ট মেয়াদ: ${preset.label}")
        }
    }

    fun updateAutoStart(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoStartServer(enabled) }
    }

    fun updateCompactHistory(compact: Boolean) {
        viewModelScope.launch { settingsStore.setCompactHistory(compact) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = fileInspector.getCacheSizeBytes()
        }
    }

    fun clearUnusedCache() {
        viewModelScope.launch {
            val activePaths = allLinks.value.mapNotNull { it.cachedFilePath }.toSet()
            val freed = fileInspector.clearUnusedCache(activePaths)
            refreshCacheSize()
            _messages.emit(
                if (freed > 0L) "${formatBytes(freed)} ক্যাশ পরিষ্কার হয়েছে"
                else "ক্যাশ আগে থেকেই পরিষ্কার"
            )
        }
    }

    fun exportHistory(context: Context, asCsv: Boolean) {
        viewModelScope.launch {
            val baseUrl = httpServer.state.value.baseUrl()
            val payload = if (asCsv) {
                repository.exportHistoryAsCsv(baseUrl)
            } else {
                repository.exportHistoryAsJson(baseUrl)
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (asCsv) "text/csv" else "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Tamim Downloader History")
                putExtra(Intent.EXTRA_TEXT, payload)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(
                    Intent.createChooser(intent, if (asCsv) "CSV এক্সপোর্ট" else "JSON এক্সপোর্ট").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }
}
