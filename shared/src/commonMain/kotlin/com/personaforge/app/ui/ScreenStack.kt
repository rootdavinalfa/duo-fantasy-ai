package com.personaforge.app.ui

import androidx.compose.runtime.mutableStateListOf

/** Chronicle is the hub; popping at the hub is a no-op. */
class ScreenStack {
    private val stack = mutableStateListOf<Screen>(Screen.Chronicle)

    val current: Screen get() = stack.last()

    fun push(screen: Screen) {
        if (stack.last() != screen) stack.add(screen)
    }

    fun pop(): Screen {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        return current
    }

    fun reset() {
        stack.clear()
        stack.add(Screen.Chronicle)
    }
}
