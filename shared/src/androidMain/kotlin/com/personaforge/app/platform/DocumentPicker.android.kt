package com.personaforge.app.platform

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CompletableDeferred

@Composable
actual fun rememberDocumentPicker(): DocumentPicker {
    val context = LocalContext.current
    val picker = remember { AndroidDocumentPicker(context.contentResolver) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        picker.onResult(uri)
    }
    picker.launcher = launcher
    return picker
}

private class AndroidDocumentPicker(
    private val resolver: android.content.ContentResolver,
) : DocumentPicker {
    var launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>? = null
    private var pending: CompletableDeferred<PickedFile?>? = null

    override suspend fun pick(): PickedFile? {
        val deferred = CompletableDeferred<PickedFile?>()
        pending = deferred
        launcher?.launch(arrayOf("application/octet-stream", "*/*"))
        return deferred.await()
    }

    fun onResult(uri: Uri?) {
        val deferred = pending
        pending = null
        if (uri == null) {
            deferred?.complete(null)
            return
        }
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: "model.gguf"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
        deferred?.complete(PickedFile(name, bytes))
    }
}
