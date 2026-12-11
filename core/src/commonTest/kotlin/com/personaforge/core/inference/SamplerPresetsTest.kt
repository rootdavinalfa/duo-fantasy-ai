package com.personaforge.core.inference

import kotlin.test.Test
import kotlin.test.assertEquals

class SamplerPresetsTest {
    @Test
    fun presets_match_prd() {
        assertEquals(0.8f, SamplerPresets.byId("balanced").params.temperature)
        assertEquals(2, SamplerPresets.byId("creative").storyDcDelta)
        assertEquals(-1, SamplerPresets.byId("strict").storyDcDelta)
        assertEquals(12288, SamplerPresets.byId("creative").params.contextLength)
    }

    @Test
    fun gpu_layers_default_to_all() {
        assertEquals(-1, GenerationParams().gpuLayers)
    }
}
