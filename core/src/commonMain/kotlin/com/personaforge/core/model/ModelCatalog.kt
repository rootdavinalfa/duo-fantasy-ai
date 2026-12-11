package com.personaforge.core.model

object ModelCatalog {
    val all: List<ModelSpec> = listOf(
        ModelSpec(
            id = "qwen25-3b-q4",
            name = "Qwen2.5 3B Instruct",
            tier = ModelTier.LITE,
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            url = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
            sha256 = "626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d",
            sizeBytes = 2_104_932_768,
            params = "3B",
            quant = "Q4_K_M",
            contextLimit = 32_768,
            licenseName = "Apache-2.0",
            licenseUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/blob/main/LICENSE",
        ),
        ModelSpec(
            id = "mistral-7b-q4",
            name = "Mistral 7B Instruct v0.3",
            tier = ModelTier.STANDARD,
            fileName = "Mistral-7B-Instruct-v0.3-Q4_K_M.gguf",
            url = "https://huggingface.co/bartowski/Mistral-7B-Instruct-v0.3-GGUF/resolve/main/Mistral-7B-Instruct-v0.3-Q4_K_M.gguf",
            sha256 = "1270d22c0fbb3d092fb725d4d96c457b7b687a5f5a715abe1e818da303e562b6",
            sizeBytes = 4_372_812_000,
            params = "7B",
            quant = "Q4_K_M",
            contextLimit = 32_768,
            licenseName = "Apache-2.0",
            licenseUrl = "https://huggingface.co/bartowski/Mistral-7B-Instruct-v0.3-GGUF/blob/main/LICENSE",
        ),
        ModelSpec(
            id = "mistral-nemo-12b-q4",
            name = "Mistral Nemo 12B Instruct",
            tier = ModelTier.PRO,
            fileName = "Mistral-Nemo-Instruct-2407-Q4_K_M.gguf",
            url = "https://huggingface.co/bartowski/Mistral-Nemo-Instruct-2407-GGUF/resolve/main/Mistral-Nemo-Instruct-2407-Q4_K_M.gguf",
            sha256 = "7c1a10d202d8788dbe5628dc962254d10654c853cae6aaeca0618f05490d4a46",
            sizeBytes = 7_477_208_192,
            params = "12B",
            quant = "Q4_K_M",
            contextLimit = 128_000,
            licenseName = "Apache-2.0",
            licenseUrl = "https://huggingface.co/bartowski/Mistral-Nemo-Instruct-2407-GGUF/blob/main/LICENSE",
        ),
    )

    fun forTier(tier: ModelTier): List<ModelSpec> = all.filter { it.tier == tier }

    fun byId(id: String): ModelSpec? = all.firstOrNull { it.id == id }
}
