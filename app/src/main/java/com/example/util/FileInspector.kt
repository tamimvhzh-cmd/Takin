package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.FileCategory
import com.example.data.InstalledAppInfo
import com.example.data.PendingSelection
import com.example.data.classifyFile
import com.example.data.sanitizeFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class FileInspector(private val context: Context) {

    private val cacheDirRoot: File
        get() = File(context.filesDir, "shared_cache").apply { if (!exists()) mkdirs() }

    suspend fun inspectUri(uri: Uri, persistPermission: Boolean = true): PendingSelection? =
        withContext(Dispatchers.IO) {
            if (persistPermission) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }

            var displayName: String? = null
            var sizeBytes = 0L

            runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }

            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "shared_file"
            val resolvedName = sanitizeFileName(displayName ?: fallbackName)

            if (sizeBytes <= 0L) {
                runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) sizeBytes = afd.length
                    }
                }
            }

            val category = classifyFile(resolvedName, mimeType)
            val titleWithoutExt = resolvedName.substringBeforeLast('.').ifBlank { resolvedName }

            PendingSelection(
                id = UUID.randomUUID().toString(),
                displayName = titleWithoutExt,
                originalFileName = resolvedName,
                mimeType = mimeType,
                sizeBytes = sizeBytes.coerceAtLeast(0L),
                category = category,
                sourceUri = uri
            )
        }

    /**
     * Copies a picked URI into app-private shared cache so links remain serveable even after
     * temporary Photo Picker permissions expire or the user switches apps.
     */
    suspend fun cacheUriIfPossible(uri: Uri, preferredFileName: String): Pair<String?, Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = sanitizeFileName(preferredFileName)
                val dest = File(cacheDirRoot, "${System.currentTimeMillis()}_${safeName}")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        val copied = input.copyTo(output, bufferSize = 64 * 1024)
                        return@withContext dest.absolutePath to copied
                    }
                }
                null to 0L
            }.getOrElse { null to 0L }
        }

    fun installedAppToSelection(app: InstalledAppInfo): PendingSelection {
        val cleanName = sanitizeFileName("${app.appName}_${app.versionName}.apk")
        return PendingSelection(
            id = "app_${app.packageName}",
            displayName = app.appName,
            originalFileName = cleanName,
            mimeType = "application/vnd.android.package-archive",
            sizeBytes = app.apkSizeBytes,
            category = FileCategory.APP_APK,
            localFilePath = app.apkPath,
            packageName = app.packageName,
            versionName = app.versionName,
            appIcon = app.icon
        )
    }

    suspend fun loadInstalledApps(includeSystem: Boolean): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val seenPackages = HashSet<String>()
            val result = ArrayList<InstalledAppInfo>()

            for (resolveInfo in resolved) {
                val pkgName = resolveInfo.activityInfo?.packageName ?: continue
                if (!seenPackages.add(pkgName)) continue

                val appInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkgName, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkgName, 0)
                    }
                }.getOrNull() ?: continue

                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (isSystem && !includeSystem) continue

                val apkFile = File(appInfo.sourceDir)
                if (!apkFile.exists() || !apkFile.canRead()) continue

                val pkgInfo = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkgName, 0)
                    }
                }.getOrNull()

                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkgName)
                val icon = runCatching { pm.getApplicationIcon(appInfo) }.getOrNull()

                result.add(
                    InstalledAppInfo(
                        appName = label,
                        packageName = pkgName,
                        versionName = pkgInfo?.versionName ?: "1.0",
                        apkPath = apkFile.absolutePath,
                        apkSizeBytes = apkFile.length(),
                        isSystemApp = isSystem,
                        icon = icon
                    )
                )
            }

            result.sortedBy { it.appName.lowercase() }
        }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        if (!cacheDirRoot.exists()) return@withContext 0L
        cacheDirRoot.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearUnusedCache(activePaths: Set<String>): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        cacheDirRoot.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in activePaths) {
                val len = file.length()
                if (file.delete()) freed += len
            }
        }
        freed
    }
}
