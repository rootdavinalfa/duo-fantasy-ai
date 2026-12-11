package com.personaforge.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.personaforge.app.App
import com.personaforge.app.platform.PlatformContext
import com.personaforge.core.AppConfig
import com.personaforge.core.Flavor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        val flavor = if (BuildConfig.FLAVOR == "direct") Flavor.DIRECT else Flavor.PLAYSTORE
        setContent {
            App(AppConfig(flavor), PlatformContext(this))
        }
    }
}
