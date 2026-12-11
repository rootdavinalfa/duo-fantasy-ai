package com.personaforge.core.story

fun interface Dice {
    fun d20(seed: String): Int
}

/** Prototype `app.js:335-349`: FNV-1a hash, xorshift mixer, d20. */
class SeededDice : Dice {
    override fun d20(seed: String): Int {
        var t = hash(seed)
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return (((t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0) * 20).toInt() + 1
    }

    private fun hash(value: String): Int {
        var hash = 2166136261u
        for (character in value) {
            hash = hash xor character.code.toUInt()
            hash *= 16777619u
        }
        return hash.toInt()
    }
}
