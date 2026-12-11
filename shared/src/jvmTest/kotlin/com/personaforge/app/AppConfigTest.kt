package com.personaforge.app

import com.personaforge.core.AppConfig
import com.personaforge.core.Flavor
import kotlin.test.Test
import kotlin.test.assertEquals

class AppConfigTest {
    @Test
    fun desktop_flavor_is_direct() {
        assertEquals(Flavor.DIRECT, AppConfig(Flavor.DIRECT).flavor)
    }
}
