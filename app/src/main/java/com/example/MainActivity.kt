package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.sheets.GenerateLinkSheet
import com.example.ui.sheets.LinkDetailSheet
import com.example.ui.sheets.LinkReadySheet
import com.example.ui.sheets.QrCodeDialog
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.InkOnCyan
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SurfaceLayer1
import com.example.ui.theme.SurfaceLayer2
import com.example.ui.theme.TamimDownloaderTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.collectLatest

private object Routes {
    const val HUB = "hub"
    const val FILES = "files"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(Routes.HUB, R.string.nav_hub, Icons.Rounded.Home, Icons.Outlined.Home, "nav_hub"),
    NavDestination(Routes.FILES, R.string.nav_files, Icons.Rounded.FolderOpen, Icons.Outlined.FolderOpen, "nav_files"),
    NavDestination(Routes.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    NavDestination(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TamimDownloaderTheme {
                TamimDownloaderApp()
            }
        }
    }
}

@Composable
private fun TamimDownloaderApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HUB
    val snackbarHostState = remember { SnackbarHostState() }

    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allLinks by viewModel.allLinks.collectAsStateWithLifecycle()
    val filteredLinks by viewModel.filteredLinks.collectAsStateWithLifecycle()
    val allEvents by viewModel.allEvents.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val nowTick by viewModel.nowTick.collectAsStateWithLifecycle()
    val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val historySort by viewModel.historySort.collectAsStateWithLifecycle()
    val installedApps by viewModel.filteredInstalledApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val appSearchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
    val pendingSelections by viewModel.pendingSelections.collectAsStateWithLifecycle()
    val isGeneratingLinks by viewModel.isGeneratingLinks.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val uploadError by viewModel.uploadError.collectAsStateWithLifecycle()
    val readyLinks by viewModel.readyLinks.collectAsStateWithLifecycle()
    val qrModalLink by viewModel.qrModalLink.collectAsStateWithLifecycle()
    val detailLinkId by viewModel.detailLinkId.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    // Collect toast/snackbar notifications
    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission Photo Picker launchers
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25),
        onResult = { uris -> viewModel.onMediaPicked(uris) }
    )
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15),
        onResult = { uris -> viewModel.onMediaPicked(uris) }
    )
    val mixedMediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25),
        onResult = { uris -> viewModel.onMediaPicked(uris) }
    )

    // Zero-permission SAF document & APK launchers
    val anyFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.onDocumentsPicked(uris) }
    )
    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.onDocumentsPicked(uris) }
    )

    // Runtime notification permission for Android 13+ foreground server notification
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ -> viewModel.startServer() }
    )

    val toggleServerWithPermission: () -> Unit = {
        if (serverState.isRunning) {
            viewModel.stopServer()
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.startServer()
            }
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBase,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = SurfaceLayer2,
                        contentColor = TextPrimary,
                        actionColor = ElectricCyan,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },
            floatingActionButton = {
                if (currentRoute == Routes.HUB || currentRoute == Routes.HISTORY) {
                    FloatingActionButton(
                        onClick = { anyFilePickerLauncher.launch(arrayOf("*/*")) },
                        containerColor = ElectricCyan,
                        contentColor = InkOnCyan,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("fab_add_file")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_file)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SurfaceLayer1,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = SurfaceLayer1,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = CyanContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HUB
                    ) {
                        composable(Routes.HUB) {
                            HubScreen(
                                serverState = serverState,
                                stats = stats,
                                links = allLinks,
                                nowTick = nowTick,
                                onPickPhotos = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickVideos = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickAnyFile = {
                                    anyFilePickerLauncher.launch(arrayOf("*/*"))
                                },
                                onOpenInstalledApps = { navigateTo(Routes.FILES) },
                                onOpenHistory = { navigateTo(Routes.HISTORY) },
                                onCopyLink = viewModel::copyLink,
                                onShareLink = { viewModel.shareLink(context, it) },
                                onShowQr = viewModel::showQrFor,
                                onOpenInBrowser = { viewModel.openLinkInBrowser(context, it) },
                                onOpenDetail = { viewModel.openDetail(it.id) },
                                urlProvider = viewModel::currentUrlFor
                            )
                        }

                        composable(Routes.FILES) {
                            FilesScreen(
                                installedApps = installedApps,
                                isLoadingApps = isLoadingApps,
                                appSearchQuery = appSearchQuery,
                                includeSystemApps = settings.includeSystemApps,
                                onLoadApps = { viewModel.loadInstalledAppsIfNeeded(force = false) },
                                onRefreshApps = { viewModel.loadInstalledAppsIfNeeded(force = true) },
                                onSearchQueryChange = viewModel::setAppSearchQuery,
                                onToggleSystemApps = viewModel::toggleIncludeSystemApps,
                                onPickPhotos = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onPickVideos = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onPickVisualAny = {
                                    mixedMediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onPickDocuments = {
                                    anyFilePickerLauncher.launch(arrayOf("*/*"))
                                },
                                onPickApkFiles = {
                                    apkPickerLauncher.launch(
                                        arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")
                                    )
                                },
                                onShareSelectedApps = viewModel::onInstalledAppsSelected
                            )
                        }

                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                stats = stats,
                                filteredLinks = filteredLinks,
                                events = allEvents,
                                query = historyQuery,
                                activeFilter = historyFilter,
                                activeSort = historySort,
                                compactView = settings.compactHistory,
                                nowTick = nowTick,
                                urlProvider = viewModel::currentUrlFor,
                                onQueryChange = viewModel::setHistoryQuery,
                                onFilterChange = viewModel::setHistoryFilter,
                                onSortChange = viewModel::setHistorySort,
                                onToggleCompact = { viewModel.updateCompactHistory(!settings.compactHistory) },
                                onPurgeExpired = viewModel::purgeExpiredLinks,
                                onClearTimeline = viewModel::clearTimeline,
                                onTogglePin = viewModel::togglePin,
                                onTogglePause = viewModel::togglePause,
                                onExtend24h = { viewModel.extendLinkExpiry(it, 86_400_000L, "+২৪ ঘণ্টা") },
                                onExpireNow = viewModel::expireLinkNow,
                                onCopyLink = viewModel::copyLink,
                                onShareLink = { viewModel.shareLink(context, it) },
                                onShowQr = viewModel::showQrFor,
                                onOpenBrowser = { viewModel.openLinkInBrowser(context, it) },
                                onDeleteLink = viewModel::deleteLink,
                                onOpenDetail = { viewModel.openDetail(it.id) }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                serverState = serverState,
                                settings = settings,
                                cacheSizeBytes = cacheSizeBytes,
                                onRefreshCache = viewModel::refreshCacheSize,
                                onClearCache = viewModel::clearUnusedCache,
                                onToggleServer = toggleServerWithPermission,
                                onUpdateDefaultLinkMode = viewModel::updateDefaultLinkMode,
                                onUpdatePort = viewModel::updatePreferredPort,
                                onUpdateDefaultExpiry = viewModel::updateDefaultExpiry,
                                onUpdateAutoStart = viewModel::updateAutoStart,
                                onUpdateCompactHistory = viewModel::updateCompactHistory,
                                onExportJson = { viewModel.exportHistory(context, asCsv = false) },
                                onExportCsv = { viewModel.exportHistory(context, asCsv = true) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Generate Link Sheet
    if (pendingSelections.isNotEmpty()) {
        GenerateLinkSheet(
            items = pendingSelections,
            defaultLinkMode = settings.defaultLinkMode,
            defaultExpiry = settings.defaultExpiry,
            isGenerating = isGeneratingLinks,
            uploadProgress = uploadProgress,
            uploadError = uploadError,
            onDismiss = viewModel::dismissGenerateSheet,
            onConfirmGenerate = viewModel::generateLinks
        )
    }

    // Link Ready Sheet
    if (readyLinks.isNotEmpty()) {
        LinkReadySheet(
            links = readyLinks,
            urlProvider = viewModel::currentUrlFor,
            onDismiss = viewModel::dismissReadySheet,
            onCopy = viewModel::copyLink,
            onShare = { viewModel.shareLink(context, it) },
            onOpenBrowser = { viewModel.openLinkInBrowser(context, it) },
            onShowQr = viewModel::showQrFor
        )
    }

    // QR Code Modal Dialog
    qrModalLink?.let { link ->
        QrCodeDialog(
            link = link,
            url = viewModel.currentUrlFor(link),
            onDismiss = viewModel::dismissQrModal,
            onCopy = { viewModel.copyLink(link) },
            onShare = { viewModel.shareLink(context, link) },
            onOpenBrowser = { viewModel.openLinkInBrowser(context, link) }
        )
    }

    // Link Detail & Per-Link Activity Log Sheet
    detailLinkId?.let { id ->
        val link by viewModel.observeLinkDetail(id).collectAsStateWithLifecycle(initialValue = null)
        val linkEvents by viewModel.observeEventsForLink(id).collectAsStateWithLifecycle(initialValue = emptyList())
        link?.let { activeLink ->
            LinkDetailSheet(
                link = activeLink,
                events = linkEvents,
                url = viewModel.currentUrlFor(activeLink),
                nowTick = nowTick,
                onDismiss = viewModel::closeDetail,
                onCopy = { viewModel.copyLink(activeLink) },
                onShare = { viewModel.shareLink(context, activeLink) },
                onShowQr = { viewModel.showQrFor(activeLink) },
                onOpenBrowser = { viewModel.openLinkInBrowser(context, activeLink) },
                onTogglePin = { viewModel.togglePin(activeLink) },
                onTogglePause = { viewModel.togglePause(activeLink) },
                onSetExpiry = { preset -> viewModel.setLinkExpiry(activeLink, preset) },
                onExpireNow = { viewModel.expireLinkNow(activeLink) },
                onRename = { newTitle -> viewModel.renameLink(activeLink, newTitle) },
                onDelete = { viewModel.deleteLink(activeLink) }
            )
        }
    }
}
