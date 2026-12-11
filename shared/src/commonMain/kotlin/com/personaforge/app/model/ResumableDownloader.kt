package com.personaforge.app.model

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okio.FileSystem
import okio.HashingSink
import okio.Path
import okio.blackholeSink
import okio.buffer
import com.personaforge.core.model.ModelSpec

sealed class DownloadException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class ChecksumMismatch(val expected: String, val actual: String) :
        DownloadException("Checksum mismatch: expected $expected, got $actual")

    class HttpStatus(val status: Int) : DownloadException("HTTP $status")

    class NoSpace(val required: Long, val available: Long) :
        DownloadException("Not enough space: need $required bytes, have $available")
}

class ResumableDownloader(
    private val client: HttpClient,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    suspend fun download(
        spec: ModelSpec,
        targetDir: Path,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): Result<Path> {
        val part = targetDir / "${spec.fileName}.part"
        val finalPath = targetDir / spec.fileName
        return try {
            fileSystem.createDirectories(targetDir)
            var start = fileSystem.metadataOrNull(part)?.size ?: 0L
            val response = client.get(spec.url) {
                if (start > 0) header(HttpHeaders.Range, "bytes=$start-")
            }
            if (response.status != HttpStatusCode.OK && response.status != HttpStatusCode.PartialContent) {
                return Result.failure(DownloadException.HttpStatus(response.status.value))
            }
            if (response.status == HttpStatusCode.OK) start = 0

            val total = start + (response.contentLength() ?: (spec.sizeBytes - start).coerceAtLeast(0))
            val channel = response.bodyAsChannel()
            val sink = if (start > 0) fileSystem.appendingSink(part) else fileSystem.sink(part)
            sink.buffer().use { buffered ->
                val bytes = ByteArray(64 * 1024)
                var downloaded = start
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = channel.readAvailable(bytes, 0, bytes.size)
                    if (read == -1) break
                    if (read == 0) continue
                    buffered.write(bytes, 0, read)
                    downloaded += read
                    onProgress(downloaded, total)
                }
            }

            val actual = sha256(part)
            if (!actual.equals(spec.sha256, ignoreCase = true)) {
                fileSystem.delete(part)
                return Result.failure(DownloadException.ChecksumMismatch(spec.sha256, actual))
            }
            fileSystem.atomicMove(part, finalPath)
            onProgress(total, total)
            Result.success(finalPath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sha256(path: Path): String {
        val hashingSink = HashingSink.sha256(blackholeSink())
        fileSystem.source(path).buffer().use { it.readAll(hashingSink) }
        hashingSink.close()
        return hashingSink.hash.hex()
    }
}
