package com.personaforge.app.engine

import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

class RealEngineSmokeTest {
    @Test
    fun streams_from_real_gguf_on_desktop() = runBlocking {
        val modelPath = System.getenv("PERSONAFORGE_GGUF")
        if (modelPath == null) return@runBlocking
        val engine = LlamatikEngine()
        val params = GenerationParams(
            temperature = 0.2f,
            contextLength = 2048,
            maxTokens = 64,
            gpuLayers = -1,
        )
        val load = withTimeout(180_000) { engine.load(modelPath, params) }
        assertTrue(load is LoadResult.Ok, "load failed: $load")

        var firstTokenMs = -1L
        var tokens = 0
        val start = System.nanoTime()
        val text = StringBuilder()
        withTimeout(300_000) {
            engine.generate(
                PromptPayload(
                    system = "You are a helpful assistant.",
                    context = "",
                    user = "Write three short sentences about a rainy city.",
                ),
                params,
            ).collect { event ->
                when (event) {
                    is GenerationEvent.Delta -> {
                        if (firstTokenMs < 0) {
                            firstTokenMs = (System.nanoTime() - start) / 1_000_000
                        }
                        text.append(event.text)
                    }
                    is GenerationEvent.Done -> tokens = event.tokens
                    is GenerationEvent.Failed -> fail("generation failed: ${event.message}")
                }
            }
        }
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        val tokPerSecond = if (elapsedMs > 0) tokens * 1000.0 / elapsedMs else 0.0
        println(
            "SMOKE model=${modelPath.substringAfterLast('/')} gpuLayers=-1 " +
                "ttft_ms=$firstTokenMs tokens=$tokens elapsed_ms=$elapsedMs tok_s=${"%.1f".format(tokPerSecond)} " +
                "text=${text.toString().replace('\n', ' ')}",
        )
        assertTrue(text.isNotEmpty(), "no tokens streamed")
        engine.unload()
    }
}
