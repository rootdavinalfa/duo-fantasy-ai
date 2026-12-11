package com.personaforge.app.setup

import com.personaforge.app.InMemoryGameStore
import com.personaforge.core.setup.SetupStep
import com.personaforge.core.setup.SetupWizard
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SetupControllerTest {
    @Test
    fun start_saves_sheet_companion_and_active_story() = runTest {
        val store = InMemoryGameStore()
        val wizard = SetupWizard()
        val controller = SetupController(store, wizard, idFactory = { "s1" })
        wizard.chooseTemplate("gilded-archive")
        wizard.next()
        wizard.next()
        wizard.next()

        assertEquals(SetupStartResult.Started("s1"), controller.start())
        assertNotNull(store.character)
        assertEquals("s1", store.stories["s1"]?.state?.id)
        assertEquals("lyra", store.stories["s1"]?.state?.companionId)
        assertEquals("s1", store.setting("active.story"))
        assertNotNull(store.companions["lyra"])
        assertEquals(SetupStep.STORY, wizard.state.step)
    }
}
