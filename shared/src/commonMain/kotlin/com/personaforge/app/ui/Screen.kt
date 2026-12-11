package com.personaforge.app.ui

sealed interface Screen {
    data object Chronicle : Screen
    data object Setup : Screen
    data object Stories : Screen
    data object Character : Screen
    data object Companions : Screen
    data object Engine : Screen
}
