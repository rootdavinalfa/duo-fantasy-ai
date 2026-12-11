package com.personaforge.core.companion

import kotlinx.serialization.Serializable

@Serializable
enum class Pronouns { HE_HIM, SHE_HER, THEY_THEM }

@Serializable
enum class ContentRating { SFW, MATURE }

@Serializable
data class Bond(val affection: Int, val trust: Int, val tension: Int)

@Serializable
enum class BondTier { GUARDED, FRIENDLY, FLIRTATIOUS, DEVOTED }

@Serializable
data class CompanionVoice(
    val welcome: String,
    val guarded: String,
    val open: String,
)

@Serializable
data class CompanionCard(
    val id: String,
    val name: String,
    val pronouns: Pronouns,
    val archetype: String,
    val sigil: String,
    val custom: Boolean,
    val avatarPath: String?,
    val scenario: String,
    val location: String,
    val outfit: String,
    val mood: String,
    val voice: CompanionVoice,
    val exampleDialogue: String,
    val startingBond: Bond,
    val rating: ContentRating,
    val lorebookId: String? = null,
)
