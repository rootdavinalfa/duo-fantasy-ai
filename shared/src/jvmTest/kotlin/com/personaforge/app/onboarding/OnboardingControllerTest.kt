package com.personaforge.app.onboarding

import com.personaforge.app.testAppDirs
import com.personaforge.app.testModelManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    @Test
    fun imports_large_file_from_source_path_without_buffering() = runTest {
        val dirs = testAppDirs()
        val source = dirs.root / "external.gguf"
        FileSystem.SYSTEM.createDirectories(dirs.root)
        FileSystem.SYSTEM.write(source) {
            write(byteArrayOf(0x47, 0x47, 0x55, 0x46, 1, 2, 3, 4))
        }
        val controller = OnboardingController(
            totalRamGb = 8,
            manager = testModelManager(dirs),
            dirs = dirs,
            scope = this,
        )
        val result = controller.importModel("external.gguf", ByteArray(0), source.toString())
        assertTrue(result is ImportResult.Imported)
        assertTrue(FileSystem.SYSTEM.exists(dirs.models / "external.gguf"))
    }

    @Test
    fun importing_file_already_in_models_folder_keeps_it() = runTest {
        val dirs = testAppDirs()
        FileSystem.SYSTEM.createDirectories(dirs.models)
        val source = dirs.models / "in-place.gguf"
        val magic = byteArrayOf(0x47, 0x47, 0x55, 0x46, 1, 2, 3, 4)
        FileSystem.SYSTEM.write(source) { write(magic) }
        val controller = OnboardingController(
            totalRamGb = 8,
            manager = testModelManager(dirs),
            dirs = dirs,
            scope = this,
        )
        controller.importModel("in-place.gguf", ByteArray(0), source.toString())
        assertEquals(magic.toList(), FileSystem.SYSTEM.read(source) { readByteArray() }.toList())
    }

    private fun controller(scope: CoroutineScope) = OnboardingController(
        totalRamGb = 8,
        manager = testModelManager(),
        dirs = testAppDirs(),
        scope = scope,
    )
}
