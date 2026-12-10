/* PersonaForge sample data. All figures are sample values for the preset scenes. */

const BOND_TIERS = [
  { min: 0, name: "Guarded" },
  { min: 25, name: "Friendly" },
  { min: 50, name: "Flirtatious" },
  { min: 75, name: "Devoted" },
];

const PRESETS = [
  {
    id: "balanced",
    name: "Balanced",
    blurb: "Steady prose for long campaigns.",
    values: { temperature: 0.8, minP: 0.05, topP: 0.95, repeat: 1.1, context: 8192 },
    story: { dc: 0, damage: 0, reward: 0, flavor: "The room holds its breath." },
  },
  {
    id: "creative",
    name: "Creative RP",
    blurb: "Looser phrasing, stronger voice, more surprise.",
    values: { temperature: 1.05, minP: 0.02, topP: 0.98, repeat: 1.05, context: 12288 },
    story: { dc: 2, damage: 2, reward: 2, flavor: "The shadows lean closer." },
  },
  {
    id: "strict",
    name: "Strict Coherence",
    blurb: "Tighter to the card. Fewer invented details.",
    values: { temperature: 0.55, minP: 0.1, topP: 0.9, repeat: 1.18, context: 4096 },
    story: { dc: -1, damage: -1, reward: -1, flavor: "The room gives nothing away." },
  },
];

const CONTEXT_OPTIONS = [2048, 4096, 8192, 12288, 16384];

const MODEL = {
  name: "Mistral 7B Instruct",
  quant: "Q4_K_M",
  size: "4.4 GB",
  backend: "Metal",
  tier: "Standard tier",
  status: "Ready",
};

const COMPANIONS = [
  {
    id: "aldric",
    name: "Ser Aldric Vane",
    pronouns: "he/him",
    archetype: "Oathbound knight",
    sigil: "sword",
    chapter: "Chapter I · The Siege of Ashen Keep",
    scenario:
      "The west wall has held for nine days. At dawn the siege breaks one way or another, and he has stopped pretending he will survive it.",
    location: "Ashen Keep, west wall",
    outfit: "Soiled plate, grey tabard",
    mood: "Duty-bound",
    affection: 34,
    trust: 41,
    tension: 22,
    inventory: ["Notched longsword", "Signet ring", "Field rations"],
    quest: "Hold the wall until dawn",
    story:
      "The siege has lasted nine days. You stayed when the levies fled, and he has not yet decided whether that makes you brave or foolish.",
    quick: ["*Take his hand*", "*Ask about the siege*", "*Study the treeline*"],
    delta: { affection: 1, trust: 1, tension: -1 },
    turns: [
      {
        who: "them",
        turn: 9,
        text: '*The knight does not turn from the parapet. Rain beads on his pauldrons and runs into the cracked stone at his feet.* "The west wall holds until dawn. After that, I make no promises, not to the keep, and not to you." *He glances back at last, and something in his expression softens by a degree.* "Why did you stay?"',
      },
      {
        who: "you",
        turn: 10,
        text: '*I step out of the stairwell and set the lantern down between us.* "Because someone has to keep the watch with you. Even knights need a second pair of eyes."',
      },
      {
        who: "them",
        turn: 11,
        text: '*A tired breath escapes him, almost a laugh.* "A second pair of eyes, and a stubborn streak wide enough to bridge the river." *He shifts aside, making room at the battlement.* "Then watch with me. But if the horns sound, you go down the stair and do not look back."',
      },
      {
        who: "you",
        turn: 12,
        text: '*I lean against the cold stone beside him and watch the dark treeline.* "If the horns sound, I will go down the stair. But not before you do."',
      },
      {
        who: "them",
        turn: 13,
        text: '*He studies you for a long moment, then unfastens his cloak and lays it over your shoulders.* "Then we are both fools, and the wall will have to make do." *The rain softens. Somewhere beyond the treeline, a horn does not sound.*',
      },
    ],
    replyTones: ["guarded", "open"],
    replies: [
      '*He considers this, rain running from the brim of his helm.* "You speak like someone who has never watched a wall fall. I hope it stays that way." *He shifts his grip on the sword.* "Stay close when the horns sound."',
      '*A faint smile breaks through the weariness.* "Nine days of siege, and you still find new ways to surprise me." *He looks back at the treeline.* "Do not let the others hear you say that. They will expect me to be kind."',
    ],
  },
  {
    id: "lyra",
    name: "Lyra Duskmere",
    pronouns: "she/her",
    archetype: "Arcane thief",
    sigil: "key",
    chapter: "Chapter I · The Gilded Archive",
    scenario:
      "The lower vault is sealed with starlight and older promises. She has the ledger, the moonstone and no intention of leaving empty-handed.",
    location: "The Gilded Archive, lower vault",
    outfit: "Midnight leathers",
    mood: "Teasing",
    affection: 62,
    trust: 38,
    tension: 44,
    inventory: ["Moonstone", "Stolen ledger", "Lockpicks"],
    quest: "Crack the astral seal",
    story:
      "You broke into the Archive together for the ledger. She has not told you who hired her, and you have not asked twice.",
    quick: ["*Ask what happens if it fails*", "*Take the ledger*", "*Listen for footsteps*"],
    delta: { affection: 1, trust: 0, tension: 1 },
    turns: [
      {
        who: "them",
        turn: 6,
        text: '*Lyra rolls the moonstone across her knuckles and catches it without looking.* "The seal answers to starlight, not lockpicks. Which is a shame, because I am very good with lockpicks." *She nods at the pale seam in the vault door.* "You are the one who reads old script. Tell me what it wants."',
      },
      {
        who: "you",
        turn: 7,
        text: '*I hold the lantern close to the door and trace the worn letters with one finger.* "It wants a name. Not ours. The archivist\'s."',
      },
      {
        who: "them",
        turn: 8,
        text: '*Her smile sharpens.* "Then we give it one." *She pulls a stolen ledger from inside her coat and flips to the flyleaf, where a name is written in faded ink.* "Edric Vale. Let us hope the dead do not mind being borrowed." *The moonstone in her hand begins to glow.*',
      },
      {
        who: "you",
        turn: 9,
        text: '*I take the ledger from her hands and turn it toward the glow.* "Edric Vale. Let us hope he was a forgiving man."',
      },
      {
        who: "them",
        turn: 10,
        text: '*The vault door drinks the moonlight and the letters rearrange themselves into a single word: VALE. Lyra exhales, half laugh, half prayer.* "Well. The dead are feeling generous." *She steps back and gestures you through first.* "After you, scholar."',
      },
    ],
    replyTones: ["guarded", "open"],
    replies: [
      '*She taps the vault door with one knuckle, listening.* "Careful. The seal has a temper, and I would hate to explain your ashes to the guild." *Her grin returns.* "But I do like the way you think."',
      '*Lyra leans against the vault wall and watches you work.* "You know, most people flinch when the stone starts glowing. You look like you are pricing it." *She flips the ledger open.* "Keep that up and I might tell you who hired me."',
    ],
  },
  {
    id: "orin",
    name: "Brother Orin",
    pronouns: "he/him",
    archetype: "Wandering cleric",
    sigil: "sun",
    chapter: "Chapter I · The Blight at Ashmoor",
    scenario:
      "Seven villagers lie fevered in the chapel. He has run out of tonics, and you have just walked in carrying a relic the Church buried for a reason.",
    location: "Ashmoor village chapel",
    outfit: "Mud-stained robes",
    mood: "Weary",
    affection: 28,
    trust: 55,
    tension: 12,
    inventory: ["Reliquary", "Fever tonic", "Prayer beads"],
    quest: "Find the source of the blight",
    story:
      "The blight came down the river three weeks ago. He has buried nine people and saved four, and he is counting your arrival as either grace or another burial.",
    quick: ["*Ask about the blight*", "*Open the reliquary*", "*Help tend the sick*"],
    delta: { affection: 1, trust: 1, tension: -1 },
    turns: [
      {
        who: "them",
        turn: 4,
        text: '*Brother Orin wrings out a cloth and lays it across the fevered man\'s brow. The chapel smells of tallow, wet wool, and something sweeter underneath.* "You carry the reliquary," *he says without looking up.* "I can feel it from here. If it is what I think it is, it could save this village, or finish what the blight began."',
      },
      {
        who: "you",
        turn: 5,
        text: '*I set the reliquary on the altar but keep my hand on its lid.* "Tell me which it is before I open it."',
      },
      {
        who: "them",
        turn: 6,
        text: '*He finally meets your eyes. His are red-rimmed, but steady.* "I cannot. Not without the abbot\'s seal, and the abbot has been dead three winters." *He nods at the row of pallets.* "But I know what happens if we do nothing. So I am asking anyway. Will you open it?"',
      },
      {
        who: "you",
        turn: 7,
        text: '*I break the seal on the reliquary, slowly, and keep my eyes on his.* "Then we find out together."',
      },
      {
        who: "them",
        turn: 8,
        text: '*The lid gives with a sound like a held breath. Light spills out, warm as a hearth, and the fevered man on the nearest pallet stirs.* Brother Orin does not look at the relic. He looks at you. "If this goes wrong, I will take the blame. If it goes right, you take the credit. Agreed?"',
      },
    ],
    replyTones: ["guarded", "open"],
    replies: [
      '*He bows his head, lips moving through a prayer you do not know.* "The blight does not take the wicked first. It takes whoever is closest." *He lifts the cloth from the fevered man\'s brow.* "If your relic can help, now is the hour for it."',
      '*Brother Orin studies you for a long moment.* "You ask better questions than the abbot did. That is not the compliment it sounds like." *He hands you a clay cup of bitter tea.* "Drink. The night will be long, and the dead do not wait for the living to finish their arguments."',
    ],
  },
  {
    id: "sable",
    name: "Sable Vex",
    pronouns: "she/her",
    archetype: "Shadow assassin",
    sigil: "dagger",
    chapter: "Chapter I · A Toast at Midnight",
    scenario:
      "The duke's masquerade is loud enough to hide a murder. She has the poison; you have the invitation and the face the guards will remember.",
    location: "Duke's masquerade, east balcony",
    outfit: "Mourning silk",
    mood: "Cold",
    affection: 19,
    trust: 24,
    tension: 58,
    inventory: ["Vial of nightshade", "Forged invitation", "Garrote wire"],
    quest: "Deliver the vial unseen",
    story:
      "The contract came three days ago, unsigned. She has killed for less, but she has never needed a partner, and she has not decided whether you are one.",
    quick: ["*Ask why she wants him dead*", "*Take the vial*", "*Scan the ballroom*"],
    delta: { affection: 0, trust: 1, tension: 1 },
    turns: [
      {
        who: "them",
        turn: 12,
        text: '*Sable keeps her back to the ballroom and her eyes on the garden below. The vial turns between her fingers, catching the chandelier light.* "The duke will toast at midnight. The cup passes within three paces of this balcony." *She holds the vial out to you, voice flat.* "I can get it into the wine. What I cannot do is smile at him while I do it. That is what you are for."',
      },
      {
        who: "you",
        turn: 13,
        text: '*I take the vial and tuck it into my glove.* "And after?"',
      },
      {
        who: "them",
        turn: 14,
        text: '*"After, we are both murderers and the city will want our heads." *She adjusts your collar with a touch that is almost clinical.* "Unless you would rather talk him out of his war. I hear you are persuasive." *Her eyes flick past you toward the ballroom doors.* "Choose quickly. The musicians are tuning."',
      },
      {
        who: "you",
        turn: 15,
        text: '*I tuck the vial into my glove and offer her my arm.* "Then let us give the duke a toast he will remember."',
      },
      {
        who: "them",
        turn: 16,
        text: '*She takes your arm, and for one unguarded second her grip is almost warm.* "Remember: smile at the duke, not at me. He is the one who needs to believe us." *The doors open onto the ballroom. The music swallows you both.*',
      },
    ],
    replyTones: ["guarded", "open"],
    replies: [
      '*She does not look at you. Below, the string quartet begins a waltz.* "Sentiment is a door left open. I have spent my life closing them." *The vial clicks against the balustrade.* "Do not give me a reason to open one now."',
      '*Sable\'s mouth curves, but her eyes stay on the ballroom.* "You are either very brave or very new to this." *She takes the vial back and turns it toward the light.* "The duke will be dead by midnight either way. The question is whether you will be standing beside me when he falls."',
    ],
  },
  {
    id: "fen",
    name: "Fen Alder",
    pronouns: "they/them",
    archetype: "Feral ranger",
    sigil: "leaf",
    chapter: "Chapter I · The Hollowwood Crossing",
    scenario:
      "The Hollowwood is hungry, the shrine is on the far bank, and Fen is the only reason you are still alive. Something has been following since noon.",
    location: "Hollowwood, root bridge",
    outfit: "Moss-green cloak",
    mood: "Wary",
    affection: 45,
    trust: 60,
    tension: 31,
    inventory: ["Yew bow", "Silver arrow", "Herb pouch"],
    quest: "Reach the Sunken Shrine",
    story:
      "Fen has guided you since the river crossing. Something under the roots has been following you both since noon, and they have not said so aloud.",
    quick: ["*Ask what eats people here*", "*Follow Fen's steps*", "*Draw your weapon*"],
    delta: { affection: 1, trust: 1, tension: -1 },
    turns: [
      {
        who: "them",
        turn: 8,
        text: '*Fen crouches at the edge of the root bridge, one hand pressed flat to the bark.* "They are moving under us. Three. No, four." *They rise slowly, bow still lowered.* "The shrine is on the far bank. If we run, the wood remembers. If we walk, it may let us pass." *Their eyes flick to you.* "Your choice. I have already been eaten once this week; I would rather not repeat it."',
      },
      {
        who: "you",
        turn: 9,
        text: '*I keep my voice low and my hands where they can see them.* "We walk. But you go first. You know the path."',
      },
      {
        who: "them",
        turn: 10,
        text: '*"A trusting sort. Rare." *Fen steps onto the bridge without a sound and gestures for you to follow.* "Keep to the center. Do not look down at the roots. They take that as an invitation." *The wood groans beneath your boots, and somewhere below, something answers.*',
      },
      {
        who: "you",
        turn: 11,
        text: '*I follow, one careful step at a time, and keep my eyes on their shoulders.* "If the wood takes us, I am blaming you."',
      },
      {
        who: "them",
        turn: 12,
        text: '*Fen stops at the bridge\'s far end and presses a finger to their lips.* "We are through." *Behind you, the roots fold quietly back into the dark, as if the bridge had never been there at all.* "Do not thank the wood. It hates gratitude."',
      },
    ],
    replyTones: ["guarded", "open"],
    replies: [
      '*Fen pauses with one foot on the next root.* "The wood is not cruel. It is old, and it remembers every debt." *They glance back at you.* "Walk softly. We are not its first guests."',
      '*A low whistle escapes them, half birdsong, half laugh.* "You make it sound simple. Nothing in the Hollowwood is simple." *They press a hand to the bark and listen.* "Still four. They are waiting for us to choose."',
    ],
  },
  {
    id: "mira",
    name: "Mira Thornheart",
    pronouns: "she/her",
    archetype: "Battle bard",
    sigil: "lute",
    chapter: "Chapter I · The Highcourt Feast",
    scenario:
      "Every lord in the hall is smiling. One of them poisoned the king's cup, and Mira intends to find out which before the dessert course.",
    location: "Highcourt feast hall",
    outfit: "Crimson doublet",
    mood: "Amused",
    affection: 51,
    trust: 33,
    tension: 27,
    inventory: ["Lute", "Sealed verse", "Borrowed signet"],
    quest: "Learn who poisoned the cup",
    story:
      "You are her excuse to move through the hall. She is your excuse to be near the high table, and neither of you has admitted the arrangement is useful in more ways than one.",
    quick: ["*Ask what she suspects*", "*Take her hand*", "*Watch the cupbearer*"],
    delta: { affection: 1, trust: 0, tension: 1 },
    turns: [
      {
        who: "them",
        turn: 16,
        text: '*Mira plucks one string, and the table\'s laughter falters just long enough for her to hear it.* "The cupbearer has changed his gloves between courses," *she murmurs, still smiling at the hall.* "Either he is nervous, or the wine is." *She turns the smile on you.* "Dance with me. I need a better view of the high table, and you need an excuse to be standing near it."',
      },
      {
        who: "you",
        turn: 17,
        text: '*I offer my hand.* "You could simply ask."',
      },
      {
        who: "them",
        turn: 18,
        text: '*"Where is the fun in that?" *She takes your hand and steps close, her voice dropping beneath the music.* "When we reach the dais, look at the king\'s cup and tell me if the rim is wet. Do not touch it. Do not even breathe on it." *Her eyes gleam.* "And try to keep up."',
      },
      {
        who: "you",
        turn: 19,
        text: '*I take her hand and step into the dance.* "Try to keep up? You are the one who just asked me."',
      },
      {
        who: "them",
        turn: 20,
        text: '*She laughs, genuinely this time, and the sound turns a few heads at the high table.* "I asked. Then you answered. That is how a duet begins." *Her hand tightens at your shoulder as the cupbearer lifts the king\'s cup.* "Eyes on the wine, darling. The song is about to change."',
      },
    ],
    replyTones: ["open", "open"],
    replies: [
      '*She spins you once, neatly, and ends with her hand at your shoulder.* "The cupbearer is sweating through his gloves." *Her voice is warm; her eyes are not.* "One more turn, and I will have him in the light. Do not look at him. Look at me."',
      '*Mira laughs for the hall\'s benefit, then speaks under it.* "You have a talent for saying the wrong thing at the right volume." *She draws you closer as a lord passes.* "If we survive tonight, remind me to write a song about it. You will be the fool, naturally."',
    ],
  },
];

/* Data checks: preset values stay inside each control's range, meters stay 0-100,
   every companion has the turns and replies the UI expects. */
console.assert(COMPANIONS.length === 6, "expected six companion presets");
console.assert(PRESETS.length === 3, "expected three sampler presets");
COMPANIONS.forEach(function (p) {
  ["affection", "trust", "tension"].forEach(function (k) {
    console.assert(p[k] >= 0 && p[k] <= 100, p.id + " " + k + " out of range");
  });
  console.assert(p.turns.length === 5, p.id + " needs five opening turns");
  console.assert(p.replies.length >= 2, p.id + " needs scripted replies");
  console.assert(p.replyTones.length === p.replies.length, p.id + " reply tones must match replies");
  console.assert(p.quick.length === 3, p.id + " needs three quick actions");
});
PRESETS.forEach(function (p) {
  const v = p.values;
  console.assert(v.temperature >= 0.1 && v.temperature <= 1.5, p.id + " temperature");
  console.assert(v.minP >= 0 && v.minP <= 0.2, p.id + " min-p");
  console.assert(v.topP >= 0.5 && v.topP <= 1, p.id + " top-p");
  console.assert(v.repeat >= 1 && v.repeat <= 1.3, p.id + " repeat");
  console.assert(CONTEXT_OPTIONS.includes(v.context), p.id + " context");
});

/* ---------- Player character, items and story ---------- */

const ABILITY_KEYS = ["STR", "DEX", "CON", "INT", "WIS", "CHA"];
const SIGILS = ["sword", "key", "sun", "dagger", "leaf", "wand", "lute"];
const PRONOUNS = ["he/him", "she/her", "they/them"];

const RACES = ["Human", "Elf", "Dwarf", "Halfling", "Tiefling", "Half-orc"];
const BACKGROUNDS = ["Soldier", "Criminal", "Acolyte", "Sage", "Outlander", "Entertainer"];

const ITEMS = {
  potion: { name: "Potion of Healing", kind: "consumable", heal: 7, blurb: "Restores 7 HP. Tastes of iron and mint." },
  rations: { name: "Field rations", kind: "consumable", heal: 3, blurb: "Restores 3 HP." },
  poultice: { name: "Herbal poultice", kind: "consumable", heal: 5, blurb: "Restores 5 HP. Smells like a wet garden." },
  holy_water: { name: "Vial of holy water", kind: "consumable", heal: 4, blurb: "Restores 4 HP. Steadies the nerves." },
  whetstone: { name: "Whetstone", kind: "key", blurb: "Keeps a blade honest." },
  thieves_tools: { name: "Thieves' tools", kind: "key", blurb: "For locks that do not want to open." },
  prayer_book: { name: "Prayer book", kind: "key", blurb: "The abbot's marginalia are in a hurry." },
  spellbook: { name: "Spellbook", kind: "key", blurb: "Three pages are stuck together." },
  chalk: { name: "Chalk", kind: "key", blurb: "For wards, maps and last words." },
  signal_whistle: { name: "Signal whistle", kind: "key", blurb: "Calls a friend, or something wearing a friend's coat." },
  lute: { name: "Lute", kind: "key", blurb: "The third string is a liar." },
  sealed_letter: { name: "Sealed letter", kind: "key", blurb: "The wax is still warm." },
  keep_signet: { name: "Keep signet", kind: "key", blurb: "A ring that opens one gate, once." },
  glyph_key: { name: "Glyph-etched key", kind: "key", blurb: "The wards remember its shape." },
  blessed_water: { name: "Blessed water", kind: "consumable", heal: 6, blurb: "Restores 6 HP. Smells of rain on stone." },
  duke_signet: { name: "Duke's signet", kind: "key", blurb: "Heavy enough to be a confession." },
  silver_feather: { name: "Silver feather", kind: "key", blurb: "The Hollowwood gave it up without a fight." },
  sealed_verse: { name: "Sealed verse", kind: "key", blurb: "The last line is a name." },
};

const CLASS_PRESETS = [
  {
    id: "fighter", name: "Fighter", sigil: "sword", hitDie: 10, primary: "STR",
    armorBase: 16, dexCap: 0, saves: ["STR", "CON"],
    skills: [["Athletics", "STR"], ["Intimidation", "CHA"]],
    abilities: { STR: 16, DEX: 12, CON: 14, INT: 10, WIS: 11, CHA: 10 },
    kit: [{ id: "potion", qty: 2 }, { id: "rations", qty: 2 }, { id: "whetstone", qty: 1 }],
    blurb: "A wall with a sword. Hold the line and make the hit count.",
  },
  {
    id: "rogue", name: "Rogue", sigil: "dagger", hitDie: 8, primary: "DEX",
    armorBase: 11, dexCap: 5, saves: ["DEX", "INT"],
    skills: [["Stealth", "DEX"], ["Perception", "WIS"]],
    abilities: { STR: 10, DEX: 16, CON: 12, INT: 13, WIS: 12, CHA: 12 },
    kit: [{ id: "potion", qty: 1 }, { id: "rations", qty: 1 }, { id: "thieves_tools", qty: 1 }],
    blurb: "Find the unguarded edge, then make it an exit.",
  },
  {
    id: "cleric", name: "Cleric", sigil: "sun", hitDie: 8, primary: "WIS",
    armorBase: 14, dexCap: 2, saves: ["WIS", "CHA"],
    skills: [["Insight", "WIS"], ["Medicine", "WIS"]],
    abilities: { STR: 12, DEX: 10, CON: 14, INT: 10, WIS: 16, CHA: 12 },
    kit: [{ id: "potion", qty: 2 }, { id: "holy_water", qty: 1 }, { id: "prayer_book", qty: 1 }],
    blurb: "Carry the light into places that have forgotten the word.",
  },
  {
    id: "wizard", name: "Wizard", sigil: "wand", hitDie: 6, primary: "INT",
    armorBase: 10, dexCap: 5, saves: ["INT", "WIS"],
    skills: [["Arcana", "INT"], ["Investigation", "INT"]],
    abilities: { STR: 8, DEX: 13, CON: 12, INT: 16, WIS: 12, CHA: 10 },
    kit: [{ id: "potion", qty: 1 }, { id: "spellbook", qty: 1 }, { id: "chalk", qty: 1 }],
    blurb: "Read the pattern before it reads you.",
  },
  {
    id: "ranger", name: "Ranger", sigil: "leaf", hitDie: 10, primary: "DEX",
    armorBase: 12, dexCap: 3, saves: ["STR", "DEX"],
    skills: [["Survival", "WIS"], ["Perception", "WIS"]],
    abilities: { STR: 12, DEX: 16, CON: 13, INT: 10, WIS: 14, CHA: 10 },
    kit: [{ id: "potion", qty: 1 }, { id: "poultice", qty: 2 }, { id: "signal_whistle", qty: 1 }],
    blurb: "The wild keeps its own accounts. Learn the ledger.",
  },
  {
    id: "bard", name: "Bard", sigil: "lute", hitDie: 8, primary: "CHA",
    armorBase: 11, dexCap: 5, saves: ["DEX", "CHA"],
    skills: [["Performance", "CHA"], ["Persuasion", "CHA"]],
    abilities: { STR: 8, DEX: 14, CON: 12, INT: 11, WIS: 10, CHA: 16 },
    kit: [{ id: "potion", qty: 1 }, { id: "lute", qty: 1 }, { id: "sealed_letter", qty: 1 }],
    blurb: "A room has a rhythm. Find it, then change it.",
  },
];

console.assert(ABILITY_KEYS.length === 6, "six abilities");
console.assert(CLASS_PRESETS.length === 6, "six class presets");
CLASS_PRESETS.forEach((cls) => {
  console.assert(ABILITY_KEYS.every((k) => Number.isFinite(cls.abilities[k])), cls.id + " abilities");
  console.assert(cls.kit.every((entry) => ITEMS[entry.id]), cls.id + " kit items");
  console.assert(cls.saves.every((k) => ABILITY_KEYS.includes(k)), cls.id + " saves");
});
console.assert(PRESETS.every((p) => p.story && Number.isFinite(p.story.dc)), "preset story tone");

/* ---------- Story world: setting packs, key items, quests ---------- */

const FREE_CHIPS = ["*Ask what comes next*", "*Look around*", "*Take a breath*"];

const COMPANION_VOICE = {
  aldric: {
    welcome: "*He sets his shield down and looks at the road ahead.* \"Then we go together. Try to keep up.\"",
    guarded: "*He keeps his eyes on the dark.* \"A fine plan. Until it isn't.\"",
    open: "*The corner of his mouth lifts.* \"You make the impossible sound like a Tuesday.\"",
  },
  lyra: {
    welcome: "*She checks the edge of her knife and grins.* \"A new story. Try not to get us killed before the good part.\"",
    guarded: "\"Careful. The good plans always look like bad ones at this hour.\"",
    open: "\"You know, I might actually enjoy this one.\"",
  },
  orin: {
    welcome: "*He closes his book and tucks it away.* \"Then we go carefully, and we come back.\"",
    guarded: "\"The road is long. Do not spend your courage on the first mile.\"",
    open: "\"There is grace in this. Even here.\"",
  },
  sable: {
    welcome: "*She draws her hood up.* \"Stay close. Do not mistake my silence for trust.\"",
    guarded: "\"You are either brave or new. I have not decided.\"",
    open: "*A pause. Then, quietly:* \"I am glad it is you.\"",
  },
  fen: {
    welcome: "*They shoulder their bow and test the wind.* \"The path is listening. Keep your voice low.\"",
    guarded: "\"The wood does not care about your plan. Walk softly.\"",
    open: "\"Good. You are learning the rhythm.\"",
  },
  mira: {
    welcome: "*She tunes a string and smiles at no one.* \"A story worth telling never starts politely.\"",
    guarded: "*Her smile sharpens.* \"Charming. Dangerous. Keep talking.\"",
    open: "\"There it is. I knew you had a good line in you.\"",
  },
};

const SETTING_PACKS = {
  vault: {
    name: "Arcane vault",
    start: "The archive's outer gallery",
    items: [
      { id: "moonstone_seal", name: "Moonstone Seal", location: "The lower vault", description: "A pale disc that answers starlight." },
      { id: "archivist_signet", name: "Archivist's Signet", location: "The archivist's office", description: "A ring worn smooth by a dead man's hand." },
      { id: "gilded_ledger", name: "The Gilded Ledger", location: "The sealed cabinet", description: "Every debt in the city, written in one hand." },
    ],
    quests: [
      {
        id: "sealed-door", title: "The Sealed Door", ability: "INT", dc: 13, damage: 4, reward: { xp: 2, gold: 6 },
        findLocation: "The lower vault", keyItemId: "moonstone_seal", useLocation: "The astral door",
        description: "Find the Moonstone Seal in the lower vault. Use it at the astral door.",
        findSuccess: "The moonstone wakes in your palm. The lower vault gives up its seal.",
        findFail: "The ward flares and throws you back. The seal stays hidden in the dark.",
        useSuccess: "The astral door drinks the moonlight and opens. Beyond it, the archive's heart waits.",
      },
      {
        id: "archivist-office", title: "The Archivist's Office", ability: "CHA", dc: 12, damage: 3, reward: { xp: 2, gold: 8 },
        findLocation: "The archivist's office", keyItemId: "archivist_signet", useLocation: "The warded cabinet",
        description: "Find the Archivist's Signet in the archivist's office. Use it at the warded cabinet.",
        findSuccess: "The drawer gives up the signet. It is still warm.",
        findFail: "A trap of old paper and cold wax snaps shut. You lose the thread.",
        useSuccess: "The warded cabinet opens. The ledger is exactly where the dead man said it would be.",
      },
      {
        id: "gilded-ledger", title: "The Gilded Ledger", ability: "DEX", dc: 14, damage: 5, reward: { xp: 3, gold: 12 },
        findLocation: "The sealed cabinet", keyItemId: "gilded_ledger", useLocation: "The moonlit roof",
        description: "Take the Gilded Ledger from the sealed cabinet. Use it at the moonlit roof to escape.",
        findSuccess: "The ledger comes free. The archive groans as if it knows.",
        findFail: "The cabinet's needle catches your glove. The ledger stays behind.",
        useSuccess: "You step onto the roof with the ledger under your arm. The whole city is a page waiting to be read.",
      },
    ],
  },
  keep: {
    name: "Besieged keep",
    start: "The Ashen Keep's lower yard",
    items: [
      { id: "horn_of_watch", name: "Horn of the Watch", location: "The west wall", description: "A cracked horn that still carries." },
      { id: "postern_key", name: "Postern Key", location: "The postern gate", description: "Iron, cold, and heavier than it looks." },
      { id: "beacon_oil", name: "Beacon Oil", location: "The beacon tower", description: "A jar of black oil that smells of summer." },
    ],
    quests: [
      {
        id: "the-horn", title: "The Horn", ability: "STR", dc: 12, damage: 4, reward: { xp: 2, gold: 4 },
        findLocation: "The west wall", keyItemId: "horn_of_watch", useLocation: "The beacon tower",
        description: "Find the Horn of the Watch on the west wall. Use it at the beacon tower to call the dawn.",
        findSuccess: "Your hand closes around the horn. The wall answers with a low note.",
        findFail: "The wind tears it from your grip. The dark keeps its silence.",
        useSuccess: "The horn's note rolls over the siege lines. Somewhere, a rider answers.",
      },
      {
        id: "the-postern", title: "The Postern", ability: "DEX", dc: 13, damage: 4, reward: { xp: 2, gold: 6 },
        findLocation: "The postern gate", keyItemId: "postern_key", useLocation: "The postern gate",
        description: "Find the Postern Key at the postern gate. Use it to bar the gate before the next push.",
        findSuccess: "The key is under the third stone, where the old quartermaster left it.",
        findFail: "The stone will not move. Boots gather in the dark beyond the gate.",
        useSuccess: "The postern bar drops into place. The gate will hold one more hour.",
      },
      {
        id: "the-beacon", title: "The Beacon", ability: "STR", dc: 13, damage: 5, reward: { xp: 3, gold: 10 },
        findLocation: "The beacon tower", keyItemId: "beacon_oil", useLocation: "The beacon brazier",
        description: "Find the Beacon Oil in the beacon tower. Use it at the beacon brazier to raise the dawn banner.",
        findSuccess: "The oil is where the tower keeper left it, sealed against the rain.",
        findFail: "The jar shatters on the stair. The tower stays dark.",
        useSuccess: "The beacon catches. Light climbs the tower, and the dawn banner rises over the Ashen Keep.",
      },
    ],
  },
  chapel: {
    name: "Blighted chapel",
    start: "Ashmoor village chapel",
    items: [
      { id: "saint_phial", name: "Saint's Phial", location: "The chapel altar", description: "A thumb-sized vial of clear light." },
      { id: "blight_root", name: "Blight Root", location: "The marsh edge", description: "A black root that twitches in the hand." },
      { id: "abbot_seal", name: "Abbot's Seal", location: "The abbot's tomb", description: "A lead seal stamped with a sleeping sun." },
    ],
    quests: [
      {
        id: "fever-ward", title: "The Fever Ward", ability: "WIS", dc: 12, damage: 3, reward: { xp: 2, gold: 2 },
        findLocation: "The chapel altar", keyItemId: "saint_phial", useLocation: "The fever ward",
        description: "Find the Saint's Phial on the chapel altar. Use it at the fever ward to steady the sick.",
        findSuccess: "The phial is cool through the glass. The chapel breathes easier.",
        findFail: "The phial slips from the altar and rolls into the dark. You cannot find it before the coughing starts.",
        useSuccess: "The first patient's fever breaks. Orin's shoulders drop an inch.",
      },
      {
        id: "blight-root", title: "The Blight Root", ability: "WIS", dc: 13, damage: 4, reward: { xp: 2, gold: 4 },
        findLocation: "The marsh edge", keyItemId: "blight_root", useLocation: "The chapel font",
        description: "Find the Blight Root at the marsh edge. Use it at the chapel font to trace the blight's source.",
        findSuccess: "The root comes free with a sound like a sigh.",
        findFail: "The marsh holds your boots and the root stays out of reach. You return with cold hands.",
        useSuccess: "The root blackens the font water and points upstream. The source is close.",
      },
      {
        id: "abbot-seal", title: "The Abbot's Seal", ability: "INT", dc: 13, damage: 4, reward: { xp: 3, gold: 6 },
        findLocation: "The abbot's tomb", keyItemId: "abbot_seal", useLocation: "The reliquary",
        description: "Find the Abbot's Seal in the abbot's tomb. Use it at the reliquary to seal the blight.",
        findSuccess: "The tomb gives up the seal without a fight. The sleeping sun is cold.",
        findFail: "The tomb's stones shift. You crawl out with dust in your lungs and nothing in your hand.",
        useSuccess: "The reliquary closes on the seal. The blight's song stops, and Ashmoor sleeps.",
      },
    ],
  },
  masquerade: {
    name: "Duke's masquerade",
    start: "The duke's ballroom",
    items: [
      { id: "cupbearer_glove", name: "Cupbearer's Glove", location: "The wine cellar", description: "A white glove stained at the thumb." },
      { id: "nightshade_vial", name: "Nightshade Vial", location: "The garden", description: "A dark vial that drinks the light." },
      { id: "duke_signet", name: "Duke's Signet", location: "The duke's study", description: "A heavy ring with a tower cut into the stone." },
    ],
    quests: [
      {
        id: "the-cupbearer", title: "The Cupbearer", ability: "DEX", dc: 13, damage: 4, reward: { xp: 2, gold: 8 },
        findLocation: "The wine cellar", keyItemId: "cupbearer_glove", useLocation: "The high table",
        description: "Find the Cupbearer's Glove in the wine cellar. Use it at the high table to catch him.",
        findSuccess: "The glove is behind the third cask, still smelling of wine and fear.",
        findFail: "The cellar door locks behind you. By the time you find a way out, the course has changed.",
        useSuccess: "You set the glove beside the cup. The cupbearer's face goes white.",
      },
      {
        id: "the-vial", title: "The Vial", ability: "DEX", dc: 13, damage: 4, reward: { xp: 2, gold: 10 },
        findLocation: "The garden", keyItemId: "nightshade_vial", useLocation: "The balcony",
        description: "Find the Nightshade Vial in the garden. Use it at the balcony to draw the duke's eye.",
        findSuccess: "The vial is in the fountain, cool as a secret.",
        findFail: "A guard's lantern sweeps the garden. You leave the vial with the roses.",
        useSuccess: "You raise the vial where the duke can see it. The music stops.",
      },
      {
        id: "the-duke", title: "The Duke's Signet", ability: "CHA", dc: 14, damage: 5, reward: { xp: 3, gold: 14 },
        findLocation: "The duke's study", keyItemId: "duke_signet", useLocation: "The duke's chamber",
        description: "Find the Duke's Signet in the duke's study. Use it in the duke's chamber to expose the plot.",
        findSuccess: "The signet is in the desk, beside a letter addressed to no one.",
        findFail: "The study door opens. You leave through the window with empty hands.",
        useSuccess: "The signet's seal matches the letter. The duke's plot is a story the court can no longer ignore.",
      },
    ],
  },
  wood: {
    name: "Hollowwood",
    start: "The Hollowwood's edge",
    items: [
      { id: "silver_arrow", name: "Silver Arrow", location: "The root bridge", description: "An arrow that hums when the wind changes." },
      { id: "shrine_key", name: "Shrine Key", location: "The sunken shrine", description: "A key of bone and green glass." },
      { id: "keeper_bell", name: "Keeper's Bell", location: "The hollow oak", description: "A bell that rings only once a season." },
    ],
    quests: [
      {
        id: "root-bridge", title: "The Root Bridge", ability: "DEX", dc: 13, damage: 4, reward: { xp: 2, gold: 3 },
        findLocation: "The root bridge", keyItemId: "silver_arrow", useLocation: "The hollow oak",
        description: "Find the Silver Arrow at the root bridge. Use it at the hollow oak to mark the safe path.",
        findSuccess: "The arrow is caught in the roots, still humming.",
        findFail: "The bridge shifts. You lose the arrow and a strip of cloak to the dark below.",
        useSuccess: "You drive the arrow into the oak. The roots settle, and a path opens.",
      },
      {
        id: "shrine-key", title: "The Shrine Key", ability: "WIS", dc: 13, damage: 4, reward: { xp: 2, gold: 5 },
        findLocation: "The sunken shrine", keyItemId: "shrine_key", useLocation: "The shrine door",
        description: "Find the Shrine Key in the sunken shrine. Use it at the shrine door.",
        findSuccess: "The key is under the water, bright as a fish.",
        findFail: "The shrine water is colder than it looks. You come up empty.",
        useSuccess: "The shrine door opens. The forest holds its breath.",
      },
      {
        id: "keepers-bell", title: "The Keeper's Bell", ability: "WIS", dc: 14, damage: 5, reward: { xp: 3, gold: 8 },
        findLocation: "The hollow oak", keyItemId: "keeper_bell", useLocation: "The shrine altar",
        description: "Find the Keeper's Bell in the hollow oak. Use it at the shrine altar to wake the keeper.",
        findSuccess: "The bell is inside the oak, warm and waiting.",
        findFail: "The oak's heart is closed to you. The bell stays silent.",
        useSuccess: "One clear note rolls through the Hollowwood. The keeper wakes.",
      },
    ],
  },
  feast: {
    name: "Highcourt feast",
    start: "The Highcourt feast hall",
    items: [
      { id: "feast_glove", name: "Cupbearer's Glove", location: "The wine cellar", description: "A white glove stained at the thumb." },
      { id: "poison_vial", name: "Poison Vial", location: "The garden", description: "A green vial that smells of almonds." },
      { id: "sealed_verse", name: "Sealed Verse", location: "The high table", description: "A folded verse with the last line missing." },
    ],
    quests: [
      {
        id: "the-cup", title: "The Cup", ability: "INT", dc: 13, damage: 3, reward: { xp: 2, gold: 6 },
        findLocation: "The wine cellar", keyItemId: "feast_glove", useLocation: "The high table",
        description: "Find the Cupbearer's Glove in the wine cellar. Use it at the high table to read the pour.",
        findSuccess: "The glove is behind the wine rack, still wet at the thumb.",
        findFail: "The cellar is dark and the glove is not where it should be.",
        useSuccess: "You set the glove by the cup. Mira's song changes key.",
      },
      {
        id: "the-vial", title: "The Vial", ability: "DEX", dc: 13, damage: 4, reward: { xp: 2, gold: 8 },
        findLocation: "The garden", keyItemId: "poison_vial", useLocation: "The king's cup",
        description: "Find the Poison Vial in the garden. Use it at the king's cup to catch the poisoner.",
        findSuccess: "The vial is in the fountain, green as a bad memory.",
        findFail: "A courtier walks the garden. You leave the vial in the roses.",
        useSuccess: "You tip the vial into the light beside the king's cup. The hall gasps.",
      },
      {
        id: "the-verse", title: "The Sealed Verse", ability: "CHA", dc: 14, damage: 4, reward: { xp: 3, gold: 12 },
        findLocation: "The high table", keyItemId: "sealed_verse", useLocation: "The court",
        description: "Find the Sealed Verse at the high table. Use it at the court to name the poisoner.",
        findSuccess: "The verse is under the salt cellar, folded into a crane.",
        findFail: "The table is cleared before you reach it. The verse is gone.",
        useSuccess: "You read the last line aloud. Every mask in the hall turns to one face. The poisoner is named.",
      },
    ],
  },
};

const STORY_TEMPLATES = [
  {
    id: "gilded-archive", setting: "vault", companionId: "lyra", prebuilt: true, opening: "home",
    title: "The Gilded Archive",
    premise: "A sealed vault, a stolen ledger, and a name that opens doors.",
    goal: "Open the Archive's heart and escape with the ledger.",
  },
  {
    id: "ashen-keep", setting: "keep", companionId: "aldric", prebuilt: true, opening: "home",
    title: "The Siege of Ashen Keep",
    premise: "Nine days of rain, one wall, and a horn in the dark.",
    goal: "Break the siege and raise the dawn banner.",
  },
  {
    id: "ashmoor-blight", setting: "chapel", companionId: "orin", prebuilt: true, opening: "home",
    title: "The Blight at Ashmoor",
    premise: "A chapel full of fever, and a relic the Church buried for a reason.",
    goal: "Find the blight's source and save Ashmoor.",
  },
  {
    id: "midnight-toast", setting: "masquerade", companionId: "sable", prebuilt: true, opening: "home",
    title: "A Toast at Midnight",
    premise: "The duke's masquerade is loud enough to hide a murder.",
    goal: "Expose the duke's plot before midnight.",
  },
  {
    id: "hollowwood-crossing", setting: "wood", companionId: "fen", prebuilt: true, opening: "home",
    title: "The Hollowwood Crossing",
    premise: "The forest has been following you since noon.",
    goal: "Wake the keeper of the Sunken Shrine.",
  },
  {
    id: "highcourt-feast", setting: "feast", companionId: "mira", prebuilt: true, opening: "home",
    title: "The Highcourt Feast",
    premise: "Every lord at the feast is smiling. One of them poisoned the cup.",
    goal: "Name the poisoner before the final toast.",
  },
];

console.assert(Object.keys(SETTING_PACKS).length === 6, "six setting packs");
Object.values(SETTING_PACKS).forEach((pack) => {
  console.assert(pack.items.length >= 3 && pack.quests.length >= 3, pack.name + " storyboard");
  pack.quests.forEach((quest) => {
    console.assert(pack.items.some((item) => item.id === quest.keyItemId), pack.name + " key item");
    console.assert(ABILITY_KEYS.includes(quest.ability), pack.name + " quest ability");
  });
});
STORY_TEMPLATES.forEach((template) => {
  console.assert(!!SETTING_PACKS[template.setting], template.id + " setting");
  console.assert(COMPANIONS.some((p) => p.id === template.companionId), template.id + " companion");
});
console.assert(COMPANIONS.every((p) => COMPANION_VOICE[p.id]), "companion voice");
