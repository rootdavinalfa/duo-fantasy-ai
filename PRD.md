Here is a complete **Product Requirements Document (PRD)** tailored to your Kotlin Multiplatform + Llamatik architecture, incorporating the dual-flavor compliance strategy (Google Play SFW Engine vs. Direct Unrestricted APK/Desktop) and offline-first monetization.

---

# Product Requirements Document (PRD)

**Product Name (Working Title):** PersonaForge RPG *(Play Store)* / PersonaForge Unbound *(Direct Build)*

**Platform:** Android, iOS, Desktop (Windows / macOS / Linux) via Kotlin Multiplatform (KMP)

**Inference Engine:** Llamatik SDK (`llama.cpp` KMP wrapper)

**Document Version:** 1.3

---

## 1. Executive Summary & Product Vision

### 1.1 Vision

Build a private, offline-first AI character roleplay and interactive storytelling application powered by on-device Large Language Models (LLMs). Users create a D&amp;D-style player character sheet, choose or create a companion, then select, generate or import a story campaign with a persistent world, quest list, key items, and a completable goal—with zero cloud latency, zero token fees, and complete privacy.

### 1.2 Strategic Dual-Flavor Architecture

To comply with app store regulations while serving unrestricted roleplay enthusiasts, the application compiles into two distinct build flavors from a shared KMP codebase:

1. **`playstore` Flavor (SFW Engine):** Distributed via Google Play & Apple App Store. Ships exclusively with PG-13 fantasy/adventure companions, aligned default models, mandatory AI output reporting, and default-on safety filters, while supporting local file imports (`JSON`/`PNG` Companion Cards and `.gguf` models).
2. **`direct` Flavor (Unrestricted Build):** Distributed via official website / GitHub Releases (Android APK & KMP Desktop). Unlocks unrestricted companion templates, external companion catalog fetching, and one-click downloads for roleplay-tuned uncensored GGUF models.

---

## 2. Target Audience & User Personas

1. **The Privacy-Conscious Roleplayer:** Wants deep romantic, dramatic, or explicit roleplay without chat logs stored on third-party servers or censored by cloud API filters.
2. **The Local-AI / SillyTavern Enthusiast:** Already downloads GGUF models and `.json`/`.png` character cards on PC and wants a sleek, native mobile/desktop RPG client with LAN offloading.
3. **The Interactive Fiction Gamer:** Enjoys stat-driven relationship sims and text RPGs where dialogue choices dynamically alter affection, mood, inventory, and story progression.

---

## 3. Core Functional Requirements

### 3.1 On-Device LLM Engine (Llamatik Integration)

* **FR-1.1 Model Management & Hardware Profiling:**
* On first launch, inspect available device RAM and CPU/GPU capabilities (Vulkan/Metal/CPU threads) to recommend an appropriate quantization tier:
* *Lite Tier (< 6 GB RAM):* 3B–4B `Q4_K_M` (~2.0–2.8 GB).
* *Standard Tier (6–8 GB RAM):* 7B–8B `Q4_K_M` / `IQ4_XS` (~4.2–5.0 GB).
* *Pro/Desktop Tier (12+ GB RAM):* 12B+ `Q4_K_M` / `Q5_K_M` (~7.5+ GB).


* Support resumable background downloads with SHA-256 checksum verification.


* **FR-1.2 Local Model BYOM (Bring Your Own Model):**
* Provide a system file picker allowing users to load any external `.gguf` file from local device storage.


* **FR-1.3 LAN Desktop Offloading (Pro Feature):**
* Enable KMP Desktop builds to run Llamatik in local HTTP server mode over Wi-Fi, allowing the mobile app to discover and stream inference from the user's desktop GPU over LAN.


* **FR-1.4 Inference & Sampler Controls:**
* Expose preset profiles (*Balanced*, *Creative RP*, *Strict Coherence*) and manual sliders for `temperature`, `min_p`, `top_p`, `repeat_penalty`, and `context_size` (2048 to 16384 tokens).



### 3.2 Companion Engine & Companion Cards

* **FR-2.1 Multi-Gender Companion Roster:**
* Built-in roster featuring diverse male, female and nonbinary archetypes (e.g., *Play Store:* Cyberpunk Hacker, Royal Knight, Detective; *Direct:* Expanded romance, dark fantasy, and explicit RP archetypes).


* **FR-2.2 In-App Companion Creator:**
* Form-based editor allowing users to create custom companions with:
* Name, pronouns, archetype, sigil and optional avatar (local image picker)
* Core personality, behavioral traits, scenario and setting description
* Location, outfit and mood defaults for the scene rail
* First greeting message plus guarded and open replies (few-shot style anchoring)
* Starting bond meters (Affection, Trust, Tension)




* **FR-2.3 Companion Card Import/Export:**
* Parse and export standard V2-style Companion Cards in `.json` format and `.png` format (reading/writing base64 JSON embedded in PNG `tEXt` metadata chunks). The prototype implements the JSON import and the local creator; PNG metadata is production scope.



### 3.3 Roleplay Game (RPG) Mechanics

* **FR-3.1 Deterministic RPG State Machine:**
* Maintain structured state in Kotlin outside the LLM context and inject a compact state header on every turn:
```text
[Scene: Velvet Lounge | Outfit: Evening Dress | Mood: Teasing | Affection: 68/100 | Trust: 55/100]

```


* Automatically adjust relationship meters (`Affection`, `Trust`, `Arousal/Tension`) based on turn sentiment/interactions, unlocking progressive behavioral tiers (*Guarded → Friendly → Flirtatious → Intimate/Devoted*).


* **FR-3.2 Quick-Action Choice Chips:**
* Display 2–3 contextual action suggestions above the keyboard (e.g., `*Lean closer*`, `*Ask about the mission*`, `*Inspect room*`) alongside free-form text/action (`*action*`) input.


* **FR-3.3 Save Slots & Branching:**
* Support multiple save slots per story and message regeneration/editing/rewinding so users can explore alternate story branches.



### 3.4 Memory & Context Management

* **FR-4.1 Rolling Story Summarizer:**
* Pin the Companion Card + RPG State at the top of the prompt, keep the last `N` (default 12) messages verbatim, and run a background summarization pass on older turns into a persistent `"Story So Far"` memory block.


* **FR-4.2 Keyword-Triggered Lorebooks (World Info):**
* Allow users to attach Lorebook entries (key-value world rules, side characters, preferences). Inject matching entries into context *only* when trigger keywords appear in the last 3 messages.



### 3.5 Store Compliance & Safety Guardrails (`playstore` Flavor)

* **FR-5.1 Default Safety Filter & Output Reporting:**
* Include a local keyword/classifier guardrail enabled by default in the `playstore` build and a one-tap **"Report / Flag Message"** action on every AI bubble (saving an anonymized diagnostic log locally to satisfy Google Play AI policy).


* **FR-5.2 Age Gate:**
* Mandatory age verification prompt on first launch (`13+` / `17+` for Play Store depending on rating; strict `18+` gate for Direct build).



### 3.6 Player Character, Companion & Story Campaign System

The game is not a single fixed companion scene. The player owns a persistent character, chooses or creates a companion, and then plays stories. A story is a campaign with a generated storyboard, a goal/end, a quest list, required key items, locations, and a completed flag.

* **FR-6.1 Player character sheet (persistent, global):**
  * D&D-style sheet: name, race, background, class, level, XP, six ability scores and modifiers, HP/max HP, AC, speed, proficiency, saving throws, skills, gold and pack.
  * Six predefined class presets (Fighter, Rogue, Cleric, Wizard, Ranger, Bard) plus full player editing of name, race, background and ability scores.
  * The sheet is the source of truth for every story check; class and ability choices change which checks the player is good at.
  * Character HP, pack, gold, XP and class persist across stories. Story restart does not erase the character.
* **FR-6.2 Companion selection and creation:** the player chooses one of the six built-in companions, a previously created custom companion, or imports a companion card. Prebuilt stories ship with a designed companion; custom and imported stories let the player choose any companion. A custom companion supplies its own greeting, guarded/open voice, scenario and starting bond. The companion supplies the voice, the bond meters and the chat.
* **FR-6.3 Story catalog and story selector:** the player can start a prebuilt story, resume an existing one, switch to another story without completing the current one, or restart a story. Each story has its own chat, companion bond, quests, key items, choices, location and completion state.
* **FR-6.4 Story creation and import:**
  * *Create:* the player supplies a title, premise, goal, setting and companion. The LLM generates a storyboard (see FR-6.5), or the app composes one from a setting pack in the offline prototype.
  * *Import:* the player supplies a JSON storyboard (goal, quests, key items, locations, abilities, DCs). Imported stories use the same runtime and schema.
  * *Prebuilt:* six ready campaigns, each with a designed companion, premise and setting.
* **FR-6.5 LLM-generated storyboard:** at story creation/start, the LLM generates and the app validates:
  * **End goal:** a single explicit goal the story must reach; the final quest/use closes it.
  * **Quest list:** ordered quests, each with a required key item, a `find` location and a `use`/delivery location, an ability check and a DC.
  * **Key items:** every quest has exactly one required key item; the item records what it is, where it is found and how it is used. No quest may complete without its key item.
  * **Completion:** the final quest's use marks the world/story `completed`; a flag is stored.
  * **Validation:** reject storyboards with orphan key items, uncompletable quests, missing locations, or a missing final goal. The LLM must return the schema; the runtime owns the state machine.
* **FR-6.6 Story gating and delay:** the current quest is the only way to advance. The player must travel to the key item's location, search for it (ability check), then use it at the target location. Free conversation or unrelated actions do not advance the story; they delay progress. Failure on the find check costs HP/tension and the player can retry, rest or return later. The story is never soft-locked.
* **FR-6.7 World completion and free play:** once completed, the story/world flag is set and the quest list is closed. All later actions are proactive free play: companion chat continues, but no story quests, key items, checks, rewards or completion flags change.
* **FR-6.8 Restart and reset:** restarting a story resets that story's quests, key items, story choices/flags, chat, location and companion bond to the opening. The character sheet, level, gold and pack persist. A confirmation names the story and states what resets.
* **FR-6.9 Story resume and per-story persistence:** every story stores its own chat, companion, bond meters, quest index/statuses, acquired key items, current location, completion flag and created/updated timestamps. Switching stories never loses progress. Save schema is versioned with migration from earlier prototype saves and a last-good backup.
* **FR-6.10 Guided campaign setup:** starting a campaign uses one ordered wizard, so the player always knows the setup order:
  1. **Story:** choose a prebuilt campaign, create one (title, premise, goal, setting), or import a storyboard JSON.
  2. **Character:** confirm or edit the persistent D&amp;D-style sheet (class preset, name, race, background, ability scores) and see the derived HP/AC/proficiency.
  3. **Companion:** confirm the prebuilt story's designed companion, or choose/create/import a companion for a custom or imported story.
  4. **Begin:** review story, character and companion, then start or resume. The review names the story tone from the active sampler preset and states that progress is saved per story.
  * The wizard is the primary entry for a new campaign. The Story screen manages existing campaigns (resume, switch, restart) and links back into the wizard. The character sheet remains editable from the campaign rail and the Chronicle header, but is not a separate top-level destination.
* **FR-6.11 Campaign-scoped navigation and shell:**
  * The sidebar is scoped to the active campaign, not to the whole app. Its top block shows the active story, companion and quest progress, with contextual links to the Chronicle and the Character Sheet.
  * **New campaign** is the primary navigation action and opens the setup wizard.
  * **Play** destinations are Chronicle, Story and Companions; **Configure** holds Engine (model and sampler).
  * The Character Sheet is intentionally **not** a top-level destination. It is shared across campaigns and is configured in wizard step 2; it remains one click away from the campaign block, the Chronicle header and the wizard.
  * The Story screen is the campaign manager (resume, switch, restart, catalog) and no longer contains the inline story builder or import form.
  * On phones the sidebar folds into a five-item bottom bar (Chronicle, Story, Companions, New, Engine); the campaign block and scene rail fold into the Chronicle header and HUD.
  * Screen flow is a stack: Chronicle is the hub; Setup, Story, Companions, Character and Engine are pushed screens. Gamepad B and Escape pop back to the hub; the companion dialog closes on B/Escape before the screen changes.
  * Rationale: the character sheet belongs to campaign setup and persists across stories. A top-level Character item implied a per-run sheet and competed with the campaign as the primary object.

### 3.7 Storyboard data contract (import and LLM output)

```json
{
  "title": "The Lantern Road",
  "premise": "A road that only exists between dusk and dawn.",
  "goal": "Light the last lantern before dawn.",
  "setting": "wood",
  "quests": [
    {
      "title": "The First Lantern",
      "description": "Find the Lantern Key in the hollow oak. Use it at the first lantern.",
      "findLocation": "The hollow oak",
      "keyItem": "Lantern Key",
      "keyItemDescription": "A brass key with a wick for a tooth.",
      "useLocation": "The first lantern",
      "ability": "WIS",
      "dc": 12,
      "findSuccess": "You find the Lantern Key.",
      "findFail": "The hollow oak keeps its secret.",
      "useSuccess": "The first lantern catches."
    }
  ]
}
```
The final quest's successful use must close the goal. A storyboard can contain 1–4 quests; the prototype caps imports at 4.

### 3.8 Companion card data contract (create/import)

```json
{
  "name": "Wren Ash",
  "pronouns": "they/them",
  "archetype": "Lantern keeper",
  "sigil": "sun",
  "scenario": "They keep the last lit lantern on the road and have stopped expecting company.",
  "location": "The lantern road",
  "outfit": "Road clothes",
  "mood": "Quiet",
  "voice": {
    "welcome": "The lantern lifts. \"You are late, but the road kept a place for you.\"",
    "guarded": "\"The dark is patient. Do not spend your trust on it.\"",
    "open": "\"I am glad the road chose you.\""
  },
  "affection": 40,
  "trust": 35,
  "tension": 20
}
```

`name` is required. The app assigns the custom id, fills missing scene fields and voice lines with defaults, keeps the three bond meters in `0..100`, and stores the companion with the campaign save. Custom companions can be selected in the setup wizard and appear in the Companions roster; deleting/editing a custom companion is not in the prototype scope.


---

## 4. Technical Architecture (Kotlin Multiplatform)

```text
+-------------------------------------------------------------------+
|                        Compose Multiplatform UI                   |
|  (Setup Wizard, Chronicle, Story Manager, Companion Roster, Sheet, Engine) |
+-------------------------------------------------------------------+
                                  |
+-------------------------------------------------------------------+
|                   Shared Domain, Story & RPG Engine               |
|  - StoryDirector (quests, key items, gating, completion flags)    |
|  - StoryboardService (LLM generation + schema validation/import)  |
|  - PromptBuilder (Character sheet + companion + lore + summary)   |
|  - RpgStateMachine (ability checks, meters, HP, inventory, XP)     |
|  - CardParser (SillyTavern V2 JSON & PNG tEXt chunk codec)        |
+-------------------------------------------------------------------+
           |                                       |
+------------------------+             +----------------------------+
|   Llamatik KMP SDK     |             |   Local Persistence        |
|  - Android (JNI/Vulkan)|             |  - SQLDelight / Room KMP   |
|  - iOS (Metal)         |             |  - Encrypted Backup Export |
|  - Desktop (CUDA/Metal)|             |  - Okio File Storage       |
+------------------------+             +----------------------------+

```

### 4.1 Core Data Schema (Kotlin)

```kotlin
@Serializable
data class CompanionCard(
    val id: String,
    val name: String,
    val pronouns: Pronouns, // HE_HIM, SHE_HER, THEY_THEM
    val archetype: String,
    val sigil: String,
    val custom: Boolean = false,
    val avatarPath: String? = null,
    val personality: String,
    val scenario: String,
    val firstMessage: String,
    val guardedReply: String,
    val openReply: String,
    val exampleDialogue: String = "",
    val lorebookId: String? = null,
    val defaultState: RpgState = RpgState()
)

@Serializable
data class RpgState(
    val location: String = "Starting Area",
    val outfit: String = "Casual",
    val mood: String = "Neutral",
    val affection: Int = 20,      // 0..100
    val trust: Int = 20,          // 0..100
    val tension: Int = 10,        // 0..100
    val inventory: List<String> = emptyList(),
    val activeQuest: String? = null
)

```

### 4.2 Prototype implementation notes

The browser prototype in this repository implements the story system with deterministic **setting packs** instead of an on-device LLM storyboard generator. A story is created from one of six packs (vault, keep, chapel, masquerade, wood, feast); the pack defines three quests and their key items/locations. Custom stories use the player's title, premise and goal with a chosen pack; imported stories supply their own storyboard in the schema in 3.7. The setup wizard is Story → Character → Companion → Begin; custom companions can be written in the creator or imported using the schema in 3.8. The shell is campaign-scoped: the sidebar campaign block, New campaign, Chronicle/Story/Companions and Engine, with the character sheet reachable contextually instead of from a top-level nav item. Ability checks use the player sheet (d20 + ability modifier + class proficiency) against a DC modified by the sampler preset. The save is versioned v4 (custom companions plus per-story campaigns), migrates the previous v3 and v2 saves, and keeps a last-good backup. The LLM is the production replacement for the pack composition: it should emit the same JSON contract and the app should validate it.


---

## 5. Monetization & Pricing Model

### 5.1 Tier Breakdown

| Feature | Free Tier | Pro Tier |
| --- | --- | --- |
| **Active Companions** | Up to 2 active companions | Unlimited companions & chats |
| **Story Campaigns** | One active story | Unlimited stories; create, import, resume and restart |
| **Companion Creation & Import** | Basic text creator | Full V2 `.json`/`.png` card import & export |
| **RPG Mechanics** | Affection meter only | Full HUD (Affection, Trust, Tension, Outfit, Inventory) |
| **Memory & Context** | 10-message sliding window | Rolling AI Summarizer + Unlimited Lorebooks |
| **Model & Sampler Controls** | Default preset | Full sampler tuning + 16K context + LAN Desktop Offload |

### 5.2 Pricing & Payment Channels

* **Pricing:** $4.99/month | $29.99/year | **$49.99 Lifetime Engine Unlock**.
* **Google Play (`playstore`):** Google Play Billing Library 8.0+ (via RevenueCat KMP) marketed strictly as *"RPG Engine & Lorebook Pro"*.
* **Direct / Desktop (`direct`):** Cross-platform offline cryptographic license key (validated via Ed25519 signature offline) sold via an SFW software landing page (Paddle Merchant of Record) or crypto checkout (NOWPayments/BTCPay) for unrestricted website builds.

---

## 6. Success Metrics (KPIs)

* **Technical Performance:** First-token latency `< 1.5s` and generation speed `>= 12 tokens/sec` on mid-range Snapdragon 7/8 series devices using 4B `Q4_K_M` models.
* **Engagement:** Average session length `> 15 minutes`; `> 40%` of users create or import at least one custom companion within 7 days.
* **Story engagement:** `> 35%` of players complete at least one story; `> 50%` maintain two or more stories in progress; story resume returns `> 60%` of abandoned stories.
* **Monetization:** `4%–7%` Free-to-Pro conversion rate, with `> 50%` of conversions opting for the Lifetime Unlock.

---

## 7. Phased Development Roadmap

* **Phase 1 (Weeks 1–3) — Core KMP & Llamatik Engine:** Integrate Llamatik SDK, build GGUF downloader/file-picker, implement streaming chat UI, and build basic `PromptBuilder`.
* **Phase 2 (Weeks 4–6) — Player Character, Companion & Story Foundation:** D&amp;D-style character sheet and class presets; setup wizard; campaign-scoped shell and navigation; companion roster, custom creator and import; story catalog, create/import UI; `StoryDirector` quest/key-item state machine; SQLDelight story persistence.
* **Phase 3 (Weeks 7–9) — Storyboard Generation, Completion & Memory:** LLM storyboard generation with JSON validation; story gating, ability checks, completion flags and free play; restart/resume/switch; rolling summarization and Lorebook injection; sampler tuning and Desktop LAN server mode.
* **Phase 4 (Weeks 10–11) — Dual-Flavor Packaging & Billing:** Configure `playstore` (safety guardrails, reporting, Play Billing) and `direct` (Ed25519 license activation, unrestricted templates) CI/CD release pipelines.
