package com.personaforge.app.onboarding

import com.personaforge.app.testAppDirs
import com.personaforge.app.testModelManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingControllerTest {
    @Test
    fun skips_to_chat_without_a_model() = runTest {
        val controller = controller(this)
        controller.skip()
        assertEquals(OnboardingStep.CHAT, controller.state.value.step)
    }

    @Test
    fun rejects_non_gguf_import() = runTest {
        val controller = controller(this)
        assertEquals(
            ImportResult.NotGguf,
            controller.importModel("notes.txt", "hello".encodeToByteArray()),
        )
    }

    private fun controller(scope: CoroutineScope) = OnboardingController(
        totalRamGb = 8,
        manager = testModelManager(),
        dirs = testAppDirs(),
        scope = scope,
    )
}
