package com.coolclock.app.data.ota

import android.content.Context
import android.net.Uri
import com.coolclock.app.data.model.GithubReleaseDto
import com.coolclock.app.data.network.ApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import okio.source
import java.io.ByteArrayInputStream
import java.io.InputStream

class OtaManager(private val context: Context) {

    suspend fun fetchGithubReleases(ownerRepo: String, limit: Int = 10): Result<List<GithubReleaseDto>> =
        withContext(Dispatchers.IO) {
            try {
                val clean = ownerRepo.trim().removePrefix("https://github.com/").removeSuffix("/")
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$clean/releases?per_page=$limit")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CoolClock-Android")
                    .build()
                ApiClient.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string() ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                    val list = ApiClient.json.decodeFromString<List<GithubReleaseDto>>(body)
                    Result.success(list)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchLatestGithubRelease(ownerRepo: String): Result<GithubReleaseDto> =
        withContext(Dispatchers.IO) {
            try {
                val clean = ownerRepo.trim().removePrefix("https://github.com/").removeSuffix("/")
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$clean/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CoolClock-Android")
                    .build()
                ApiClient.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("GitHub HTTP ${resp.code}"))
                    }
                    val body = resp.body?.string() ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                    val dto = ApiClient.json.decodeFromString<GithubReleaseDto>(body)
                    Result.success(dto)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun uploadLocalBin(
        deviceHost: String,
        uri: Uri,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Cannot read selected file"))
            uploadBytes(deviceHost, "firmware.bin", bytes, onProgress)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadAndFlashGithubAsset(
        deviceHost: String,
        downloadUrl: String,
        filename: String,
        onProgress: (Float) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            onProgress(0.05f)
            val req = Request.Builder()
                .url(downloadUrl)
                .header("User-Agent", "CoolClock-Android")
                .build()
            val bytes = ApiClient.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Download failed: HTTP ${resp.code}"))
                }
                resp.body?.bytes() ?: return@withContext Result.failure(IllegalStateException("Empty firmware"))
            }
            onProgress(0.35f)
            uploadBytes(deviceHost, filename, bytes) { uploadPct ->
                onProgress(0.35f + uploadPct * 0.65f)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun uploadBytes(
        deviceHost: String,
        filename: String,
        bytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<String> {
        val total = bytes.size.toLong().coerceAtLeast(1L)
        val fileBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = bytes.size.toLong()
            override fun writeTo(sink: BufferedSink) {
                val input: InputStream = ByteArrayInputStream(bytes)
                val buffer = ByteArray(4096)
                var uploaded = 0L
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploaded += read
                    onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("firmware", filename, fileBody)
            .build()

        val url = "${ApiClient.normalizeBaseUrl(deviceHost)}api/ota"
        val request = Request.Builder().url(url).post(multipart).build()
        ApiClient.okHttpClient.newCall(request).execute().use { resp ->
            val txt = resp.body?.string() ?: ""
            return if (resp.isSuccessful) {
                onProgress(1f)
                Result.success("OTA completato! CoolClock si sta riavviando.")
            } else {
                Result.failure(IllegalStateException("OTA fallito (${resp.code}): $txt"))
            }
        }
    }
}
