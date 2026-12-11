package com.personaforge.core.companion

import com.personaforge.core.chat.ReplyTone

enum class Intent { INTIMATE, GUARD, AID, PROBE, NEUTRAL }

/** Prototype `app.js:190-236`: tier FSM plus two-candidate tone utility. */
class CompanionDirector {
    private val intentRules = listOf(
        Intent.INTIMATE to Regex("""\b(hand|close|touch|stay|together|dance|arm|kiss|hold|lean|warm)\b""", RegexOption.IGNORE_CASE),
        Intent.GUARD to Regex(
            """\b(draw|weapon|blade|scan|watch|listen|threat|leave|run|hide|suspicious|study|inspect|search)\b""",
            RegexOption.IGNORE_CASE,
        ),
        Intent.AID to Regex("""\b(help|heal|open|tend|protect|save|give|share|follow|take)\b""", RegexOption.IGNORE_CASE),
        Intent.PROBE to Regex("""\b(ask|why|what|who|where|how|tell|know|wonder)\b|\?""", RegexOption.IGNORE_CASE),
    )

    fun tier(bond: Bond): BondTier = when {
        bond.affection >= 75 -> BondTier.DEVOTED
        bond.affection >= 50 -> BondTier.FLIRTATIOUS
        bond.affection >= 25 -> BondTier.FRIENDLY
        else -> BondTier.GUARDED
    }

    fun intent(text: String): Intent =
        intentRules.firstOrNull { it.second.containsMatchIn(text) }?.first ?: Intent.NEUTRAL

    fun delta(intent: Intent, bond: Bond): Bond = when (intent) {
        Intent.INTIMATE ->
            if (tier(bond).ordinal >= BondTier.FLIRTATIOUS.ordinal) Bond(1, 0, 0) else Bond(0, 0, 1)
        Intent.AID -> Bond(0, 1, -1)
        Intent.GUARD -> Bond(0, 0, 1)
        Intent.PROBE -> Bond(0, 1, 0)
        Intent.NEUTRAL -> Bond(0, 0, 0)
    }

    fun tone(bond: Bond, intent: Intent, last: ReplyTone?): ReplyTone {
        val tier = tier(bond)
        return if (score(open = false, tier, bond, intent, last) >= score(open = true, tier, bond, intent, last)) {
            ReplyTone.GUARDED
        } else {
            ReplyTone.OPEN
        }
    }

    fun anchor(card: CompanionCard, tone: ReplyTone): String = when (tone) {
        ReplyTone.GUARDED -> card.voice.guarded
        ReplyTone.OPEN -> card.voice.open
    }

    private fun score(open: Boolean, tier: BondTier, bond: Bond, intent: Intent, last: ReplyTone?): Double {
        var score = if (open) tier.ordinal * 1.2 else (BondTier.entries.size - 1 - tier.ordinal) * 1.2
        score += if (open) bond.affection / 60.0 else bond.tension / 60.0
        score += if (open) {
            if (bond.trust > 40) 1.0 else 0.0
        } else {
            if (bond.trust < 40) 1.0 else 0.0
        }
        score += when (intent) {
            Intent.INTIMATE -> if (open) 2.5 else -1.0
            Intent.GUARD -> if (open) -1.5 else 2.5
            Intent.AID -> if (open) 2.0 else 0.0
            Intent.PROBE -> if (open) {
                if (bond.trust > 40) 1.5 else 0.5
            } else {
                0.5
            }
            Intent.NEUTRAL -> 0.0
        }
        if ((if (open) ReplyTone.OPEN else ReplyTone.GUARDED) == last) score -= 1.6
        return score
    }
}
