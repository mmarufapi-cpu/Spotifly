package com.example.download

import com.example.data.innertube.InnertubeApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import kotlin.coroutines.coroutineContext

/**
 * Chunked HTTP Range offline audio downloader (Laya code pack Step 14).
 * Writes in 2 MB chunks directly into app-private storage so downloads stay
 * reliable even on unstable mobile connections and need zero storage permissions.
 */
object Downloader {
    private const val DEFAULT_CHUNK_SIZE = 2L * 1024L * 1024L // 2 MB

    suspend fun contentLength(url: String, userAgent: String = ""): Long? = withContext(Dispatchers.IO) {
        val headReq = Request.Builder()
            .url(url)
            .apply { if (userAgent.isNotBlank()) header("User-Agent", userAgent) }
            .head()
            .build()
        val fromHead = runCatching {
            InnertubeApi.okHttpClient.newCall(headReq).execute().use { res ->
                res.header("Content-Length")?.toLongOrNull()
            }
        }.getOrNull()
        if (fromHead != null && fromHead > 0L) return@withContext fromHead

        // Fallback: probe Content-Range with a 1-byte Range GET (YouTube googlevideo URLs often omit HEAD length)
        val probeReq = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .apply { if (userAgent.isNotBlank()) header("User-Agent", userAgent) }
            .get()
            .build()
        runCatching {
            InnertubeApi.okHttpClient.newCall(probeReq).execute().use { res ->
                val cr = res.header("Content-Range")
                cr?.substringAfter("/")?.trim()?.toLongOrNull()
            }
        }.getOrNull()
    }

    suspend fun downloadWithRanges(
        url: String,
        targetFile: File,
        userAgent: String = "",
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        val total = contentLength(url, userAgent)

        if (total != null && total > 0L) {
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.setLength(total)
                var offset = 0L
                while (offset < total) {
                    coroutineContext.ensureActive()
                    val end = minOf(offset + DEFAULT_CHUNK_SIZE - 1, total - 1)
                    val req = Request.Builder()
                        .url(url)
                        .header("Range", "bytes=$offset-$end")
                        .apply { if (userAgent.isNotBlank()) header("User-Agent", userAgent) }
                        .build()
                    InnertubeApi.okHttpClient.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) error("Chunk download failed: HTTP ${res.code}")
                        val bytes = res.body?.bytes() ?: error("Empty chunk")
                        raf.seek(offset)
                        raf.write(bytes)
                        offset += bytes.size
                        onProgress(offset, total)
                    }
                }
            }
        } else {
            // Single-stream fallback if server omits Content-Length
            val req = Request.Builder()
                .url(url)
                .apply { if (userAgent.isNotBlank()) header("User-Agent", userAgent) }
                .build()
            InnertubeApi.okHttpClient.newCall(req).execute().use { res ->
                if (!res.isSuccessful) error("Download failed: HTTP ${res.code}")
                val body = res.body ?: error("Empty stream")
                val expected = body.contentLength()
                body.byteStream().use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n <= 0) break
                            output.write(buffer, 0, n)
                            copied += n
                            if (expected > 0L) onProgress(copied, expected)
                        }
                    }
                }
            }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }
    }
}
