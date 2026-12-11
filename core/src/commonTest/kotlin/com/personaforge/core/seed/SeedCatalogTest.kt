package com.personaforge.core.seed

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SeedCatalogTest {
    @Test
    fun seed_has_six_of_everything_and_valid_links() {
        assertEquals(6, SeedCatalog.companions.size)
        assertEquals(6, SeedCatalog.templates.size)
        assertEquals(6, SeedCatalog.packs.size)
        SeedCatalog.templates.forEach { template ->
            assertNotNull(SeedCatalog.companion(template.companionId))
            val pack = assertNotNull(SeedCatalog.pack(template.setting))
            assertEquals(3, pack.quests.size)
            assertTrue(pack.quests.all { it.keyItem.name.isNotBlank() })
        }
    }
}
