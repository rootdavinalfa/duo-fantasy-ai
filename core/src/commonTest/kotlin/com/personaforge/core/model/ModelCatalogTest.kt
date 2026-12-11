package com.personaforge.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelCatalogTest {
    @Test
    fun catalog_covers_all_tiers_with_checksums() {
        assertEquals(3, ModelCatalog.all.size)
        assertTrue(ModelCatalog.all.all { it.sha256.length == 64 && it.sizeBytes > 1_000_000_000 })
        assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.LITE })
        assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.STANDARD })
        assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.PRO })
        assertTrue(ModelCatalog.all.none { it.directOnly })
    }
}
