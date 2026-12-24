package com.example.cloud

import android.content.Context
import android.net.Uri
import com.example.data.ExpiryPreset
import com.example.data.FileCategory
import com.example.data.sanitizeFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit

data class CloudUploadResult(
    val downloadUrl: String,
    val providerName: String,
    val uploadedBytes: Long,
    val effectiveExpiryMillis: Long?
)

data class CloudUploadProgress(
    val fileName: String,
    val providerLabel: String,
    val bytesUploaded: Long,
    val totalBytes: Long,
    val itemIndex: Int,
    val totalItems: Int
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (bytesUploaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

private class ProgressFileRequestBody(
    private val file: File,
    private val contentType: MediaType?,
    private val onProgress: (written: Long, total: Long) -> Unit
) : RequestBody() {
    override fun contentType(): MediaType? = contentType
    override fun contentLength(): Long = file.length()

    override fun writeTo(sink: BufferedSink) {
        val total = file.length()
        val buffer = ByteArray(32 * 1024)
        var uploaded = 0L
        FileInputStream(file).use { input ->
            var read: Int
            var lastEmitTime = 0L
            while (input.read(buffer).also { read = it } != -1) {
                uploaded += read
                sink.write(buffer, 0, read)
                val now = System.currentTimeMillis()
                if (now - lastEmitTime >= 120L || uploaded >= total) {
                    lastEmitTime = now
                    onProgress(uploaded, total)
                }
            }
        }
    }
}

class CloudUploadManager(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun upload(
        localFilePath: String?,
        sourceUri: Uri?,
        fileName: String,
        mimeType: String,
        category: FileCategory,
        expiryPreset: ExpiryPreset,
        itemIndex: Int,
        totalItems: Int,
        onProgress: (CloudUploadProgress) -> Unit
    ): Result<CloudUploadResult> = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        var tempFile: File? = null
        try {
            val fileToUpload: File = when {
                !localFilePath.isNullOrBlank() && File(localFilePath).let { it.exists() && it.canRead() } -> {
                    File(localFilePath)
                }
                sourceUri != null -> {
                    val temp = File(context.cacheDir, "upload_${System.currentTimeMillis()}_$safeName")
                    context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                    } ?: return@withContext Result.failure(IllegalStateException("ফাইলটি পড়া যাচ্ছে না।"))
                    tempFile = temp
                    temp
                }
                else -> return@withContext Result.failure(IllegalStateException("কোনো ফাইল পাওয়া যায়নি।"))
            }

            if (fileToUpload.length() <= 0L) {
                return@withContext Result.failure(IllegalStateException("ফাইলটি খালি (0 বাইট)।"))
            }

            val mediaType = mimeType.ifBlank { "application/octet-stream" }.toMediaTypeOrNull()
            val fileSize = fileToUpload.length()
            val isApk = category == FileCategory.APK || category == FileCategory.APP_APK ||
                safeName.lowercase().endsWith(".apk")

            val providers: List<suspend () -> CloudUploadResult> = when {
                isApk -> listOf(
                    { uploadToGoFile(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) },
                    { uploadToLitterbox(fileToUpload, safeName, mediaType, fileSize, expiryPreset, itemIndex, totalItems, onProgress) },
                    { uploadToTmpFiles(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) }
                )
                expiryPreset == ExpiryPreset.NEVER -> listOf(
                    { uploadToCatbox(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) },
                    { uploadToGoFile(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) },
                    { uploadToLitterbox(fileToUpload, safeName, mediaType, fileSize, ExpiryPreset.THREE_DAYS, itemIndex, totalItems, onProgress) },
                    { uploadToTmpFiles(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) }
                )
                else -> listOf(
                    { uploadToLitterbox(fileToUpload, safeName, mediaType, fileSize, expiryPreset, itemIndex, totalItems, onProgress) },
                    { uploadToTmpFiles(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) },
                    { uploadToGoFile(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) },
                    { uploadToCatbox(fileToUpload, safeName, mediaType, fileSize, itemIndex, totalItems, onProgress) }
                )
            }

            val errors = ArrayList<String>()
            for (attempt in providers) {
                val res = runCatching { attempt() }
                if (res.isSuccess) {
                    return@withContext res
                } else {
                    errors.add(res.exceptionOrNull()?.localizedMessage ?: "আপলোড ব্যর্থ")
                }
            }

            Result.failure(
                IllegalStateException(
                    "ইন্টারনেট আপলোড সম্পন্ন হয়নি। ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন। (${errors.lastOrNull() ?: ""})"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile?.let { runCatching { if (it.exists()) it.delete() } }
        }
    }

    private fun uploadToLitterbox(
        file: File,
        safeName: String,
        mediaType: MediaType?,
        totalBytes: Long,
        expiryPreset: ExpiryPreset,
        itemIndex: Int,
        totalItems: Int,
        onProgress: (CloudUploadProgress) -> Unit
    ): CloudUploadResult {
        val timeParam = when (expiryPreset) {
            ExpiryPreset.ONE_HOUR -> "1h"
            ExpiryPreset.TWELVE_HOURS -> "12h"
            ExpiryPreset.TWENTY_FOUR_HOURS -> "24h"
            ExpiryPreset.THREE_DAYS, ExpiryPreset.SEVEN_DAYS, ExpiryPreset.NEVER -> "72h"
        }
        val effectiveMillis = when (timeParam) {
            "1h" -> 60L * 60L * 1000L
            "12h" -> 12L * 60L * 60L * 1000L
            "24h" -> 24L * 60L * 60L * 1000L
            else -> 72L * 60L * 60L * 1000L
        }

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("reqtype", "fileupload")
            .addFormDataPart("time", timeParam)
            .addFormDataPart(
                "fileToUpload",
                safeName,
                ProgressFileRequestBody(file, mediaType) { written, total ->
                    onProgress(CloudUploadProgress(safeName, "Litterbox Cloud", written, total, itemIndex, totalItems))
                }
            )
            .build()

        val request = Request.Builder()
            .url("https://litterbox.catbox.moe/resources/internals/api.php")
            .header("User-Agent", "TamimDownloader/1.0 Android")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful || !text.startsWith("https://")) {
                throw IllegalStateException("Litterbox: HTTP ${response.code} ${text.take(80)}")
            }
            return CloudUploadResult(
                downloadUrl = text,
                providerName = "Litterbox ($timeParam)",
                uploadedBytes = totalBytes,
                effectiveExpiryMillis = effectiveMillis
            )
        }
    }

    private fun uploadToCatbox(
        file: File,
        safeName: String,
        mediaType: MediaType?,
        totalBytes: Long,
        itemIndex: Int,
        totalItems: Int,
        onProgress: (CloudUploadProgress) -> Unit
    ): CloudUploadResult {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("reqtype", "fileupload")
            .addFormDataPart(
                "fileToUpload",
                safeName,
                ProgressFileRequestBody(file, mediaType) { written, total ->
                    onProgress(CloudUploadProgress(safeName, "Catbox Cloud", written, total, itemIndex, totalItems))
                }
            )
            .build()

        val request = Request.Builder()
            .url("https://catbox.moe/user/api.php")
            .header("User-Agent", "TamimDownloader/1.0 Android")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful || !text.startsWith("https://")) {
                throw IllegalStateException("Catbox: HTTP ${response.code} ${text.take(80)}")
            }
            return CloudUploadResult(
                downloadUrl = text,
                providerName = "Catbox (স্থায়ী)",
                uploadedBytes = totalBytes,
                effectiveExpiryMillis = null
            )
        }
    }

    private fun uploadToTmpFiles(
        file: File,
        safeName: String,
        mediaType: MediaType?,
        totalBytes: Long,
        itemIndex: Int,
        totalItems: Int,
        onProgress: (CloudUploadProgress) -> Unit
    ): CloudUploadResult {
        if (totalBytes > 100L * 1024L * 1024L) {
            throw IllegalStateException("TmpFiles: ১০০ MB এর বেশি সমর্থিত নয়")
        }
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                safeName,
                ProgressFileRequestBody(file, mediaType) { written, total ->
                    onProgress(CloudUploadProgress(safeName, "TmpFiles Cloud", written, total, itemIndex, totalItems))
                }
            )
            .build()

        val request = Request.Builder()
            .url("https://tmpfiles.org/api/v1/upload")
            .header("User-Agent", "TamimDownloader/1.0 Android")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string()?.trim().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("TmpFiles: HTTP ${response.code}")
            }
            val json = JSONObject(raw)
            val pageUrl = json.optJSONObject("data")?.optString("url").orEmpty()
            if (!pageUrl.startsWith("http")) {
                throw IllegalStateException("TmpFiles: অবৈধ লিংক")
            }
            val httpsUrl = pageUrl.replaceFirst("http://", "https://")
            val directUrl = if (httpsUrl.contains("tmpfiles.org/dl/")) {
                httpsUrl
            } else {
                httpsUrl.replaceFirst("https://tmpfiles.org/", "https://tmpfiles.org/dl/")
            }
            return CloudUploadResult(
                downloadUrl = directUrl,
                providerName = "TmpFiles Direct",
                uploadedBytes = totalBytes,
                effectiveExpiryMillis = 60L * 60L * 1000L
            )
        }
    }

    private fun uploadToGoFile(
        file: File,
        safeName: String,
        mediaType: MediaType?,
        totalBytes: Long,
        itemIndex: Int,
        totalItems: Int,
        onProgress: (CloudUploadProgress) -> Unit
    ): CloudUploadResult {
        val serverName = runCatching {
            val req = Request.Builder()
                .url("https://api.gofile.io/servers")
                .header("User-Agent", "TamimDownloader/1.0 Android")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching "store1"
                val json = JSONObject(resp.body?.string().orEmpty())
                val servers = json.optJSONObject("data")?.optJSONArray("servers")
                if (servers != null && servers.length() > 0) {
                    servers.getJSONObject(0).optString("name", "store1").ifBlank { "store1" }
                } else {
                    "store1"
                }
            }
        }.getOrDefault("store1")

        val endpoints = listOf(
            "https://$serverName.gofile.io/contents/uploadfile",
            "https://$serverName.gofile.io/uploadFile",
            "https://store1.gofile.io/uploadFile"
        )

        var lastError = "GoFile ব্যর্থ"
        for (endpoint in endpoints) {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    safeName,
                    ProgressFileRequestBody(file, mediaType) { written, total ->
                        onProgress(CloudUploadProgress(safeName, "GoFile Cloud", written, total, itemIndex, totalItems))
                    }
                )
                .build()

            val request = Request.Builder()
                .url(endpoint)
                .header("User-Agent", "TamimDownloader/1.0 Android")
                .post(body)
                .build()

            val result = runCatching {
                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string()?.trim().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException("GoFile HTTP ${response.code}")
                    }
                    val json = JSONObject(raw)
                    if (json.optString("status") != "ok") {
                        throw IllegalStateException("GoFile status: ${json.optString("status")}")
                    }
                    val data = json.optJSONObject("data")
                    val downloadPage = data?.optString("downloadPage").orEmpty()
                    if (!downloadPage.startsWith("http")) {
                        throw IllegalStateException("GoFile লিংক পাওয়া যায়নি")
                    }
                    CloudUploadResult(
                        downloadUrl = downloadPage,
                        providerName = "GoFile Cloud",
                        uploadedBytes = totalBytes,
                        effectiveExpiryMillis = 7L * 24L * 60L * 60L * 1000L
                    )
                }
            }
            if (result.isSuccess) return result.getOrThrow()
            lastError = result.exceptionOrNull()?.localizedMessage ?: lastError
        }
        throw IllegalStateException(lastError)
    }
}
