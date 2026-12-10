# PersonaForge — build notes

Reading: browser UI prototype of the KMP app's core screens. Predefined presets = 6 persona presets + 3 sampler presets.

## Style dealt
`true-black-flat` (seed 750616524), app sheet, dark, community kind.
Move kept: elevation by lightness alone, no card borders/shadows, active nav by label brightness, primary control by inversion.
Redraws:
- Type: Inter -> Alegreya (display/prose) + Alegreya Sans (UI). Reason: the app's main surface is long-form roleplay prose; Inter erases the product's fantasy face and reads as a generic kit. Scale from the sheet kept.
- Ground/hue: sheet permits a product-temperature ground and product-world data hue. Warm near-black `#0c0a08` + brass `#d9a253` (forge/candle), replacing pure black + lime. Proportions and budget kept.

## Inventory (from PRD)
- Objects: persona cards (name, gender, archetype, scenario, first message, RPG state), chat turns, RPG meters (affection/trust/tension 0-100), bond tiers (Guarded -> Friendly -> Flirtatious -> Devoted), inventory, quest, sampler values (temperature, min_p, top_p, repeat_penalty, context), GGUF model row.
- Magnitudes: 6 prebuilt personas; 3 turns per scene; meters 19-62; context 2k-16k; model 4.4 GB.
- People: one roleplayer, phone at night or desktop for long sessions.
- Jobs: reply to the scene (most frequent); switch persona preset; apply/tune a sampler preset.
- Own things: the forge-spark mark, persona sigils, bond track, scene state rail, "Voice" sampler summary.

## Screens + one question + one finding
- Chronicle: "What happens next in this scene?" Biggest = conversation. Finding = bond tier and scene state. Main job = reply (composer), one click.
- Personas: "Who do I play as?" Biggest = 6 preset cards. Job = enter chronicle.
- Engine: "How should the model speak?" Biggest = 3 sampler presets. Job = apply one. Finding = active preset + values.
- Data: no charts. Meters are the data marks.

## Face + signature
Face: literary serif prose on warm near-black, candlelit brass on the meters.
Signature element: the **bond track** — four named tiers with the current tier marked, plus progress to the next. Only this product has it.
Second signature: per-persona line sigils (sword/key/sun/dagger/leaf/lute).

## Blocks
- Chronicle: shell (sidebar + 64 top bar), chat header, message list, quick-action chips, composer, rail (Scene, Bond, Trust/Tension, Satchel, Story so far, Voice preset).
- Personas: page head, 3x2 preset grid, each card = sigil/name/archetype, scene one-liner, bond mini track, enter action.
- Engine: page head, Model section (label col + panel), Sampler presets section (3 tiles + 4 sliders + context segments + reset/custom state).

## Layout math
1440: sidebar 210 + canvas 1230; gutters 29 -> 1172 = chat 838 + 14 + rail 320.
Personas 1172 = 3 x 381 + 2 x 14. Engine 1172 = label 420 + 24 + panel 728.
1024: no sidebar, gutters 20 -> 984; personas 2 x 485 + 14. 390: gutters 16 -> 358; 1 col.

## Copy / data
All sample personas, scenes, dialogue and sampler values are in `data.js`. Replies after send are scripted prototype lines; stated in the sidebar footer and final report. Meters update from the persona's delta and clamp 0-100. Bond tier derives from affection. Persistence: localStorage.

## Final critique (round 3)

ROUND 3
Seen in one second: a candlelit dark-fantasy roleplay chronicle, with a serif scene and a four-tier bond track in the margin.
Idea (one sentence): The scene reads like a book while the relationship is a visible, four-tier bond, and the model's voice is one of three named presets.
Live thing: send a line and watch the reply and the bond/meters move; switch persona presets; apply a sampler preset.
Layout words by section: chronicle = reading column + fixed state rail / personas = 3x2 peer roster / engine = label-and-panel settings.
Scores: design 8.0 · usability 8.5 · creativity 8.0 · content 9.0 -> overall 8.25.
Caps applied: none. The app-screens chapter exempts app screens from the page picture, motion and live-element caps.

Seven app-screen answers:
1. The chronicle's question is answered by the conversation, with the bond 62/100 as the lead figure; the roster's grid and the engine's preset tiles lead their screens.
2. All three views use the 1172px canvas and the 420 + 24 + 728 engine split; the inspector reports no ragged rows or card voids.
3. The accent is on data and selection only (bond, affection, active sigil, selected preset). The primary actions are inverted parchment. The serif prose and warm ground carry the face.
4. Bond 62, trust 38 and tension 44 share their bars; all "to next tier" figures recompute from 25/50/75. Preset summary, sliders and selected tile agree. Roster counts (3 women, 2 men, 1 nonbinary) and six presets check out.
5. No zero or missing values. The disabled send state is explicit; hidden custom row stays hidden.
6. No charts or legends. The bond tier labels sit under their own nodes; no collisions.
7. The phone folds the sidebar to a 3-item bottom bar and the rail to a three-meter HUD; each screen still answers its question.

Residual issues (none blocking):
1. The Engine's label column ends above the sampler panel's foot, leaving quiet ground lower-left. It is within the settings pattern; splitting presets and generation into two rows is the next improvement.
2. At 1440 the top bar's middle is quiet; it carries the on-device status at the left and the model scope at the right. No search or save control exists in this prototype.
3. The phone chronicle opens on the latest exchange, so the first visible line can be the tail of the previous turn. This is deliberate chat behavior; one swipe up reads the full opening.

## Game UI/UX pass

- Strategy: anchors/containers; 1440 reference (1172 content); above 1440 the frame widens and the content column stays centered at the reference width; 1100 folds the sidebar to the bottom bar; 640 folds the rail to the HUD.
- Safe area: top and bottom env() insets.
- Focus: every view has an initial control (chip / active persona / active preset); Tab native; gamepad spatial d-pad and left-stick focus; A activates; B or Escape pops to the Chronicle hub; left/right adjusts a focused slider; explicit `.gamepad-focus` ring; focusin/focusout keep one ring.
- Screen flow: Chronicle hub, Personas and Engine pushed; hash routing.
- HUD is event-driven; no per-frame game-state polling. Gamepad input polling runs only while a pad is connected.
- Verified: game-test.mjs with a simulated standard-mapping pad (connect, focus, A insert, A send, d-pad, B, slider), keyboard view-change focus, Escape back; no console errors. 1920 screenshot keeps the 1440 composition. Physical pad not available.

## Game AI pass

- Director: bond tier is the FSM state; player intent classifier (intimate/guard/aid/probe/neutral); two-tone reply utility over tier, intent, trust/tension, anti-repeat; intent delta feeds the meters.
- Verified: Lyra intimate -> open reply, bond 62 -> 64, tension 44 -> 45; Aldric guard -> guarded reply, bond 34 -> 35, trust 41 -> 42. Gamepad-injected "*Take his hand*" at Aldric -> open reply, showing stateful selection rather than cycling.
- Production mapping: intent/tone feeds PromptBuilder; the LLM writes text. No steering/pathfinding for a chat-only app.
- The replies remain scripted sample lines.

## RPG, character sheet and persistence pass

- Character sheet: 6 class presets; editable name, race, background, six ability scores; derived HP/AC/speed/prof/level/XP, saves, skills, initiative, passive; gold, pack, use, long rest; class note and campaign premise.
- Health loop: story failures damage HP after armour reduction; potions heal and are labelled "Full" at max HP; long rest restores; 0 HP is Downed, Send disabled and the composer points to the sheet.
- Story director: per-persona hazard and bond beats; intent picks the beat; d20 + ability mod + class proficiency vs beat DC + preset story DC; natural 20/1; success gives XP/gold/loot/trust/progress, failure gives damage/tension; three successes advance the objective. Presets add DC/damage/reward and a prose flavour line.
- Persistence: save v2 stores character, chats (including scene blocks), meters, story/objectives, last reply, persona and preset. The old v1 save migrates with a default character.
- Verified: rpg-test.mjs - Fighter failed the glyph (HP 7/12), potion healed to 12, Rogue respec 9/9 with DEX 18 (+4, AC 15), Strict lowered DC to 12, rest healed, reload kept name/class/HP/scenes/story/preset, Wizard INT 18 succeeded (22 vs DC 12), gained XP/gold/Glyph key and reached 1/3. Game test kept all pad/keyboard focus checks and added Character class-preset focus.
- Inspector: Chronicle, Character, Personas, Engine all 0 FAIL / 0 WARN at 1440, 768, 390.
- Design caveat: the story beats are authored fragments composed by the director, not LLM prose. The LLM integration would take the structured beat/check/outcome and write the text.

## Story campaign + PRD pass

- Reworked the game model from per-persona scenes to: player character sheet -> companion -> story (prebuilt/create/import) -> storyboard (goal, quests, key items, locations) -> gated progress -> completed world flag -> free play.
- The Stories screen shows the active story's goal, quest list (descriptions with what/where), key-item checklist, story status/progress, catalog for switching, builder and JSON import.
- Story runtime: the current quest's key item must be found at its `findLocation` (ability check, character sheet + class proficiency vs preset-modified DC), then used at its `useLocation`; free actions delay but do not advance; the final use sets `status: completed`, closes the quest list and freezes story effects. Restart resets the story only; switch/resume preserves each story's chat, bond, quests, key items and flags.
- Persistence v3 stores character + stories + activeStoryId; migrates v2; keeps a last-good backup. The v2 save migration was tested.
- Verified: The Gilded Archive completed in 12 actions with the Wizard, all three key items; post-completion action changed only chat (bond 73, quests 3/3, scenes unchanged); delay action changed only chat/bond (quests 0/3); restart reset quests/keys; ashen-keep switched without completing; custom The Sunken Bell (Fen, wood pack) and imported The Lantern Road (Mira, 2 quests) created; reload kept 4 stories and the active import; corrupt primary fell back to backup; v2 migrated to v3.
- Inspector after the change: Chronicle, Stories, Character, Companions, Engine all 0 FAIL / 0 WARN at 1440, 768, 390.
- PRD updated: new 3.6 (character/companion/story), 3.7 storyboard JSON contract, PlayerCharacter/Story/Quest/KeyItem schema, 4.2 prototype note, roadmap and story KPIs.
- Limit: the prototype storyboard generator is deterministic from six setting packs; the on-device LLM generation is specified but not wired. Import accepts the production JSON contract.

## Companion rename, wizard and shell pass

- Renamed the game feature from persona to companion across data, UI, styles, tests, README and PRD. The product name PersonaForge and the research section "User Personas" stay.
- Custom companions: creator (name, pronouns, archetype, sigil, scenario, location, outfit, mood, welcome, guarded/open replies) and JSON import; saved in save v4; selectable in the wizard and the roster.
- Setup wizard: Story → Character → Companion → Begin. Prebuilt stories lock their designed companion; create/import choose any companion. Review restates story, sheet and companion, then starts/resumes.
- Shell rework: the sidebar is campaign-scoped. Campaign card (story, companion, progress, Chronicle/Sheet links), New campaign, Chronicle, Story, Companions, Engine. Character is no longer a top-level destination because the sheet belongs to campaign setup and is shared; it stays one click from the campaign block, the Chronicle header and wizard step 2.
- Story screen is now the campaign manager; the inline builder/import moved into the wizard.
- Verified: setup-test.mjs (prebuilt fixed companion, shared sheet, custom story + companion, custom voice, companion import, story import, switch, restart, reload, v3→v4). Story test and gamepad test updated for the wizard; companion dialog traps focus for gamepad and B closes it.
- Inspector: Chronicle, Setup, Story, Character, Companions and Engine 0 FAIL / 0 WARN at 1440, 768, 390. Lint 0/0.
- Limit: custom companions cannot yet be edited/deleted; PNG card metadata is production scope. The wizard's create path uses the same deterministic setting packs as before.
