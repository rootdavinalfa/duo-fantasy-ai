package com.personaforge.app.billing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Entitlement(val pro: Boolean, val source: EntitlementSource)

enum class EntitlementSource { NONE, STORE, LICENSE }

enum class ProFeature {
    EXTRA_COMPANIONS,
    UNLIMITED_STORIES,
    FULL_HUD,
    CARD_IO,
    SUMMARIZER,
    LOREBOOKS,
    SAMPLER_TUNING,
    LONG_CONTEXT,
    LAN_OFFLOAD,
    REGENERATE,
    BRANCHING,
}

interface EntitlementProvider {
    val entitlement: StateFlow<Entitlement>
    suspend fun refresh()
}

class FreeEntitlements : EntitlementProvider {
    private val _entitlement = MutableStateFlow(Entitlement(pro = false, source = EntitlementSource.NONE))
    override val entitlement: StateFlow<Entitlement> = _entitlement

    override suspend fun refresh() = Unit
}
