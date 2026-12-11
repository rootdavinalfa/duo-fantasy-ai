package com.personaforge.core

import com.personaforge.core.companion.CompanionCard

enum class Flavor { PLAYSTORE, DIRECT }

data class AppConfig(
    val flavor: Flavor,
    val extraCompanions: List<CompanionCard> = emptyList(),
)
