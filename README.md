# PersonaForge: story RPG prototype

A working browser prototype of the PersonaForge app in `PRD.md`. No build step, no network calls, no model downloads. Open `index.html` directly, or serve the folder:

```bash
python3 -m http.server 8000
# http://localhost:8000
```

## The loop

1. **Open New campaign** and follow the wizard: **Story → Character → Companion → Begin**. The player always knows the setup order.
2. **Story:** pick one of six prebuilt campaigns, create one from a title/premise/goal/setting, or import a storyboard JSON.
3. **Character:** confirm or edit the persistent D&D-style sheet (class preset, name, race, background, six ability scores, derived HP/AC/proficiency). The sheet is shared across campaigns.
4. **Companion:** a prebuilt story brings its designed companion. A custom or imported story lets the player pick a built-in companion, a custom one, or import a companion JSON.
5. **The storyboard** defines the goal/end, an ordered quest list, the required key item for each quest, where to find it and where to use it.
6. **Follow the story:** travel to the find location, pass the ability check to take the key item, then use it at the target. Conversation and unrelated actions do not advance the story; they delay it.
7. **Complete it:** the final use marks the world `completed`. The quest list closes and further actions are proactive free play that no longer changes the story.
8. **Switch, resume or restart:** each story keeps its own chat, companion bond, quests, key items, choices and completion flag. Restarting resets that story only; the character sheet persists.

## What is built

- **Setup wizard**: Story → Character → Companion → Begin, with review and validation. Resumes an existing prebuilt story or starts a new custom/imported one.
- **Companions screen**: six designed companions with sigils, archetypes, voices, bond meters and home openings, plus custom companions and JSON import. The active story shows its companion.
- **Companion creator**: name, pronouns, archetype, sigil, scenario, location, outfit, mood, opening line, guarded reply and open reply. Custom companions persist and can be chosen in the wizard.
- **Character sheet**: six class presets (Fighter, Rogue, Cleric, Wizard, Ranger, Bard), editable name/race/background/abilities, derived HP/AC/speed/proficiency/level/XP, saving throws, skills, gold and pack. Potions, long rest and the Downed state work. Reachable from the campaign rail and the Chronicle header.
- **Story screen**: active story summary, full quest list with key-item descriptions/locations, key-item checklist, and the story catalog. The old inline builder lives in the wizard now.
- **Story catalog**: six prebuilt campaigns (The Gilded Archive, The Siege of Ashen Keep, The Blight at Ashmoor, A Toast at Midnight, The Hollowwood Crossing, The Highcourt Feast), custom stories and imported stories.
- **Story checks**: d20 + ability modifier + class proficiency against the quest DC, modified by the sampler preset. Success grants the key item plus XP/gold; failure costs HP/tension and the quest waits. Completion grants the final reward and sets the world flag.
- **Persistence**: save v4 stores the character, custom companions, all stories (chat, meters, quests, key items, location, status), the active story and sampler values. It migrates v3 and v2 saves, keeps a last-good backup, and recovers if the primary save is corrupt.

## Sidebar and screen flow

The sidebar is campaign-scoped, not app-scoped:

- **Campaign block** at the top: current story, companion, quest progress, Chronicle and Sheet links.
- **New campaign** starts the wizard.
- **Play:** Chronicle, Story, Companions.
- **Configure:** Engine.

The character sheet is no longer a top-level nav item because it belongs to the campaign setup and is shared across campaigns. It is one click from the campaign block, the Chronicle header, and step 2 of the wizard.

## Story import schema

Import a JSON object in this shape (the full contract is in `PRD.md` section 3.7). The wizard accepts it at step 1:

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
      "dc": 12
    }
  ]
}
```

## Companion import schema

The Companions screen and wizard companion step accept this JSON (full contract in `PRD.md` section 3.8):

```json
{
  "name": "Wren Ash",
  "pronouns": "they/them",
  "archetype": "Lantern keeper",
  "sigil": "sun",
  "scenario": "They keep the last lit lantern on the road and have stopped expecting company.",
  "location": "The lantern road",
  "voice": {
    "welcome": "The lantern lifts. \"You are late, but the road kept a place for you.\"",
    "guarded": "\"The dark is patient. Do not spend your trust on it.\"",
    "open": "\"I am glad the road chose you.\""
  }
}
```

## Prototype limits

- The storyboard is composed deterministically from six setting packs, not by the LLM. The LLM is not wired; in production it should generate the same JSON contract and the app should validate it. Import accepts a fully custom storyboard today.
- Prebuilt stories ship with a designed companion; custom and imported stories let you pick any companion.
- Restarting a story resets its quests, key items, choices, chat, location and bond. The character sheet, level, gold and pack persist.
- Custom companions can be created and imported, but not edited or deleted yet. PNG card metadata is specified but only JSON is implemented.
- No full D&D combat, spell list or equipment slots. Story conflict uses the ability check and HP loop.
- Free-form typing needs a keyboard. Gamepad navigation covers every screen, the wizard, the companion dialog, story action chips and Send; physical gamepad hardware was not tested in this environment.
- All companions, storyboards, dialogue, model figures and preset values are sample data in `data.js`.

## Design and systems

- Direction `true-black-flat` (seed 750616524), warm near-black ground, brass on data, inverted primary controls. Inter for UI and Alegreya for prose, both bundled in `assets/fonts`.
- Game UI/UX: 1440 reference canvas centered above 1440, safe-area insets, initial focus per screen, standard-mapping gamepad d-pad/left-stick focus, A activate, B back to the Chronicle hub, left/right adjust sliders. The companion dialog traps focus to its own controls; B/Escape closes it.
- Companion director: bond-tier FSM plus an intent-based utility choice between guarded and open companion lines, with intent-based meter deltas.
- Story director: quest/key-item gating, ability checks, HP/damage, rewards, objective completion and the completed world flag. In production the storyboard and the winning intent/tone feed the LLM prompt; the runtime keeps the state machine and validation.

## Checks run

- `lint.mjs --app`: 0 FAIL, 0 WARN.
- `inspect.mjs --app` at 1440, 768 and 390 for Chronicle, Setup, Story, Character, Companions and Engine: 0 FAIL, 0 WARN.
- Story test: completed The Gilded Archive in 12 actions with all three key items, then verified free play (no quest/scene/bond change), restart, story switching, custom story creation through the wizard, JSON import through the wizard, reload persistence, backup recovery and v2 migration.
- Setup test: prebuilt path (fixed companion), shared sheet across campaigns, custom story + companion, custom companion speak/reply, companion JSON import, storyboard import, switching, restart and reload; v3 save upgrades to v4.
- Gamepad/keyboard test: story-action chip focus and send, wizard initial focus, companion dialog A-open/B-close, Stories/Character/Companions/Engine focus, gamepad B back, keyboard Escape back. No console errors.
- `index.html` renders from `file://`.

## Files

- `index.html`, `styles.css`, `app.js`, `data.js`
- `assets/fonts/` (bundled Alegreya and Inter subsets)
- `PRD.md` (v1.3: wizard, campaign-scoped navigation, custom companion contract, companion vocabulary, story system)
- `.taste-skill/` (design notes, inspector screenshots, story/setup/gamepad tests)
