package com.personaforge.core.companion

import com.personaforge.core.chat.ReplyTone
import kotlin.test.Test
import kotlin.test.assertEquals

class CompanionDirectorTest {
    private val director = CompanionDirector()

    @Test
    fun intent_rules_match_the_prototype() {
        assertEquals(Intent.INTIMATE, director.intent("*Take his hand*"))
        assertEquals(Intent.GUARD, director.intent("*Draw your weapon*"))
        assertEquals(Intent.PROBE, director.intent("Tell me what you know."))
        assertEquals(Intent.AID, director.intent("*Help him up*"))
        assertEquals(Intent.NEUTRAL, director.intent("*Wait*"))
    }

    @Test
    fun tone_utility_prefers_guard_when_tense_and_open_when_bonded() {
        assertEquals(ReplyTone.GUARDED, director.tone(Bond(20, 20, 60), Intent.GUARD, null))
        assertEquals(ReplyTone.OPEN, director.tone(Bond(80, 60, 20), Intent.INTIMATE, null))
        assertEquals(ReplyTone.GUARDED, director.tone(Bond(50, 40, 50), Intent.NEUTRAL, ReplyTone.OPEN))
    }

    @Test
    fun tier_breaks_exactly_at_25_50_and_75() {
        assertEquals(BondTier.GUARDED, director.tier(Bond(24, 0, 0)))
        assertEquals(BondTier.FRIENDLY, director.tier(Bond(25, 0, 0)))
        assertEquals(BondTier.FLIRTATIOUS, director.tier(Bond(50, 0, 0)))
        assertEquals(BondTier.DEVOTED, director.tier(Bond(75, 0, 0)))
    }
}
