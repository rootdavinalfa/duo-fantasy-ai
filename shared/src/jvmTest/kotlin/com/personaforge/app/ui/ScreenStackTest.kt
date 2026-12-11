package com.personaforge.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class ScreenStackTest {
    @Test
    fun back_from_pushed_screen_returns_to_chronicle_hub() {
        val stack = ScreenStack()
        stack.push(Screen.Stories)
        assertEquals(Screen.Chronicle, stack.pop())
        assertEquals(Screen.Chronicle, stack.pop()) // hub stays
    }
}
