package com.personaforge.app.chronicle

import com.personaforge.core.chat.ReplyTone
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionDirector

/** Used when no model is loaded, so a campaign is still playable offline. */
class CannedReplySource(private val director: CompanionDirector = CompanionDirector()) {
    fun reply(card: CompanionCard, tone: ReplyTone): String = director.anchor(card, tone)
}
