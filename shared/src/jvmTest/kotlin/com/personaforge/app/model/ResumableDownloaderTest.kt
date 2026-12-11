package com.personaforge.app.model

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import com.personaforge.core.model.ModelSpec
import com.personaforge.core.model.ModelTier
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResumableDownloaderTest {
    @Test
    fun resumes_from_partial_file_with_range() = runBlocking {
        val dir = tempDir()
        val part = dir / "model.gguf.part"
        FileSystem.SYSTEM.write(part) { write("abcd".encodeToByteArray()) }
        var sawRange: String? = null
        val engine = MockEngine { request ->
            sawRange = request.headers[HttpHeaders.Range]
            respond(
                content = ByteReadChannel("efgh".encodeToByteArray()),
                status = HttpStatusCode.PartialContent,
                headers = headersOf(HttpHeaders.ContentLength, "4"),
            )
        }
        val result = downloader(engine).download(spec(bytes = "abcdefgh"), dir) { _, _ -> }
        assertEquals("bytes=4-", sawRange)
        assertTrue(result.isSuccess)
        assertEquals("abcdefgh", FileSystem.SYSTEM.read(dir / "model.gguf") { readUtf8() })
    }

    @Test
    fun rejects_bad_checksum_and_keeps_no_final_file() = runBlocking {
        val dir = tempDir()
        val engine = MockEngine {
            respond(
                content = ByteReadChannel("abcdefgh".encodeToByteArray()),
                headers = headersOf(HttpHeaders.ContentLength, "8"),
            )
        }
        val result = downloader(engine)
            .download(spec(bytes = "abcdefgh", sha = "00".repeat(32)), dir) { _, _ -> }
        assertTrue(result.isFailure)
        assertFalse(FileSystem.SYSTEM.exists(dir / "model.gguf"))
    }

    @Test
    fun cancellation_leaves_part_for_resume() = runBlocking {
        val dir = tempDir()
        val engine = MockEngine {
            respond(
                content = ByteReadChannel("abcdefgh".encodeToByteArray()),
                headers = headersOf(HttpHeaders.ContentLength, "8"),
            )
        }
        assertFailsWith<CancellationException> {
            downloader(engine).download(spec(bytes = "abcdefgh"), dir) { _, _ ->
                throw CancellationException("cancelled")
            }
        }
        assertFalse(FileSystem.SYSTEM.exists(dir / "model.gguf"))
        assertTrue(FileSystem.SYSTEM.exists(dir / "model.gguf.part"))
    }

    private fun tempDir(): Path = Files.createTempDirectory("personaforge-dl").toOkioPath()

    private fun downloader(engine: MockEngine): ResumableDownloader =
        ResumableDownloader(HttpClient(engine), FileSystem.SYSTEM)

    private fun spec(bytes: String, sha: String = sha256(bytes)) = ModelSpec(
        id = "test-model",
        name = "Test Model",
        tier = ModelTier.LITE,
        fileName = "model.gguf",
        url = "https://example.test/model.gguf",
        sha256 = sha,
        sizeBytes = bytes.encodeToByteArray().size.toLong(),
        params = "test",
        quant = "Q4_K_M",
        contextLimit = 2048,
        licenseName = "Apache-2.0",
        licenseUrl = "https://example.test/LICENSE",
    )

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }
}
