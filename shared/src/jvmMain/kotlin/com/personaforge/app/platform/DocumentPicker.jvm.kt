package com.personaforge.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.swing.JFileChooser

@Composable
actual fun rememberDocumentPicker(): DocumentPicker = remember { JvmDocumentPicker() }

private class JvmDocumentPicker : DocumentPicker {
    override suspend fun pick(): PickedFile? = withContext(Dispatchers.IO) {
        val chooser = JFileChooser()
        val approved = chooser.showOpenDialog(null)
        val file = chooser.selectedFile
        if (approved != JFileChooser.APPROVE_OPTION || file == null) {
            null
        } else {
            PickedFile(file.name, ByteArray(0), file.absolutePath)
        }
    }
}
