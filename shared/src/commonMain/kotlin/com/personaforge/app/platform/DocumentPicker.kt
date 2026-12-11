package com.personaforge.app.platform

import androidx.compose.runtime.Composable

data class PickedFile(val name: String, val bytes: ByteArray, val sourcePath: String? = null)

interface DocumentPicker {
    suspend fun pick(): PickedFile?
}

@Composable
expect fun rememberDocumentPicker(): DocumentPicker
