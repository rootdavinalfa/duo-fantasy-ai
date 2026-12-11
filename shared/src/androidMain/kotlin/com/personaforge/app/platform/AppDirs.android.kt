package com.personaforge.app.platform

import android.content.Context
import okio.Path.Companion.toOkioPath

fun androidAppDirs(context: Context): AppDirs {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    return appDirsAt(base.toOkioPath())
}
