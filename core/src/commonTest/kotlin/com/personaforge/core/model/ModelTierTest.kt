package com.personaforge.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ModelTierTest {
    @Test
    fun tier_boundaries() {
        assertEquals(ModelTier.LITE, recommendTier(5))
        assertEquals(ModelTier.LITE, recommendTier(4))
        assertEquals(ModelTier.STANDARD, recommendTier(6))
        assertEquals(ModelTier.STANDARD, recommendTier(9))
        assertEquals(ModelTier.STANDARD, recommendTier(11))
        assertEquals(ModelTier.PRO, recommendTier(12))
        assertEquals(ModelTier.PRO, recommendTier(16))
    }
}
