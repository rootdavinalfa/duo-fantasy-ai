package com.personaforge.core.character

object Items {
    private val heals: Map<String, Int> = mapOf(
        "potion" to 7,
        "rations" to 3,
        "poultice" to 5,
        "holy_water" to 4,
        "blessed_water" to 6,
    )

    fun heal(id: String): Int = heals[id] ?: 0

    fun isConsumable(id: String): Boolean = heals.containsKey(id)
}
