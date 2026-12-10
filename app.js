(function () {
  "use strict";

  const LS_KEY = "personaforge.prototype.v1";
  const LS_BACKUP_KEY = LS_KEY + ".bak";
  const SAVE_VERSION = 4;
  const SLIDERS = [
    { key: "temperature", label: "Temperature", min: 0.1, max: 1.5, step: 0.01, format: (v) => v.toFixed(2) },
    { key: "minP", label: "Min-P", min: 0, max: 0.2, step: 0.01, format: (v) => v.toFixed(2) },
    { key: "topP", label: "Top-P", min: 0.5, max: 1, step: 0.01, format: (v) => v.toFixed(2) },
    { key: "repeat", label: "Repeat penalty", min: 1, max: 1.3, step: 0.01, format: (v) => v.toFixed(2) },
  ];
  const VIEWS = ["chronicle", "setup", "stories", "character", "companions", "engine"];

  const state = {
    character: null,
    companions: [],
    stories: [],
    activeStoryId: null,
    presetId: "creative",
    lastPreset: "creative",
    values: { ...PRESETS.find((p) => p.id === "creative").values },
    pending: new Set(),
    lastViewedStory: null,
  };

  const setup = {
    step: 0,
    source: "prebuilt",
    templateId: STORY_TEMPLATES[0].id,
    title: "",
    premise: "",
    goal: "",
    setting: "vault",
    companionId: null,
    importData: null,
    error: "",
  };
  let companionDialogFrom = null;

  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

  const els = {
    chatSigil: $("#chat-sigil"),
    chatTitle: $("#chat-title"),
    chatSub: $("#chat-sub"),
    chatMeta: $("#chat-meta"),
    chatStatus: $("#chat-status"),
    selfSigil: $("#self-sigil"),
    selfName: $("#self-name"),
    selfHp: $("#self-hp"),
    selfHpFill: $("#self-hp-fill"),
    selfAc: $("#self-ac"),
    classPresets: $("#class-presets"),
    charName: $("#char-name"),
    charRace: $("#char-race"),
    charBackground: $("#char-background"),
    sheetSigil: $("#sheet-sigil"),
    sheetClassLine: $("#sheet-class-line"),
    sheetHp: $("#sheet-hp"),
    sheetHpFill: $("#sheet-hp-fill"),
    sheetAc: $("#sheet-ac"),
    sheetProf: $("#sheet-prof"),
    sheetLevel: $("#sheet-level"),
    sheetXp: $("#sheet-xp"),
    abilities: $("#abilities"),
    sheetDerived: $("#sheet-derived"),
    pack: $("#pack"),
    campaign: $("#campaign"),
    rest: $("#rest"),
    messages: $("#messages"),
    chips: $("#chips"),
    input: $("#input"),
    send: $("#send"),
    compose: $("#compose"),
    hud: $("#mobile-hud"),
    rail: $("#rail"),
    companionGrid: $("#companion-grid"),
    companionsNote: $("#companions-note"),
    storyActive: $("#story-active"),
    storyCatalog: $("#story-catalog"),
    presetGrid: $("#preset-grid"),
    presetSummary: $("#preset-summary"),
    customRow: $("#custom-row"),
    resetPreset: $("#reset-preset"),
    fields: $("#fields"),
    sideStoryTitle: $("#side-story-title"),
    sideStoryMeta: $("#side-story-meta"),
    sideEnter: $("#side-enter"),
    sideFoot: $("#side-foot"),
    setupSteps: $("#setup-steps"),
    setupBody: $("#setup-body"),
    setupBack: $("#setup-back"),
    setupNext: $("#setup-next"),
    companionDialog: $("#companion-dialog"),
    companionForm: $("#companion-form"),
    companionError: $("#companion-error"),
    companionImport: $("#companion-import"),
    companionImportError: $("#companion-import-error"),
  };

  function esc(value) {
    return String(value).replace(/[&<>"']/g, (c) => ({
      "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
    }[c]));
  }

  function prose(value) {
    return esc(value)
      .replace(/\*([^*]+)\*/g, "<em>$1</em>")
      .replace(/\n/g, "<br>");
  }

  function sigil(name) {
    return `<svg aria-hidden="true"><use href="#sigil-${esc(name)}"/></svg>`;
  }

  function allCompanions() {
    return COMPANIONS.concat(state.companions);
  }

  function companionById(id) {
    return allCompanions().find((companion) => companion.id === id) || COMPANIONS[0];
  }

  const DEFAULT_VOICE = {
    welcome: "*They take the road beside you.* \"Then we go together.\"",
    guarded: "\"A fine plan. Until it isn't.\"",
    open: "\"You make the impossible sound possible.\"",
  };

  function companionVoice(companion) {
    return COMPANION_VOICE[companion.id] || companion.voice || DEFAULT_VOICE;
  }

  function presetById(id) {
    return PRESETS.find((p) => p.id === id) || PRESETS[1];
  }

  function activeStory() {
    return state.stories.find((story) => story.id === state.activeStoryId) || null;
  }

  function storyById(id) {
    return state.stories.find((story) => story.id === id) || null;
  }

  function templateById(id) {
    return STORY_TEMPLATES.find((template) => template.id === id) || null;
  }

  function storyCompanion(story = activeStory()) {
    return story ? companionById(story.companionId) : COMPANIONS[0];
  }

  function shortName(companion) {
    return companion.name.replace(/^(Ser|Brother|Sister|Lady|Lord)\s+/, "").split(" ")[0];
  }

  function possessive(companion) {
    const subject = companion.pronouns.split("/")[0];
    return subject === "he" ? "his" : subject === "she" ? "her" : "their";
  }

  function tierIndex(affection) {
    let index = 0;
    BOND_TIERS.forEach((tier, i) => { if (affection >= tier.min) index = i; });
    return index;
  }

  function clampMeter(n) {
    return Math.max(0, Math.min(100, Math.round(n)));
  }

  function storyLastTurn(story = activeStory()) {
    if (!story) return 0;
    const turns = story.chat.map((entry) => entry.turn).filter((n) => Number.isFinite(n));
    return turns.length ? Math.max(...turns) : 0;
  }

  function currentQuest(story = activeStory()) {
    return story && story.quests[story.questIndex] ? story.quests[story.questIndex] : null;
  }

  function baseMeters(companion) {
    return { affection: companion.affection, trust: companion.trust, tension: companion.tension };
  }

  /* Companion director: the bond tier is the FSM state; the reply tone is a two-candidate
     utility over tier, player intent, trust/tension and anti-repeat. In production the winning
     intent/tone feeds PromptBuilder and the LLM writes the line. Chat-only app: no steering
     or pathfinding layer applies. */
  const INTENT_RULES = [
    ["intimate", /\b(hand|close|touch|stay|together|dance|arm|kiss|hold|lean|warm)\b/i],
    ["guard", /\b(draw|weapon|blade|scan|watch|listen|threat|leave|run|hide|suspicious|study|inspect|search)\b/i],
    ["aid", /\b(help|heal|open|tend|protect|save|give|share|follow|take)\b/i],
    ["probe", /\b(ask|why|what|who|where|how|tell|know|wonder)\b|\?/i],
  ];

  function classifyIntent(text) {
    for (const [name, pattern] of INTENT_RULES) {
      if (pattern.test(text)) return name;
    }
    return "neutral";
  }

  function decideReply(companion, text, meters, replies, tones, last) {
    const intent = classifyIntent(text);
    const tier = tierIndex(meters.affection);
    const scores = replies.map((reply, index) => {
      const open = (tones[index] || "guarded") === "open";
      let score = open ? tier * 1.2 : (BOND_TIERS.length - 1 - tier) * 1.2;
      score += open ? meters.affection / 60 : meters.tension / 60;
      score += open ? (meters.trust > 40 ? 1 : 0) : (meters.trust < 40 ? 1 : 0);
      if (intent === "intimate") score += open ? 2.5 : -1;
      if (intent === "guard") score += open ? -1.5 : 2.5;
      if (intent === "aid") score += open ? 2 : 0;
      if (intent === "probe") score += open ? (meters.trust > 40 ? 1.5 : 0.5) : 0.5;
      if (index === last) score -= 1.6;
      return score;
    });
    return { intent, index: scores[0] >= scores[1] ? 0 : 1 };
  }

  function intentDelta(intent, meters) {
    if (intent === "intimate") {
      return tierIndex(meters.affection) >= 2
        ? { affection: 1, trust: 0, tension: 0 }
        : { affection: 0, trust: 0, tension: 1 };
    }
    if (intent === "aid") return { affection: 0, trust: 1, tension: -1 };
    if (intent === "guard") return { affection: 0, trust: 0, tension: 1 };
    if (intent === "probe") return { affection: 0, trust: 1, tension: 0 };
    return { affection: 0, trust: 0, tension: 0 };
  }

  console.assert(classifyIntent("*Take his hand*") === "intimate", "intent self-check: intimate");
  console.assert(classifyIntent("*Draw your weapon*") === "guard", "intent self-check: guard");
  console.assert(classifyIntent("Tell me what you know.") === "probe", "intent self-check: probe");
  console.assert(decideReply(COMPANIONS[0], "*Draw your weapon*", { affection: 20, trust: 20, tension: 60 }, COMPANIONS[0].replies, COMPANIONS[0].replyTones, null).index === 0, "director self-check: guarded");
  console.assert(decideReply(COMPANIONS[1], "*Take his hand*", { affection: 80, trust: 60, tension: 20 }, COMPANIONS[1].replies, COMPANIONS[1].replyTones, null).index === 1, "director self-check: open");

  /* ---------- Player character ---------- */

  function classPresetById(id) {
    return CLASS_PRESETS.find((cls) => cls.id === id) || CLASS_PRESETS[0];
  }

  function currentClass() {
    return classPresetById(state.character ? state.character.classId : CLASS_PRESETS[0].id);
  }

  function abilityMod(score) {
    return Math.floor((Number(score) - 10) / 2);
  }

  function fmtMod(value) {
    return value >= 0 ? `+${value}` : String(value);
  }

  function levelFor(xp) {
    return 1 + Math.floor(Math.max(0, Number(xp) || 0) / 10);
  }

  function proficiencyFor(level) {
    return 2 + Math.floor((level - 1) / 4);
  }

  function maxHpFor(character) {
    const cls = classPresetById(character.classId);
    return Math.max(1, cls.hitDie + abilityMod(character.abilities.CON) + 5 * (levelFor(character.xp) - 1));
  }

  function acFor(character) {
    const cls = classPresetById(character.classId);
    return cls.armorBase + Math.min(abilityMod(character.abilities.DEX), cls.dexCap);
  }

  function startingInventory(cls) {
    return cls.kit.map((entry) => ({ ...entry }));
  }

  function defaultCharacter() {
    const cls = CLASS_PRESETS[0];
    const character = {
      name: "Rowan Vale",
      classId: cls.id,
      race: "Human",
      background: "Soldier",
      xp: 0,
      gold: 12,
      abilities: { ...cls.abilities },
      inventory: startingInventory(cls),
      hp: 0,
    };
    character.hp = maxHpFor(character);
    return character;
  }

  function ensureCharacter(raw) {
    if (!raw || typeof raw !== "object") return defaultCharacter();
    const cls = CLASS_PRESETS.some((c) => c.id === raw.classId) ? classPresetById(raw.classId) : CLASS_PRESETS[0];
    const character = {
      name: String(raw.name || "Rowan Vale").slice(0, 40),
      classId: cls.id,
      race: RACES.includes(raw.race) ? raw.race : "Human",
      background: BACKGROUNDS.includes(raw.background) ? raw.background : "Soldier",
      xp: Math.max(0, Math.round(Number(raw.xp) || 0)),
      gold: Math.max(0, Math.round(Number(raw.gold) || 0)),
      abilities: { ...cls.abilities },
      inventory: [],
      hp: 0,
    };
    if (raw.abilities) {
      ABILITY_KEYS.forEach((key) => {
        const n = Number(raw.abilities[key]);
        if (Number.isFinite(n)) character.abilities[key] = Math.max(3, Math.min(18, Math.round(n)));
      });
    }
    const inventory = new Map();
    (Array.isArray(raw.inventory) ? raw.inventory : []).forEach((entry) => {
      if (!entry || !ITEMS[entry.id]) return;
      inventory.set(entry.id, Math.max(1, Math.min(99, Math.round(Number(entry.qty) || 1))));
    });
    character.inventory = inventory.size
      ? Array.from(inventory, ([id, qty]) => ({ id, qty }))
      : startingInventory(cls);
    const max = maxHpFor(character);
    const hp = Number(raw.hp);
    character.hp = Number.isFinite(hp) ? Math.max(0, Math.min(max, Math.round(hp))) : max;
    return character;
  }

  function hashString(value) {
    let hash = 2166136261;
    for (let i = 0; i < value.length; i += 1) {
      hash ^= value.charCodeAt(i);
      hash = Math.imul(hash, 16777619);
    }
    return hash >>> 0;
  }

  function rollD20(seed) {
    let t = hashString(seed) >>> 0;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return Math.floor((((t ^ (t >>> 14)) >>> 0) / 4294967296) * 20) + 1;
  }

  function storyOpeningChat(story) {
    const companion = companionById(story.companionId);
    if (story.opening === "home" && companion.turns.length) {
      return companion.turns.map((turn) => ({ ...turn }));
    }
    const voice = companionVoice(companion);
    return [
      { who: "scene", title: story.title, text: story.premise, check: "", effects: "" },
      { who: "them", turn: 1, text: voice.welcome },
    ];
  }

  function createStoryInstance(config) {
    const companion = companionById(config.companionId);
    const pack = SETTING_PACKS[config.setting] || SETTING_PACKS.vault;
    const home = config.opening === "home";
    const start = config.startLocation || (home ? pack.quests[0].findLocation : pack.start);
    const story = {
      id: config.id,
      templateId: config.templateId || null,
      title: config.title,
      premise: config.premise,
      goal: config.goal,
      setting: config.setting,
      companionId: companion.id,
      prebuilt: !!config.prebuilt,
      opening: config.opening || "custom",
      createdAt: Date.now(),
      updatedAt: Date.now(),
      quests: (config.quests || pack.quests).map((quest, index) => ({
        ...quest,
        status: index === 0 ? "active" : "pending",
        step: "find",
      })),
      keyItems: (config.keyItems || pack.items).map((item) => ({ ...item, acquired: false })),
      questIndex: 0,
      location: start,
      startLocation: start,
      chat: [],
      meters: baseMeters(companion),
      status: "active",
      completedAt: null,
      lastReply: null,
      flags: {},
    };
    story.chat = storyOpeningChat(story);
    return story;
  }

  function ensureStories() {
    if (!state.stories.length) {
      const template = STORY_TEMPLATES[0];
      const story = createStoryInstance({
        id: template.id,
        templateId: template.id,
        title: template.title,
        premise: template.premise,
        goal: template.goal,
        setting: template.setting,
        companionId: template.companionId,
        prebuilt: true,
        opening: "home",
      });
      state.stories.push(story);
      state.activeStoryId = story.id;
    }
    if (!activeStory()) state.activeStoryId = state.stories[0] ? state.stories[0].id : null;
  }

  function startTemplate(templateId) {
    const template = templateById(templateId);
    if (!template) return null;
    let story = state.stories.find((entry) => entry.templateId === templateId);
    if (!story) {
      story = createStoryInstance({
        id: template.id,
        templateId: template.id,
        title: template.title,
        premise: template.premise,
        goal: template.goal,
        setting: template.setting,
        companionId: template.companionId,
        prebuilt: true,
        opening: "home",
      });
      state.stories.push(story);
    }
    state.activeStoryId = story.id;
    story.updatedAt = Date.now();
    persist();
    renderStories();
    return story;
  }

  function setActiveStory(id) {
    if (!storyById(id)) return;
    state.activeStoryId = id;
    persist();
    renderStories();
  }

  function createCustomStory(data) {
    const pack = SETTING_PACKS[data.setting];
    if (!pack) return null;
    const id = `story-${Date.now().toString(36)}-${Math.floor(Math.random() * 1000)}`;
    const story = createStoryInstance({
      id,
      title: data.title,
      premise: data.premise,
      goal: data.goal,
      setting: data.setting,
      companionId: data.companionId,
      prebuilt: false,
      opening: "custom",
    });
    state.stories.push(story);
    state.activeStoryId = id;
    persist();
    renderStories();
    return story;
  }

  function importStory(data, companionId) {
    if (!data || typeof data !== "object") throw new Error("Story file must be a JSON object.");
    const title = String(data.title || "").trim();
    const premise = String(data.premise || "").trim();
    const goal = String(data.goal || "").trim();
    const sourceQuests = Array.isArray(data.quests) ? data.quests : [];
    if (!title || !premise || !goal) throw new Error("Story needs a title, premise and goal.");
    if (!sourceQuests.length) throw new Error("Story needs at least one quest.");
    const setting = SETTING_PACKS[data.setting] ? data.setting : "vault";
    const keyItems = [];
    const quests = sourceQuests.slice(0, 4).map((quest, index) => {
      const keyName = String(quest.keyItem || quest.keyItemName || `Key of ${title}`);
      const keyId = `import-${Date.now()}-${index}`;
      keyItems.push({
        id: keyId,
        name: keyName,
        location: String(quest.findLocation || "The first place"),
        description: String(quest.keyItemDescription || ""),
      });
      return {
        id: `import-q-${Date.now()}-${index}`,
        title: String(quest.title || `Quest ${index + 1}`),
        description: String(quest.description || `Find the ${keyName} at ${quest.findLocation || "the first place"}.`),
        findLocation: String(quest.findLocation || "The first place"),
        keyItemId: keyId,
        useLocation: String(quest.useLocation || "The final place"),
        ability: ABILITY_KEYS.includes(quest.ability) ? quest.ability : "WIS",
        dc: Number.isFinite(Number(quest.dc)) ? Math.max(6, Math.min(24, Math.round(Number(quest.dc)))) : 13,
        damage: Number.isFinite(Number(quest.damage)) ? Math.max(0, Math.round(Number(quest.damage))) : 4,
        reward: {
          xp: Number.isFinite(Number(quest.xp)) ? Math.max(1, Math.round(Number(quest.xp))) : 2,
          gold: Number.isFinite(Number(quest.gold)) ? Math.max(0, Math.round(Number(quest.gold))) : 5,
        },
        findSuccess: String(quest.findSuccess || `You find the ${keyName}.`),
        findFail: String(quest.findFail || `The ${keyName} stays out of reach.`),
        useSuccess: String(quest.useSuccess || `You use the ${keyName} at ${quest.useLocation || "the final place"}.`),
      };
    });
    const story = createStoryInstance({
      id: `story-import-${Date.now()}`,
      title,
      premise,
      goal,
      setting,
      companionId: companionId || COMPANIONS[0].id,
      prebuilt: false,
      opening: "custom",
      quests,
      keyItems,
      startLocation: String(data.startLocation || quests[0].findLocation),
    });
    state.stories.push(story);
    state.activeStoryId = story.id;
    persist();
    renderStories();
    return story;
  }

  function restartStory(id) {
    const story = storyById(id);
    if (!story) return;
    story.quests.forEach((quest, index) => {
      quest.status = index === 0 ? "active" : "pending";
      quest.step = "find";
    });
    story.keyItems.forEach((item) => { item.acquired = false; });
    story.questIndex = 0;
    story.location = story.startLocation;
    story.chat = storyOpeningChat(story);
    story.meters = baseMeters(storyCompanion(story));
    story.status = "active";
    story.completedAt = null;
    story.lastReply = null;
    story.flags = {};
    story.updatedAt = Date.now();
    state.pending.delete(id);
    persist();
    renderStories();
  }

  function withArticle(name) {
    return /^the\s/i.test(name) ? name : `the ${name}`;
  }

  function storyChips(story = activeStory()) {
    if (!story) return [];
    const companion = storyCompanion(story);
    if (story.status === "completed") {
      return story.opening === "home" ? companion.quick : FREE_CHIPS;
    }
    const quest = currentQuest(story);
    if (!quest) return [];
    const keyItem = story.keyItems.find((item) => item.id === quest.keyItemId);
    if (!keyItem) return [];
    const action = quest.step === "use"
      ? (story.location === quest.useLocation ? `*Use ${withArticle(keyItem.name)} at ${quest.useLocation}*` : `*Travel to ${quest.useLocation}*`)
      : (story.location === quest.findLocation ? `*Search ${quest.findLocation} for ${withArticle(keyItem.name)}*` : `*Travel to ${quest.findLocation}*`);
    return [action, `*Ask ${shortName(companion)} about ${quest.title}*`];
  }

  function targetLocationIn(text, story) {
    const quest = currentQuest(story);
    if (!quest) return null;
    const locations = [quest.findLocation, quest.useLocation, story.startLocation, ...story.keyItems.map((item) => item.location)];
    const lower = text.toLowerCase();
    return locations.find((location) => location && lower.includes(location.toLowerCase())) || null;
  }

  function parseStoryAction(text) {
    const lower = text.toLowerCase();
    if (/\b(use|give|offer|place|insert|open|deliver|return with)\b/.test(lower)) return "use";
    if (/\b(search|look for|look around|find|take|grab|steal|claim|retrieve|dig)\b/.test(lower)) return "search";
    if (/\b(travel|go to|head to|walk to|ride to|enter|return to|make for|arrive at)\b/.test(lower)) return "travel";
    return "other";
  }

  function checkScene(ability, roll, mod, prof, dc, success) {
    return `${ability} check · d20 ${roll} + ${mod}${prof ? ` + ${prof} prof` : ""} = ${roll + mod + prof} vs DC ${dc} · ${success ? "success" : "failure"}`;
  }

  function resolveStoryAction(story, character, preset, text, playerTurn) {
    if (!story || story.status === "completed") return null;
    const quest = currentQuest(story);
    if (!quest) return null;
    const action = parseStoryAction(text);
    const keyItem = story.keyItems.find((item) => item.id === quest.keyItemId);
    if (!keyItem) return null;
    const flavor = preset.story && preset.story.flavor ? `${preset.story.flavor} ` : "";

    if (action === "travel") {
      const destination = targetLocationIn(text, story);
      if (!destination || destination === story.location) return null;
      story.location = destination;
      story.updatedAt = Date.now();
      return { scene: { title: "On the way", text: `You make your way to ${destination}.`, check: "", effects: `Location: ${destination}` } };
    }

    if (action === "search" && quest.step === "find" && story.location === quest.findLocation && !keyItem.acquired) {
      const level = levelFor(character.xp);
      const mod = abilityMod(character.abilities[quest.ability]);
      const prof = quest.ability === currentClass().primary ? proficiencyFor(level) : 0;
      const dc = quest.dc + (preset.story ? preset.story.dc : 0);
      const roll = rollD20(`${story.id}|${character.name || "wanderer"}|${quest.id}|${playerTurn}|find`);
      const total = roll + mod + prof;
      const success = roll === 20 ? true : roll === 1 ? false : total >= dc;
      const check = checkScene(quest.ability, roll, mod, prof, dc, success);
      if (success) {
        keyItem.acquired = true;
        quest.step = "use";
        story.meters.trust = clampMeter(story.meters.trust + 1);
        const xp = Math.max(1, quest.reward.xp + (preset.story ? preset.story.reward : 0));
        const gold = Math.max(0, quest.reward.gold + (preset.story ? preset.story.reward * 2 : 0));
        character.xp += xp;
        character.gold += gold;
        const levelUp = levelFor(character.xp) > level;
        if (levelUp) character.hp = Math.min(maxHpFor(character), character.hp + 5);
        story.updatedAt = Date.now();
        const effects = [`Key item: ${keyItem.name}`, `XP +${xp}`];
        if (gold) effects.push(`Gold +${gold}`);
        if (levelUp) effects.push(`Level ${levelFor(character.xp)}`);
        effects.push(`Use it at ${quest.useLocation}`);
        return { scene: { title: quest.title, text: `${flavor}${quest.findSuccess}`, check, effects: effects.join(" · ") } };
      }
      const armor = Math.max(0, Math.floor((acFor(character) - 12) / 4));
      const damage = Math.max(0, quest.damage + (preset.story ? preset.story.damage : 0) - armor);
      character.hp = Math.max(0, character.hp - damage);
      story.meters.tension = clampMeter(story.meters.tension + 2);
      story.updatedAt = Date.now();
      const effects = [];
      if (damage) effects.push(`HP −${damage}`);
      effects.push("Tension +2");
      if (character.hp <= 0) effects.push("Downed");
      effects.push("Try again when you are ready");
      return { scene: { title: quest.title, text: `${flavor}${quest.findFail}`, check, effects: effects.join(" · ") } };
    }

    if (action === "use" && quest.step === "use" && story.location === quest.useLocation && keyItem.acquired) {
      quest.status = "complete";
      quest.step = "done";
      const xp = Math.max(1, quest.reward.xp + (preset.story ? preset.story.reward : 0));
      const gold = Math.max(0, quest.reward.gold + (preset.story ? preset.story.reward * 2 : 0));
      const levelBefore = levelFor(character.xp);
      character.xp += xp;
      character.gold += gold;
      story.meters.trust = clampMeter(story.meters.trust + 1);
      story.questIndex += 1;
      const next = story.quests[story.questIndex];
      if (levelFor(character.xp) > levelBefore) character.hp = Math.min(maxHpFor(character), character.hp + 5);
      const effects = [`XP +${xp}`];
      if (gold) effects.push(`Gold +${gold}`);
      effects.push(`Key item: ${keyItem.name}`);
      if (next) {
        next.status = "active";
        next.step = "find";
        effects.push(`Next quest: ${next.title}`, `Find it at ${next.findLocation}`);
        story.updatedAt = Date.now();
        return {
          scene: {
            title: quest.title,
            text: `${flavor}${quest.useSuccess} ${next.description}`,
            check: `Key item used · ${keyItem.name}`,
            effects: effects.join(" · "),
          },
        };
      }
      story.status = "completed";
      story.completedAt = Date.now();
      story.quests.forEach((entry) => { entry.status = "complete"; });
      story.updatedAt = Date.now();
      effects.push("Story complete", "World flag: completed");
      return {
        scene: {
          title: "The story ends",
          text: `${flavor}${quest.useSuccess} The goal is met: ${story.goal}`,
          check: `Key item used · ${keyItem.name}`,
          effects: effects.join(" · "),
        },
      };
    }

    return null;
  }

  console.assert(rollD20("seed") >= 1 && rollD20("seed") <= 20, "story roll self-check");
  console.assert(CLASS_PRESETS.every((cls) => maxHpFor({ classId: cls.id, abilities: cls.abilities, xp: 0 }) >= 1), "class hp self-check");
  console.assert(parseStoryAction("*Travel to the lower vault*") === "travel", "story travel parser");
  console.assert(parseStoryAction("*Search the lower vault for the Moonstone Seal*") === "search", "story search parser");
  console.assert(parseStoryAction("*Use the Moonstone Seal at the astral door*") === "use", "story use parser");

  function valuesEqual(a, b) {
    return (
      Math.abs(a.temperature - b.temperature) < 0.0001 &&
      Math.abs(a.minP - b.minP) < 0.0001 &&
      Math.abs(a.topP - b.topP) < 0.0001 &&
      Math.abs(a.repeat - b.repeat) < 0.0001 &&
      a.context === b.context
    );
  }

  function matchingPreset() {
    return PRESETS.find((preset) => valuesEqual(preset.values, state.values));
  }

  function recomputePreset() {
    const match = matchingPreset();
    if (match) {
      state.presetId = match.id;
      state.lastPreset = match.id;
    } else {
      state.presetId = "custom";
    }
  }

  function sanitizeValues(raw) {
    const base = { ...presetById("creative").values };
    if (!raw || typeof raw !== "object") return base;
    SLIDERS.forEach((slider) => {
      const n = Number(raw[slider.key]);
      if (Number.isFinite(n)) {
        base[slider.key] = Math.min(slider.max, Math.max(slider.min, n));
      }
    });
    const context = Number(raw.context);
    if (CONTEXT_OPTIONS.includes(context)) base.context = context;
    return base;
  }

  function companionText(value, max, fallback) {
    const text = String(value || "").trim().slice(0, max);
    return text || fallback;
  }

  function sanitizeCompanion(raw, index) {
    if (!raw || typeof raw !== "object") return null;
    const name = companionText(raw.name, 40, "");
    if (!name) return null;
    const voiceRaw = raw.voice && typeof raw.voice === "object" ? raw.voice : {};
    const scenario = companionText(raw.scenario || raw.story, 300, `${name} keeps their own counsel.`);
    const voice = {
      welcome: companionText(voiceRaw.welcome || raw.welcome, 400, `*${name} falls in beside you.* "Then we go together."`),
      guarded: companionText(voiceRaw.guarded || raw.guarded, 400, `*${name} weighs your words.* "A fine plan. Until it isn't."`),
      open: companionText(voiceRaw.open || raw.open, 400, `*${name} almost smiles.* "You make the impossible sound possible."`),
    };
    let id = String(raw.id || "").trim();
    if (!/^custom-[a-z0-9-]{3,}$/.test(id)) {
      id = `custom-${Date.now().toString(36)}-${index == null ? Math.floor(Math.random() * 1000) : index}`;
    }
    const bond = (value, fallback) => Number.isFinite(Number(value)) ? clampMeter(Number(value)) : fallback;
    const quick = Array.isArray(raw.quick) && raw.quick.length === 3
      ? raw.quick.map((entry) => String(entry).slice(0, 80))
      : ["*Ask about the road ahead*", "*Study their expression*", "*Share what you carry*"];
    const delta = raw.delta && typeof raw.delta === "object" ? raw.delta : {};
    const bump = (value) => Number.isFinite(Number(value)) ? Math.max(-2, Math.min(2, Math.round(Number(value)))) : 1;
    return {
      id,
      custom: true,
      name,
      pronouns: PRONOUNS.includes(raw.pronouns) ? raw.pronouns : "they/them",
      archetype: companionText(raw.archetype, 40, "Wanderer"),
      sigil: SIGILS.includes(raw.sigil) ? raw.sigil : "wand",
      chapter: companionText(raw.chapter, 80, "Custom companion"),
      scenario,
      location: companionText(raw.location, 60, "At your side"),
      outfit: companionText(raw.outfit, 40, "Road clothes"),
      mood: companionText(raw.mood, 30, "Watchful"),
      affection: bond(raw.affection, 40),
      trust: bond(raw.trust, 35),
      tension: bond(raw.tension, 20),
      inventory: [],
      quest: companionText(raw.quest, 80, "See the story through"),
      story: companionText(raw.story, 400, scenario),
      quick,
      delta: { affection: bump(delta.affection), trust: bump(delta.trust), tension: bump(delta.tension) },
      turns: [],
      replyTones: ["guarded", "open"],
      replies: [voice.guarded, voice.open],
      voice,
    };
  }

  function sanitizeCompanions(raw) {
    if (!Array.isArray(raw)) return [];
    const seen = new Set();
    return raw.map((entry, index) => sanitizeCompanion(entry, index)).filter(Boolean).map((companion) => {
      while (seen.has(companion.id)) companion.id = `${companion.id}-${Math.floor(Math.random() * 1000)}`;
      seen.add(companion.id);
      return companion;
    });
  }

  function sanitizeChat(raw) {
    if (!Array.isArray(raw)) return [];
    return raw
      .filter((turn) => turn && typeof turn.text === "string" && ["you", "them", "scene"].includes(turn.who))
      .map((turn) => {
        const clean = { who: turn.who, text: String(turn.text).slice(0, 4000) };
        if (Number.isFinite(turn.turn)) clean.turn = Math.round(turn.turn);
        if (turn.who === "scene") {
          clean.title = String(turn.title || "Scene").slice(0, 80);
          clean.check = String(turn.check || "").slice(0, 300);
          clean.effects = String(turn.effects || "").slice(0, 300);
        }
        return clean;
      });
  }

  function sanitizeStory(raw) {
    if (!raw || typeof raw !== "object") return null;
    const companion = companionById(raw.companionId);
    const setting = SETTING_PACKS[raw.setting] ? raw.setting : "vault";
    const quests = (Array.isArray(raw.quests) ? raw.quests : [])
      .filter((quest) => quest && typeof quest.title === "string" && quest.findLocation && quest.keyItemId)
      .map((quest, index) => ({
        id: String(quest.id || `q${index}`).slice(0, 80),
        title: String(quest.title).slice(0, 80),
        description: String(quest.description || "").slice(0, 400),
        findLocation: String(quest.findLocation).slice(0, 80),
        keyItemId: String(quest.keyItemId),
        useLocation: String(quest.useLocation || "The goal").slice(0, 80),
        ability: ABILITY_KEYS.includes(quest.ability) ? quest.ability : "WIS",
        dc: Number.isFinite(Number(quest.dc)) ? Math.max(6, Math.min(24, Math.round(Number(quest.dc)))) : 13,
        damage: Number.isFinite(Number(quest.damage)) ? Math.max(0, Math.round(Number(quest.damage))) : 4,
        reward: {
          xp: Number.isFinite(Number(quest.reward && quest.reward.xp)) ? Math.max(1, Math.round(Number(quest.reward.xp))) : 2,
          gold: Number.isFinite(Number(quest.reward && quest.reward.gold)) ? Math.max(0, Math.round(Number(quest.reward.gold))) : 5,
        },
        findSuccess: String(quest.findSuccess || "You find what you came for.").slice(0, 400),
        findFail: String(quest.findFail || "It stays out of reach.").slice(0, 400),
        useSuccess: String(quest.useSuccess || "The way opens.").slice(0, 400),
        status: ["pending", "active", "complete"].includes(quest.status) ? quest.status : "pending",
        step: ["find", "use", "done"].includes(quest.step) ? quest.step : "find",
      }));
    if (!quests.length) return null;
    const keyItems = (Array.isArray(raw.keyItems) ? raw.keyItems : [])
      .filter((item) => item && item.id && item.name)
      .map((item) => ({
        id: String(item.id),
        name: String(item.name).slice(0, 80),
        location: String(item.location || "").slice(0, 80),
        description: String(item.description || "").slice(0, 200),
        acquired: !!item.acquired,
      }));
    const story = {
      id: String(raw.id || `story-restored-${Date.now()}`),
      templateId: raw.templateId ? String(raw.templateId) : null,
      title: String(raw.title || "Untitled story").slice(0, 80),
      premise: String(raw.premise || "").slice(0, 600),
      goal: String(raw.goal || "").slice(0, 300),
      setting,
      companionId: companion.id,
      prebuilt: !!raw.prebuilt,
      opening: raw.opening === "home" ? "home" : "custom",
      createdAt: Number(raw.createdAt) || Date.now(),
      updatedAt: Number(raw.updatedAt) || Date.now(),
      quests,
      keyItems,
      questIndex: Math.max(0, Math.min(quests.length, Math.round(Number(raw.questIndex) || 0))),
      location: String(raw.location || raw.startLocation || quests[0].findLocation).slice(0, 80),
      startLocation: String(raw.startLocation || quests[0].findLocation).slice(0, 80),
      chat: sanitizeChat(raw.chat),
      meters: baseMeters(companion),
      status: raw.status === "completed" ? "completed" : "active",
      completedAt: Number(raw.completedAt) || null,
      lastReply: Number.isFinite(raw.lastReply) ? raw.lastReply : null,
      flags: raw.flags && typeof raw.flags === "object" ? { ...raw.flags } : {},
    };
    if (raw.meters) {
      story.meters.affection = clampMeter(Number(raw.meters.affection) || 0);
      story.meters.trust = clampMeter(Number(raw.meters.trust) || 0);
      story.meters.tension = clampMeter(Number(raw.meters.tension) || 0);
    }
    if (!story.chat.length) story.chat = storyOpeningChat(story);
    return story;
  }

  function migrateLegacy(save) {
    const legacyChats = save.chats && typeof save.chats === "object" ? save.chats : {};
    const legacyMeters = save.meters && typeof save.meters === "object" ? save.meters : {};
    const legacyReply = save.lastReply && typeof save.lastReply === "object" ? save.lastReply : {};
    const activeCompanionId = COMPANIONS.some((companion) => companion.id === save.personaId) ? save.personaId : null;
    const activeTemplate = STORY_TEMPLATES.find((template) => template.companionId === activeCompanionId) || STORY_TEMPLATES[0];
    const created = [];
    STORY_TEMPLATES.forEach((template) => {
      const chat = Array.isArray(legacyChats[template.companionId]) ? sanitizeChat(legacyChats[template.companionId]) : [];
      if (!chat.length && template.id !== activeTemplate.id) return;
      const story = createStoryInstance({
        id: template.id,
        templateId: template.id,
        title: template.title,
        premise: template.premise,
        goal: template.goal,
        setting: template.setting,
        companionId: template.companionId,
        prebuilt: true,
        opening: "home",
      });
      if (chat.length) story.chat = chat;
      const meters = legacyMeters[template.companionId];
      if (meters) {
        story.meters = {
          affection: clampMeter(Number(meters.affection) || 0),
          trust: clampMeter(Number(meters.trust) || 0),
          tension: clampMeter(Number(meters.tension) || 0),
        };
      }
      if (Number.isFinite(legacyReply[template.companionId])) story.lastReply = legacyReply[template.companionId];
      created.push(story);
    });
    state.stories = created;
    state.activeStoryId = activeTemplate.id;
    if (!storyById(state.activeStoryId)) state.activeStoryId = state.stories[0] ? state.stories[0].id : null;
  }

  function persist() {
    try {
      const previous = localStorage.getItem(LS_KEY);
      if (previous) {
        try {
          const parsed = JSON.parse(previous);
          if (parsed && Number(parsed.version || 1) <= SAVE_VERSION) localStorage.setItem(LS_BACKUP_KEY, previous);
        } catch (error) {}
      }
      localStorage.setItem(LS_KEY, JSON.stringify({
        version: SAVE_VERSION,
        presetId: state.presetId,
        lastPreset: state.lastPreset,
        values: state.values,
        character: state.character,
        companions: state.companions,
        stories: state.stories,
        activeStoryId: state.activeStoryId,
      }));
    } catch (error) {
      /* file:// or private mode can refuse storage; the session still works. */
    }
  }

  function restore() {
    let saved = null;
    for (const key of [LS_KEY, LS_BACKUP_KEY]) {
      try {
        const raw = localStorage.getItem(key);
        if (!raw) continue;
        const candidate = JSON.parse(raw);
        if (!candidate || typeof candidate !== "object") continue;
        if (Number(candidate.version || 1) > SAVE_VERSION) continue;
        saved = candidate;
        break;
      } catch (error) {
        /* try the last good backup */
      }
    }
    if (!saved || typeof saved !== "object") {
      state.character = defaultCharacter();
      ensureStories();
      persist();
      return;
    }

    if (PRESETS.some((preset) => preset.id === saved.lastPreset)) state.lastPreset = saved.lastPreset;
    if (PRESETS.some((preset) => preset.id === saved.presetId)) {
      const preset = presetById(saved.presetId);
      state.presetId = preset.id;
      state.lastPreset = preset.id;
      state.values = { ...preset.values };
    } else if (saved.presetId === "custom") {
      state.values = sanitizeValues(saved.values);
      recomputePreset();
      if (state.presetId === "custom") state.lastPreset = saved.lastPreset;
    }

    state.character = ensureCharacter(saved.character);
    state.companions = sanitizeCompanions(saved.companions);

    if (saved.version >= 3 && Array.isArray(saved.stories)) {
      state.stories = saved.stories.map(sanitizeStory).filter(Boolean);
      state.activeStoryId = saved.activeStoryId;
    } else {
      migrateLegacy(saved);
    }

    ensureStories();
    if (!activeStory()) state.activeStoryId = state.stories[0] ? state.stories[0].id : null;
    persist();
  }

  function currentView() {
    const hash = location.hash.replace("#", "");
    if (hash === "personas") return "companions";
    return VIEWS.includes(hash) ? hash : "chronicle";
  }

  function setActiveNav(view) {
    $$("[data-nav]").forEach((link) => {
      if (link.dataset.nav === view) link.setAttribute("aria-current", "page");
      else link.removeAttribute("aria-current");
    });
  }

  function showView(view) {
    VIEWS.forEach((name) => {
      const section = document.querySelector(`[data-view="${name}"]`);
      if (section) section.hidden = name !== view;
    });
    // Keep the active screen first in the document so its h1 is the page's one visible title.
    const activeSection = document.querySelector(`[data-view="${view}"]`);
    const mainEl = document.getElementById("main");
    if (activeSection && mainEl && mainEl.firstElementChild !== activeSection) {
      mainEl.prepend(activeSection);
    }
    setActiveNav(view);
    document.title =
      view === "setup" ? "PersonaForge · New campaign" :
      view === "stories" ? "PersonaForge · Stories" :
      view === "companions" ? "PersonaForge · Companions" :
      view === "engine" ? "PersonaForge · Engine" :
      view === "character" ? "PersonaForge · Character sheet" :
      `PersonaForge · ${activeStory() ? activeStory().title : "Chronicle"}`;

    if (view === "chronicle") {
      const storyId = state.activeStoryId;
      const fromTop = state.lastViewedStory !== storyId;
      state.lastViewedStory = storyId;
      renderChat();
      if (fromTop) {
        if (window.innerWidth <= 640) requestAnimationFrame(alignLatestExchange);
        else els.messages.scrollTop = 0;
      } else {
        scrollMessagesToEnd();
      }
    } else if (view === "setup") {
      renderSetup();
    } else if (view === "stories") {
      renderStories();
    } else if (view === "companions") {
      renderCompanionGrid();
    } else if (view === "engine") {
      syncEngine();
    } else if (view === "character") {
      renderCharacter();
    }

    renderSideCampaign();
    if (gamepadIndex !== null || inputMode === "keyboard") focusInitial(view);
  }

  function scrollMessagesToEnd() {
    requestAnimationFrame(() => {
      if (els.messages) els.messages.scrollTop = els.messages.scrollHeight;
    });
  }

  // On a phone, open the scene at its latest exchange, not its first line.
  function alignLatestExchange() {
    const latest = [...els.messages.querySelectorAll(".msg-them")].pop();
    const target = latest ? latest.previousElementSibling || latest : els.messages.firstElementChild;
    if (target) els.messages.scrollTop = Math.max(0, target.offsetTop - 8);
  }

  /* ---------- Chronicle ---------- */

  function messageMarkup(companion, turn) {
    if (turn.who === "scene") {
      return `<li class="msg-scene">
        <div class="scene-head"><span>Scene</span></div>
        <h3>${esc(turn.title)}</h3>
        <p class="scene-text">${prose(turn.text)}</p>
        ${turn.check ? `<p class="scene-check">${esc(turn.check)}</p>` : ""}
        ${turn.effects ? `<p class="scene-effects">${esc(turn.effects)}</p>` : ""}
      </li>`;
    }
    const isYou = turn.who === "you";
    const name = isYou ? "You" : esc(shortName(companion));
    const head = isYou
      ? `<div class="msg-head"><strong>${name}</strong><span class="turn">turn ${turn.turn}</span></div>`
      : `<div class="msg-head"><span class="msg-sigil">${sigil(companion.sigil)}</span><strong>${name}</strong><span class="turn">turn ${turn.turn}</span></div>`;
    return `<li class="${isYou ? "msg-you" : "msg-them"}">${head}<div class="msg-body">${prose(turn.text)}</div></li>`;
  }

  function renderChat() {
    const story = activeStory();
    if (!story) {
      els.chatSigil.innerHTML = "";
      els.chatTitle.textContent = "No story selected";
      els.chatSub.textContent = "Pick a prebuilt story, generate one, or import a storyboard.";
      els.messages.innerHTML = `<li class="story-empty">
        <p class="story-empty-title">The road is waiting.</p>
        <p>Choose a story and a companion, or make one from your character sheet.</p>
        <a class="primary small" href="#stories">Open stories</a>
      </li>`;
      els.chips.innerHTML = "";
      els.hud.innerHTML = "";
      els.rail.innerHTML = "";
      els.chatMeta.textContent = "No story";
      els.input.placeholder = "Choose a story in Stories…";
      renderSelf();
      updateSend();
      return;
    }

    const companion = storyCompanion(story);
    const meters = story.meters;
    els.chatSigil.innerHTML = sigil(companion.sigil);
    els.chatTitle.textContent = companion.name;
    els.chatSub.textContent = `${companion.archetype} · ${story.title}`;

    let markup = story.chat.map((turn) => messageMarkup(companion, turn)).join("");
    if (state.pending.has(story.id)) {
      markup += `<li class="typing">${esc(shortName(companion))} is choosing ${esc(possessive(companion))} words…</li>`;
    }
    els.messages.innerHTML = markup;
    els.messages.setAttribute("aria-busy", String(state.pending.has(story.id)));

    els.chips.innerHTML = storyChips(story).map((action) =>
      `<button type="button" class="chip" data-action="${esc(action)}">${esc(action.replace(/\*/g, ""))}</button>`
    ).join("");

    renderHud(meters);
    renderSelf();
    renderRail();
    renderSideCampaign();
    updateSend();
  }

  function renderHud(meters) {
    const items = [
      { label: "Affection", value: meters.affection, cls: "aff" },
      { label: "Trust", value: meters.trust, cls: "" },
      { label: "Tension", value: meters.tension, cls: "" },
    ];
    els.hud.innerHTML = items.map((item) => `
      <div class="hud-item">
        <div class="hud-head"><span>${item.label}</span><b>${item.value}</b></div>
        <div class="hud-track"><div class="hud-fill ${item.cls}" style="width:${item.value}%"></div></div>
      </div>
    `).join("");
  }

  function renderSelf() {
    const character = state.character;
    if (!character) return;
    const story = activeStory();
    const cls = currentClass();
    const level = levelFor(character.xp);
    const max = maxHpFor(character);
    const hp = Math.max(0, Math.min(max, character.hp));
    const low = hp <= max * 0.34;
    els.selfSigil.innerHTML = sigil(cls.sigil);
    els.selfName.innerHTML = `<b>${esc(character.name || "Unnamed")}</b> · ${esc(cls.name)} ${level}`;
    els.selfHp.textContent = `${hp}/${max}`;
    els.selfHp.classList.toggle("low", low);
    els.selfHpFill.style.width = `${max ? Math.round((hp / max) * 100) : 0}%`;
    els.selfHpFill.classList.toggle("low", low);
    els.selfAc.textContent = `AC ${acFor(character)}`;
    els.chatMeta.textContent = story ? `Saved · turn ${storyLastTurn(story)}` : "No story";
    els.input.placeholder = !story
      ? "Choose a story in Stories…"
      : hp <= 0
        ? "You are downed. Open your sheet to rest."
        : "Speak, act, or describe…";
  }

  function renderSideCampaign() {
    const story = activeStory();
    if (!story) {
      els.sideStoryTitle.textContent = "No campaign";
      els.sideStoryMeta.textContent = "Set up a story and a companion";
      els.sideEnter.textContent = "Set up";
      els.sideEnter.href = "#setup";
    } else {
      const companion = storyCompanion(story);
      const done = story.quests.filter((quest) => quest.status === "complete").length;
      els.sideStoryTitle.textContent = story.title;
      els.sideStoryMeta.textContent = story.status === "completed"
        ? `${companion.name} · Completed`
        : `${companion.name} · ${done}/${story.quests.length} quests`;
      els.sideEnter.textContent = "Chronicle";
      els.sideEnter.href = "#chronicle";
    }
    els.sideFoot.textContent = `${allCompanions().length} companions · ${state.stories.length} world${state.stories.length === 1 ? "" : "s"}`;
  }

  function renderRail() {
    const story = activeStory();
    if (!story) {
      els.rail.innerHTML = "";
      return;
    }
    const companion = storyCompanion(story);
    const meters = story.meters;
    const character = state.character;
    const quest = currentQuest(story);
    const packMarkup = packItemsMarkup();
    const done = story.quests.filter((entry) => entry.status === "complete").length;
    const total = story.quests.length;
    const questKey = quest ? story.keyItems.find((item) => item.id === quest.keyItemId) : null;
    const storyDone = story.status === "completed";
    const questDetail = storyDone
      ? "Free play. Actions no longer change the story."
      : quest
        ? (quest.step === "use"
          ? `Use ${questKey ? withArticle(questKey.name) : "the key item"} at ${quest.useLocation}.`
          : `Find ${questKey ? withArticle(questKey.name) : "the key item"} at ${quest.findLocation}.`)
        : "The storyboard has no active quest.";
    const keyList = story.keyItems.map((item) => `
      <li class="${item.acquired ? "found" : ""}">
        <span class="key-name">${esc(item.name)}</span>
        <span class="key-where">${item.acquired ? "Found" : esc(item.location)}</span>
      </li>
    `).join("");
    const lastScene = [...story.chat].reverse().find((entry) => entry.who === "scene");

    const index = tierIndex(meters.affection);
    const tier = BOND_TIERS[index];
    const next = BOND_TIERS[index + 1];
    const within = next ? (meters.affection - tier.min) / (next.min - tier.min) : 1;
    const progress = Math.max(0, Math.min(1, (index + within) / (BOND_TIERS.length - 1)));
    const nodes = BOND_TIERS.map((t, i) =>
      `<div class="bond-node ${i < index ? "done" : ""} ${i === index ? "current" : ""}"><span></span></div>`
    ).join("");
    const labels = BOND_TIERS.map((t, i) =>
      `<span class="${i === index ? "on" : ""}">${t.name}</span>`
    ).join("");
    const presetName = state.presetId === "custom" ? "Custom" : presetById(state.presetId).name;
    const presetHint = state.presetId === "custom"
      ? `Based on ${presetById(state.lastPreset).name}`
      : `Temperature ${state.values.temperature.toFixed(2)} · ${state.values.context.toLocaleString("en-US")} tokens`;

    els.rail.innerHTML = `
      <div class="rail-block">
        <div class="rail-head"><p class="rail-label">Story</p><a class="rail-link" href="#stories">Change</a></div>
        <p class="story-name">${esc(story.title)}</p>
        <p class="story-goal">${esc(story.goal)}</p>
        <p class="story-status ${storyDone ? "done" : ""}">${storyDone ? "Completed · free play" : "In progress"}</p>
      </div>
      <div class="rail-block">
        <p class="rail-label">Scene</p>
        <dl class="scene">
          <div><dt>Location</dt><dd>${esc(story.location)}</dd></div>
          <div><dt>Outfit</dt><dd>${esc(companion.outfit)}</dd></div>
          <div><dt>Mood</dt><dd>${esc(companion.mood)}</dd></div>
        </dl>
      </div>
      <div class="rail-block">
        <div class="bond-head">
          <p class="rail-label">Bond</p>
          <p class="bond-tier">${tier.name}</p>
        </div>
        <p class="bond-value">${meters.affection}<span class="unit">/100</span></p>
        <div class="bond-track" style="--p:${progress.toFixed(4)}">
          <div class="bond-fill"></div>
          ${nodes}
        </div>
        <div class="bond-labels">${labels}</div>
        <p class="bond-next">${next ? `${next.min - meters.affection} to ${next.name}` : "Highest tier reached"}</p>
      </div>
      <div class="rail-block">
        <p class="rail-label">Trust &amp; tension</p>
        <div class="meter">
          <div class="meter-head"><span>Trust</span><b>${meters.trust}</b></div>
          <div class="meter-track"><div class="meter-fill" style="width:${meters.trust}%"></div></div>
        </div>
        <div class="meter">
          <div class="meter-head"><span>Tension</span><b>${meters.tension}</b></div>
          <div class="meter-track"><div class="meter-fill" style="width:${meters.tension}%;background:#8f8370"></div></div>
        </div>
      </div>
      <div class="rail-block">
        <div class="rail-head"><p class="rail-label">Quest</p><span class="quest-count">${done}/${total}</span></div>
        <p class="quest-objective">${storyDone ? "Story complete" : quest ? esc(quest.title) : "No active quest"}</p>
        <p class="quest-detail">${esc(questDetail)}</p>
      </div>
      <div class="rail-block">
        <p class="rail-label">Key items</p>
        <ul class="key-list">${keyList}</ul>
      </div>
      <div class="rail-block">
        <div class="rail-head"><p class="rail-label">Pack</p><span class="pack-gold">${character.gold} gp</span></div>
        <ul class="pack-list">${packMarkup}</ul>
      </div>
      <div class="rail-block">
        <p class="rail-label">Story so far</p>
        <p class="story">${esc(companion.story)}${lastScene ? ` Last scene: ${esc(lastScene.title)}.` : ""}</p>
      </div>
      <div class="rail-block">
        <p class="rail-label">Voice preset</p>
        <p class="voice"><a href="#engine">${esc(presetName)}<span class="voice-change">Change</span></a><span class="voice-hint">${esc(presetHint)}</span></p>
      </div>
    `;
  }

  function updateSend() {
    const story = activeStory();
    const downed = !state.character || state.character.hp <= 0;
    els.send.disabled = !story || downed || state.pending.has(story.id) || els.input.value.trim() === "";
  }

  function autoGrow() {
    els.input.style.height = "auto";
    els.input.style.height = `${Math.min(els.input.scrollHeight, 150)}px`;
  }

  function sendMessage(event) {
    event.preventDefault();
    const story = activeStory();
    if (!story) return;
    if (!state.character || state.character.hp <= 0) return;
    if (state.pending.has(story.id)) return;
    const text = els.input.value.trim();
    if (!text) return;

    const companion = storyCompanion(story);
    const turn = storyLastTurn(story) + 1;
    story.chat.push({ who: "you", turn, text });
    state.pending.add(story.id);
    els.input.value = "";
    autoGrow();
    renderChat();
    scrollMessagesToEnd();
    els.chatStatus.textContent = `Waiting for ${shortName(companion)}.`;

    const storyId = story.id;
    const completed = story.status === "completed";

    window.setTimeout(() => {
      const meters = story.meters;
      const pool = story.opening === "home"
        ? companion.replies
        : [companionVoice(companion).guarded, companionVoice(companion).open];
      const tones = story.opening === "home" ? companion.replyTones : ["guarded", "open"];
      const decision = decideReply(companion, text, meters, pool, tones, story.lastReply);
      const preset = presetById(state.presetId === "custom" ? state.lastPreset : state.presetId);
      const scene = completed ? null : resolveStoryAction(story, state.character, preset, text, turn);
      if (scene) story.chat.push({ who: "scene", ...scene.scene });
      story.chat.push({ who: "them", turn: storyLastTurn(story) + 1, text: pool[decision.index] });
      story.lastReply = decision.index;

      if (!completed && story.status !== "completed") {
        const extra = intentDelta(decision.intent, meters);
        meters.affection = clampMeter(meters.affection + companion.delta.affection + extra.affection);
        meters.trust = clampMeter(meters.trust + companion.delta.trust + extra.trust);
        meters.tension = clampMeter(meters.tension + companion.delta.tension + extra.tension);
      }
      story.updatedAt = Date.now();
      state.pending.delete(storyId);

      if (state.activeStoryId === storyId && currentView() === "chronicle") {
        renderChat();
        scrollMessagesToEnd();
        els.chatStatus.textContent = `${scene ? `Scene ${scene.scene.title}. ` : ""}${shortName(companion)} replies, turn ${storyLastTurn(story)}.`;
      }
      updateSend();
      persist();
    }, 900);
  }

  function insertChip(text) {
    if (!text) return;
    els.input.value = text;
    els.input.focus();
    autoGrow();
    updateSend();
  }

  /* ---------- Companions ---------- */

  function renderCompanionGrid() {
    const story = activeStory();
    const companionId = story ? story.companionId : null;
    if (els.companionsNote) {
      els.companionsNote.textContent = story
        ? `Companion of ${story.title} · ${COMPANIONS.length} designed, ${state.companions.length} custom`
        : `${COMPANIONS.length} designed · ${state.companions.length} custom`;
    }
    els.companionGrid.innerHTML = allCompanions().map((companion) => {
      const active = companion.id === companionId;
      const meters = active ? story.meters : baseMeters(companion);
      const index = tierIndex(meters.affection);
      const tier = BOND_TIERS[index];
      const next = BOND_TIERS[index + 1];
      const quest = active
        ? (currentQuest(story) ? currentQuest(story).title : story.goal)
        : companion.quest;
      return `
        <article class="companion-card ${companion.custom ? "custom" : ""}" aria-labelledby="companion-${companion.id}">
          <div class="companion-top">
            <span class="companion-sigil ${active ? "active" : ""}">${sigil(companion.sigil)}</span>
            <div>
              <h2 id="companion-${companion.id}">${esc(companion.name)}</h2>
              <p class="companion-meta">${esc(companion.archetype)} · ${esc(companion.pronouns)}${companion.custom ? " · Custom" : ""}</p>
            </div>
            ${active ? '<p class="in-play">Companion</p>' : ""}
          </div>
          <p class="companion-scene">${active ? `${esc(story.title)} · ${esc(story.location)}` : esc(companion.location)}</p>
          <p class="companion-scenario">${esc(companion.scenario)}</p>
          <div class="companion-bond">
            <div class="bond-row"><span>Bond</span><b>${tier.name}</b></div>
            <div class="mini-track"><div class="mini-fill" style="width:${meters.affection}%"></div></div>
            <div class="bond-foot"><span>${meters.affection}/100</span><span>${next ? `${next.min - meters.affection} to ${next.name}` : "Highest tier"}</span></div>
          </div>
          <div class="companion-foot">
            <p class="quest"><b>${active ? "Current quest" : "Story"}</b>${esc(quest)}</p>
            ${active
              ? `<a class="primary small" href="#chronicle">Open chronicle</a>`
              : `<button type="button" class="ghost" data-companion="${companion.id}">Set up a story</button>`}
          </div>
        </article>
      `;
    }).join("");
  }

  function preselectCompanion(id) {
    if (!allCompanions().some((companion) => companion.id === id)) return;
    setup.companionId = id;
    setup.source = "create";
    setup.step = 0;
    setup.error = "";
    if (currentView() === "setup") renderSetup();
    else location.hash = "#setup";
  }

  /* ---------- Stories ---------- */

  function storyTone() {
    const effective = presetById(state.presetId === "custom" ? state.lastPreset : state.presetId);
    return {
      name: state.presetId === "custom" ? `Custom · ${effective.name} odds` : effective.name,
      text: `${effective.story.dc >= 0 ? "+" : ""}${effective.story.dc} DC · ${effective.story.damage >= 0 ? "+" : ""}${effective.story.damage} damage · ${effective.story.reward >= 0 ? "+" : ""}${effective.story.reward} rewards`,
      effective,
    };
  }

  function storyProgress(story) {
    const done = story.quests.filter((quest) => quest.status === "complete").length;
    return { done, total: story.quests.length };
  }

  function renderStories() {
    const story = activeStory();

    if (!story) {
      els.storyActive.innerHTML = `<section class="panel story-empty-panel">
        <p class="story-empty-title">No story selected.</p>
        <p>Start a prebuilt story from the catalog, or generate one from your sheet and a companion.</p>
      </section>`;
    } else {
      const companion = storyCompanion(story);
      const { done, total } = storyProgress(story);
      const tone = storyTone();
      const quests = story.quests.map((quest) => {
        const key = story.keyItems.find((item) => item.id === quest.keyItemId);
        const label = quest.status === "complete"
          ? "Done"
          : quest.status === "active"
            ? (quest.step === "use" ? "Use item" : "Find item")
            : "Locked";
        return `<li class="quest-row ${quest.status}">
          <div class="quest-main">
            <p class="quest-row-title">${esc(quest.title)}</p>
            <p class="quest-row-desc">${esc(quest.description)}</p>
            <p class="quest-row-key"><span>Key</span> ${esc(key ? key.name : "—")} · <span>Find</span> ${esc(quest.findLocation)} · <span>Use</span> ${esc(quest.useLocation)}</p>
          </div>
          <span class="quest-status ${quest.status}">${label}</span>
        </li>`;
      }).join("");
      const keyItems = story.keyItems.map((item) => `
        <li class="${item.acquired ? "found" : ""}">
          <span class="key-name">${esc(item.name)}</span>
          <span class="key-where">${item.acquired ? "Found" : `At ${esc(item.location)}`}</span>
          <p>${esc(item.description)}</p>
        </li>
      `).join("");
      els.storyActive.innerHTML = `
        <section class="panel story-active-panel" aria-labelledby="active-story-title">
          <div class="story-active-head">
            <div class="story-active-copy">
              <h2 id="active-story-title">${esc(story.title)}</h2>
              <p class="story-premise">${esc(story.premise)}</p>
              <p class="story-goal-line"><b>Goal</b> ${esc(story.goal)}</p>
              <p class="story-active-meta">${story.prebuilt ? "Prebuilt" : "Custom"} · ${esc(companion.name)} · ${esc(story.location)}</p>
            </div>
            <div class="story-active-side">
              <p class="story-status ${story.status === "completed" ? "done" : ""}">${story.status === "completed" ? "Completed · free play" : "In progress"}</p>
              <p class="story-progress">${done}/${total} quests</p>
              <a class="primary small" href="#chronicle">Enter chronicle</a>
              <button type="button" class="text-btn" data-restart="${story.id}">Restart story</button>
            </div>
          </div>
          <div class="story-detail-grid">
            <div>
              <h3 class="story-column-head">Quest list</h3>
              <ol class="quest-list">${quests}</ol>
            </div>
            <div class="story-side-column">
              <h3 class="story-column-head">Key items</h3>
              <ul class="key-items">${keyItems}</ul>
              <p class="story-tone"><b>Story tone</b> ${esc(tone.name)} · ${esc(tone.text)}</p>
              <p class="story-tone"><b>Companion</b> ${esc(companion.name)} · ${esc(companion.archetype)}</p>
            </div>
          </div>
        </section>`;
    }

    const cards = [];
    STORY_TEMPLATES.forEach((template) => {
      const instance = state.stories.find((entry) => entry.templateId === template.id);
      const active = instance && instance.id === state.activeStoryId;
      const companion = companionById(template.companionId);
      const status = instance
        ? instance.status === "completed"
          ? "Completed"
          : `${storyProgress(instance).done}/${instance.quests.length} quests`
        : "Not started";
      cards.push(`<article class="story-card ${active ? "active" : ""}">
        <div class="story-card-copy">
          <h3>${esc(template.title)}</h3>
          <p>${esc(companion.name)} · ${esc(SETTING_PACKS[template.setting].name)}</p>
        </div>
        <p class="story-card-status">${status}</p>
        ${active
          ? '<span class="story-card-active">Active</span>'
          : instance
            ? `<button type="button" class="ghost" data-story="${instance.id}">Open</button>`
            : `<button type="button" class="ghost" data-template="${template.id}">Start</button>`}
      </article>`);
    });
    state.stories.filter((entry) => !entry.templateId).forEach((instance) => {
      const active = instance.id === state.activeStoryId;
      const companion = storyCompanion(instance);
      const status = instance.status === "completed" ? "Completed" : `${storyProgress(instance).done}/${instance.quests.length} quests`;
      cards.push(`<article class="story-card ${active ? "active" : ""}">
        <div class="story-card-copy">
          <h3>${esc(instance.title)}</h3>
          <p>${esc(companion.name)} · ${esc((SETTING_PACKS[instance.setting] || SETTING_PACKS.vault).name)}</p>
        </div>
        <p class="story-card-status">${status}</p>
        ${active ? '<span class="story-card-active">Active</span>' : `<button type="button" class="ghost" data-story="${instance.id}">Open</button>`}
      </article>`);
    });
    els.storyCatalog.innerHTML = cards.join("");
    renderSideCampaign();
  }

  /* ---------- Setup wizard: story → character → companion → begin ---------- */

  const SETUP_STEPS = ["Story", "Character", "Companion", "Begin"];

  function setupTemplate() {
    return setup.source === "prebuilt" ? templateById(setup.templateId) : null;
  }

  function setupCompanionId() {
    const template = setupTemplate();
    if (template) return template.companionId;
    return setup.companionId || COMPANIONS[0].id;
  }

  function setupCompanion() {
    return companionById(setupCompanionId());
  }

  function setupStoryTitle() {
    const template = setupTemplate();
    if (template) return template.title;
    if (setup.source === "import") return setup.importData ? setup.importData.title : "Imported story";
    return setup.title.trim() || "Untitled story";
  }

  function resetSetup() {
    const active = activeStory();
    setup.step = 0;
    setup.source = "prebuilt";
    setup.templateId = (active && active.templateId) || STORY_TEMPLATES[0].id;
    setup.title = "";
    setup.premise = "";
    setup.goal = "";
    setup.setting = "vault";
    setup.companionId = active ? active.companionId : "lyra";
    setup.importData = null;
    setup.error = "";
  }

  function renderSetupSteps() {
    els.setupSteps.innerHTML = SETUP_STEPS.map((name, index) => `
      <button type="button" class="setup-step ${index === setup.step ? "active" : ""} ${index < setup.step ? "done" : ""}"
        data-setup-step="${index}" ${index > setup.step ? "disabled" : ""}
        ${index === setup.step ? 'aria-current="step"' : ""}>
        <span class="setup-step-mark" aria-hidden="true"></span>
        <span>${name}</span>
      </button>
    `).join("");
  }

  function setupStoryStep() {
    const template = setupTemplate();
    const sources = [
      ["prebuilt", "Prebuilt"],
      ["create", "Create"],
      ["import", "Import"],
    ];
    let body = "";
    if (setup.source === "prebuilt") {
      body = `<div class="setup-story-grid">${STORY_TEMPLATES.map((entry) => {
        const instance = state.stories.find((story) => story.templateId === entry.id);
        const companion = companionById(entry.companionId);
        const status = instance
          ? instance.status === "completed"
            ? "Completed"
            : `${storyProgress(instance).done}/${instance.quests.length} quests`
          : "Not started";
        return `<button type="button" class="setup-story" data-setup-template="${entry.id}"
          aria-pressed="${template && template.id === entry.id}">
          <span class="setup-story-head"><strong>${esc(entry.title)}</strong><span>${status}</span></span>
          <span class="setup-story-meta">${esc(companion.name)} · ${esc(SETTING_PACKS[entry.setting].name)}</span>
          <span class="setup-story-premise">${esc(entry.premise)}</span>
        </button>`;
      }).join("")}</div>
      <p class="setup-hint">Prebuilt stories come with their companion and a complete quest list.</p>`;
    } else if (setup.source === "create") {
      body = `<div class="story-form setup-form">
        <label class="story-field"><span>Title</span><input id="setup-title" maxlength="60" autocomplete="off" value="${esc(setup.title)}"></label>
        <label class="story-field"><span>Premise</span><textarea id="setup-premise" rows="2" maxlength="300">${esc(setup.premise)}</textarea></label>
        <label class="story-field"><span>Goal</span><textarea id="setup-goal" rows="2" maxlength="200">${esc(setup.goal)}</textarea></label>
        <label class="story-field"><span>Setting</span><select id="setup-setting">${Object.entries(SETTING_PACKS).map(([id, pack]) =>
          `<option value="${id}" ${setup.setting === id ? "selected" : ""}>${esc(pack.name)}</option>`).join("")}</select></label>
      </div>
      <p class="setup-hint">The storyboard defines the goal, three quests, the key item for each, and where to find it.</p>`;
    } else {
      const parsed = setup.importData;
      body = `<div class="setup-import">
        <label class="ghost file-label">Choose a storyboard JSON<input id="setup-import" type="file" accept=".json,application/json"></label>
        ${parsed ? `<div class="setup-import-file"><strong>${esc(parsed.title)}</strong><span>${(Array.isArray(parsed.quests) ? parsed.quests.length : 0)} quests · ${esc(parsed.startLocation || "location from the file")}</span></div>` : ""}
        <p class="setup-hint">The file needs a title, premise, goal and at least one quest with a key item, find location and use location. The runtime shape is in PRD §3.7.</p>
      </div>`;
    }
    return `<div class="setup-panel panel">
      <div class="setup-source segmented" role="group" aria-label="Where the story comes from">
        ${sources.map(([id, label]) => `<button type="button" class="segment" data-setup-source="${id}" aria-pressed="${setup.source === id}">${label}</button>`).join("")}
      </div>
      ${body}
    </div>`;
  }

  function setupCharacterStep() {
    const character = state.character;
    const cls = currentClass();
    const level = levelFor(character.xp);
    return `<div class="setup-character">
      <section class="setup-panel panel" aria-labelledby="setup-sheet-h">
        <div class="panel-head"><h2 id="setup-sheet-h">Character sheet</h2><p>Kept across every story</p></div>
        <div class="sheet-presets setup-classes" role="group" aria-label="Class presets">
          ${CLASS_PRESETS.map((preset) => `<button type="button" class="class-preset" data-setup-class="${preset.id}" aria-pressed="${preset.id === cls.id}" title="${esc(preset.blurb)}">
            <span class="class-preset-sigil">${sigil(preset.sigil)}</span><span class="class-preset-name">${esc(preset.name)}</span>
          </button>`).join("")}
        </div>
        <div class="setup-identity">
          <label class="mini-field setup-name-field"><span>Name</span><input id="setup-name" maxlength="40" autocomplete="off" value="${esc(character.name)}"></label>
          <label class="mini-field"><span>Race</span><select id="setup-race">${RACES.map((race) =>
            `<option ${character.race === race ? "selected" : ""}>${race}</option>`).join("")}</select></label>
          <label class="mini-field"><span>Background</span><select id="setup-background">${BACKGROUNDS.map((background) =>
            `<option ${character.background === background ? "selected" : ""}>${background}</option>`).join("")}</select></label>
        </div>
        <div class="abilities setup-abilities">
          ${ABILITY_KEYS.map((key) => `<div class="ability">
            <label class="ability-label" for="setup-ability-${key}">${key}</label>
            <input class="ability-score" id="setup-ability-${key}" type="number" min="3" max="18" step="1" inputmode="numeric"
              value="${character.abilities[key]}" data-setup-ability="${key}">
            <span class="ability-mod" id="setup-ability-mod-${key}">${fmtMod(abilityMod(character.abilities[key]))}</span>
          </div>`).join("")}
        </div>
        <p class="setup-hint">Choosing a class resets its ability scores, hit points and starting pack. Name, race, background and level stay.</p>
      </section>
      <aside class="setup-panel panel setup-vitals-panel" aria-label="Derived stats">
        <div class="vital"><span>Hit points</span><b id="setup-hp">${character.hp}/${maxHpFor(character)}</b><div class="vital-track"><div id="setup-hp-fill" style="width:${maxHpFor(character) ? Math.round((character.hp / maxHpFor(character)) * 100) : 0}%"></div></div></div>
        <div class="vital"><span>AC</span><b id="setup-ac">${acFor(character)}</b></div>
        <div class="vital"><span>Proficiency</span><b id="setup-prof">+${proficiencyFor(level)}</b></div>
        <div class="vital"><span>Level</span><b id="setup-level">${level}</b><small>${character.xp % 10}/10 XP</small></div>
        <p class="setup-hint">${esc(cls.blurb)}</p>
      </aside>
    </div>`;
  }

  function syncSetupCharacter() {
    const character = state.character;
    if (!character) return;
    ABILITY_KEYS.forEach((key) => {
      const mod = document.getElementById(`setup-ability-mod-${key}`);
      if (mod) mod.textContent = fmtMod(abilityMod(character.abilities[key]));
    });
    const level = levelFor(character.xp);
    const hp = Math.max(0, Math.min(maxHpFor(character), character.hp));
    const hpEl = document.getElementById("setup-hp");
    if (hpEl) hpEl.textContent = `${hp}/${maxHpFor(character)}`;
    const fill = document.getElementById("setup-hp-fill");
    if (fill) fill.style.width = `${maxHpFor(character) ? Math.round((hp / maxHpFor(character)) * 100) : 0}%`;
    const ac = document.getElementById("setup-ac");
    if (ac) ac.textContent = acFor(character);
    const prof = document.getElementById("setup-prof");
    if (prof) prof.textContent = `+${proficiencyFor(level)}`;
    const levelEl = document.getElementById("setup-level");
    if (levelEl) levelEl.textContent = level;
  }

  function setupCompanionStep() {
    const template = setupTemplate();
    if (template) {
      const companion = companionById(template.companionId);
      return `<div class="setup-panel panel setup-fixed">
        <div class="companion-top">
          <span class="companion-sigil active">${sigil(companion.sigil)}</span>
          <div><h2>${esc(companion.name)}</h2><p class="companion-meta">${esc(companion.archetype)} · ${esc(companion.pronouns)}</p></div>
        </div>
        <p class="setup-fixed-scene">${esc(companion.scenario)}</p>
        <p class="setup-hint">${esc(template.title)} is written for ${esc(companion.name)}. For a custom or imported story, you choose the companion.</p>
      </div>`;
    }
    const selected = setupCompanionId();
    const cards = allCompanions().map((companion) => `
      <button type="button" class="setup-companion ${companion.custom ? "custom" : ""}" data-setup-companion="${companion.id}" aria-pressed="${companion.id === selected}">
        <span class="setup-companion-sigil">${sigil(companion.sigil)}</span>
        <span class="setup-companion-copy">
          <strong>${esc(companion.name)}</strong>
          <span class="setup-companion-meta">${esc(companion.archetype)} · ${esc(companion.pronouns)}${companion.custom ? " · Custom" : ""}</span>
          <span class="setup-companion-scene">${esc(companion.scenario)}</span>
        </span>
      </button>`).join("");
    return `<div class="setup-panel panel">
      <div class="panel-head"><h2>Choose a companion</h2><p>${allCompanions().length} available</p></div>
      <div class="setup-companions">${cards}</div>
      <button type="button" class="ghost" data-open-companion>Create or import a companion</button>
    </div>`;
  }

  function setupReviewStep() {
    const template = setupTemplate();
    const companion = setupCompanion();
    const character = state.character;
    const cls = currentClass();
    const level = levelFor(character.xp);
    const title = setupStoryTitle();
    const premise = template ? template.premise : setup.source === "import" ? String(setup.importData.premise || "") : setup.premise;
    const goal = template ? template.goal : setup.source === "import" ? String(setup.importData.goal || "") : setup.goal;
    const setting = template ? template.setting : setup.source === "import" ? (SETTING_PACKS[setup.importData.setting] ? setup.importData.setting : "vault") : setup.setting;
    const quests = template ? SETTING_PACKS[template.setting].quests.length : setup.source === "import" ? Math.min(4, (setup.importData.quests || []).length) : SETTING_PACKS[setup.setting].quests.length;
    const tone = storyTone();
    const instance = template ? state.stories.find((story) => story.templateId === template.id) : null;
    return `<div class="setup-review">
      <section class="setup-panel panel">
        <p class="setup-review-label">Story</p>
        <h2>${esc(title)}</h2>
        <p class="setup-review-text">${esc(premise)}</p>
        <p class="setup-review-text"><b>Goal</b> ${esc(goal)}</p>
        <p class="setup-review-meta">${esc(SETTING_PACKS[setting] ? SETTING_PACKS[setting].name : "Imported setting")} · ${quests} quests · ${esc(tone.name)} odds</p>
        ${instance ? `<p class="setup-review-meta">${instance.status === "completed" ? "Completed world · opens free play" : `In progress · ${storyProgress(instance).done}/${instance.quests.length} quests`}</p>` : ""}
      </section>
      <section class="setup-panel panel">
        <p class="setup-review-label">Character</p>
        <h2>${esc(character.name)}</h2>
        <p class="setup-review-meta">${esc(character.race)} ${esc(cls.name)} · Level ${level} · HP ${character.hp}/${maxHpFor(character)} · AC ${acFor(character)}</p>
        <p class="setup-review-meta">${ABILITY_KEYS.map((key) => `${key} ${character.abilities[key]}`).join(" · ")}</p>
      </section>
      <section class="setup-panel panel">
        <p class="setup-review-label">Companion</p>
        <h2>${esc(companion.name)}</h2>
        <p class="setup-review-meta">${esc(companion.archetype)} · ${esc(companion.pronouns)}</p>
        <p class="setup-review-text">${esc(companion.scenario)}</p>
      </section>
    </div>
    <p class="setup-hint">Progress saves per story. You can switch, restart or resume later without losing the others.</p>`;
  }

  function renderSetup() {
    renderSetupSteps();
    let body = "";
    if (setup.step === 0) body = setupStoryStep();
    else if (setup.step === 1) body = setupCharacterStep();
    else if (setup.step === 2) body = setupCompanionStep();
    else body = setupReviewStep();
    els.setupBody.innerHTML = body + (setup.error ? `<p class="setup-error" role="alert">${esc(setup.error)}</p>` : "");
    els.setupBack.disabled = setup.step === 0;
    els.setupNext.textContent = setup.step === SETUP_STEPS.length - 1 ? "Begin story" : "Continue";
  }

  function setupFail(message) {
    setup.error = message;
    renderSetup();
  }

  function beginSetup() {
    setup.error = "";
    let story = null;
    try {
      if (setup.source === "prebuilt") {
        story = startTemplate(setup.templateId);
      } else if (setup.source === "create") {
        story = createCustomStory({
          title: setup.title.trim(),
          premise: setup.premise.trim(),
          goal: setup.goal.trim(),
          setting: setup.setting,
          companionId: setupCompanionId(),
        });
      } else {
        story = importStory(setup.importData, setupCompanionId());
      }
    } catch (error) {
      setupFail(error.message || "Could not start that story.");
      return;
    }
    if (!story) {
      setupFail("Could not start that story. Check the story fields and try again.");
      return;
    }
    resetSetup();
    if (currentView() === "chronicle") showView("chronicle");
    else location.hash = "#chronicle";
  }

  function setupNext() {
    setup.error = "";
    if (setup.step === 0) {
      if (setup.source === "prebuilt" && !setupTemplate()) return setupFail("Choose a story first.");
      if (setup.source === "create") {
        if (!setup.title.trim() || !setup.premise.trim() || !setup.goal.trim()) {
          return setupFail("Give the story a title, premise and goal first.");
        }
      }
      if (setup.source === "import" && !setup.importData) return setupFail("Choose a storyboard JSON first.");
    }
    if (setup.step === 1 && !state.character.name.trim()) {
      state.character.name = "Unnamed";
      persist();
      renderSelf();
    }
    if (setup.step === 2 && setup.source !== "prebuilt" && !allCompanions().some((companion) => companion.id === setupCompanionId())) {
      return setupFail("Choose a companion.");
    }
    if (setup.step === SETUP_STEPS.length - 1) {
      beginSetup();
      return;
    }
    setup.step += 1;
    renderSetup();
    focusSetup();
  }

  function setupBack() {
    if (setup.step === 0) return;
    setup.error = "";
    setup.step -= 1;
    renderSetup();
    focusSetup();
  }

  function setSetupStep(index) {
    if (index > setup.step || index < 0 || index >= SETUP_STEPS.length) return;
    setup.error = "";
    setup.step = index;
    renderSetup();
    focusSetup();
  }

  function focusSetup() {
    if (gamepadIndex === null && inputMode !== "keyboard") return;
    keepFocus("#setup-next");
  }

  function parseCompanionFile(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const data = JSON.parse(String(reader.result));
          const companion = sanitizeCompanion({ ...data, id: "" }, state.companions.length);
          if (!companion) throw new Error("Companion needs at least a name.");
          resolve(companion);
        } catch (error) {
          reject(error);
        }
      };
      reader.onerror = () => reject(new Error("Could not read that file."));
      reader.readAsText(file);
    });
  }

  function openCompanionDialog(from) {
    companionDialogFrom = from || null;
    els.companionError.hidden = true;
    els.companionImportError.hidden = true;
    els.companionForm.reset();
    if (typeof els.companionDialog.showModal === "function") els.companionDialog.showModal();
    else els.companionDialog.setAttribute("open", "");
    const first = $("#companion-name");
    if (first) first.focus();
  }

  function closeCompanionDialog() {
    if (typeof els.companionDialog.close === "function") els.companionDialog.close();
    else els.companionDialog.removeAttribute("open");
    companionDialogFrom = null;
  }

  function afterCompanionAdded(companion) {
    state.companions.push(companion);
    persist();
    if (companionDialogFrom === "setup") {
      setup.companionId = companion.id;
      setup.error = "";
      closeCompanionDialog();
      if (currentView() === "setup") renderSetup();
      else location.hash = "#setup";
      return;
    }
    closeCompanionDialog();
    renderCompanionGrid();
    renderSideCampaign();
  }

  /* ---------- Engine ---------- */

  function buildEngine() {
    $("#model-name").textContent = MODEL.name;
    $("#model-meta").textContent = `${MODEL.tier} · ${MODEL.quant} · ${MODEL.size} · ${MODEL.backend}`;
    $("#model-status").textContent = MODEL.status;
    $(".model-link-name").textContent = MODEL.name.replace(" Instruct", "");
    $(".model-link-quant").textContent = MODEL.quant;

    els.presetGrid.innerHTML = PRESETS.map((preset) => `
      <button type="button" class="preset" data-preset="${preset.id}" aria-pressed="false">
        <span class="preset-name"><span>${esc(preset.name)}</span><span class="preset-dot" aria-hidden="true"></span></span>
        <span class="preset-blurb">${esc(preset.blurb)}</span>
        <span class="preset-values" aria-hidden="true">temp ${preset.values.temperature.toFixed(2)} · top-p ${preset.values.topP.toFixed(2)} · ${preset.values.context.toLocaleString("en-US")} ctx</span>
      </button>
    `).join("");

    const sliderMarkup = SLIDERS.map((slider) => `
      <div class="field">
        <div class="field-head">
          <label for="f-${slider.key}">${slider.label}</label>
          <output id="f-${slider.key}-out" for="f-${slider.key}"></output>
        </div>
        <input type="range" id="f-${slider.key}" data-key="${slider.key}" min="${slider.min}" max="${slider.max}" step="${slider.step}">
      </div>
    `).join("");

    const contextMarkup = `
      <div class="field context-field">
        <div class="field-head">
          <span class="field-label" id="context-label">Context size</span>
          <output id="f-context-out" for="context-group"></output>
        </div>
        <div class="segmented" role="group" aria-labelledby="context-label" id="context-group">
          ${CONTEXT_OPTIONS.map((value) => `
            <button type="button" class="segment" data-context="${value}" aria-pressed="false">${value.toLocaleString("en-US")}</button>
          `).join("")}
        </div>
      </div>
    `;

    els.fields.innerHTML = sliderMarkup + contextMarkup;

    els.presetGrid.addEventListener("click", (event) => {
      const button = event.target.closest("[data-preset]");
      if (!button) return;
      applyPreset(presetById(button.dataset.preset));
    });

    els.fields.addEventListener("input", (event) => {
      const slider = event.target.closest('input[type="range"]');
      if (!slider) return;
      state.values[slider.dataset.key] = Number(slider.value);
      recomputePreset();
      persist();
      syncEngine();
    });

    els.fields.addEventListener("click", (event) => {
      const button = event.target.closest("[data-context]");
      if (!button) return;
      state.values.context = Number(button.dataset.context);
      recomputePreset();
      persist();
      syncEngine();
    });

    els.resetPreset.addEventListener("click", () => applyPreset(presetById(state.lastPreset)));
  }

  function applyPreset(preset) {
    state.values = { ...preset.values };
    state.presetId = preset.id;
    state.lastPreset = preset.id;
    persist();
    syncEngine();
    renderRail();
  }

  function syncEngine() {
    $$(".preset", els.presetGrid).forEach((button) => {
      button.setAttribute("aria-pressed", String(button.dataset.preset === state.presetId));
    });

    els.customRow.hidden = state.presetId !== "custom";
    els.resetPreset.textContent = `Reset to ${presetById(state.lastPreset).name}`;

    const activeName = state.presetId === "custom" ? "Custom" : presetById(state.presetId).name;
    els.presetSummary.textContent = `${activeName} · temperature ${state.values.temperature.toFixed(2)} · ${state.values.context.toLocaleString("en-US")} tokens`;

    SLIDERS.forEach((slider) => {
      const input = $(`#f-${slider.key}`, els.fields);
      const output = $(`#f-${slider.key}-out`, els.fields);
      if (input && document.activeElement !== input) input.value = state.values[slider.key];
      if (output) output.textContent = slider.format(state.values[slider.key]);
    });

    $$("[data-context]", els.fields).forEach((button) => {
      button.setAttribute("aria-pressed", String(Number(button.dataset.context) === state.values.context));
    });
    const contextOut = $("#f-context-out", els.fields);
    if (contextOut) contextOut.textContent = `${state.values.context.toLocaleString("en-US")} tokens`;

    if (els.rail) renderRail();
  }


  /* ---------- Character sheet ---------- */

  function packItemsMarkup() {
    const character = state.character;
    const maxHp = maxHpFor(character);
    return character.inventory.map((entry) => {
      const def = ITEMS[entry.id];
      if (!def) return "";
      const usable = def.kind === "consumable" && character.hp < maxHp;
      const action = def.kind === "consumable"
        ? `<button type="button" class="item-use" data-use="${entry.id}" ${usable ? "" : "disabled"}>${usable ? "Use" : "Full"}</button>`
        : '<span class="key-tag">Key</span>';
      return `<li><span class="pack-name">${esc(def.name)}${entry.qty > 1 ? ` ×${entry.qty}` : ""}</span>${action}</li>`;
    }).join("");
  }

  function renderClassPresets() {
    const cls = currentClass();
    els.classPresets.innerHTML = CLASS_PRESETS.map((preset) => `
      <button type="button" class="class-preset" data-class="${preset.id}" aria-pressed="${preset.id === cls.id}" title="${esc(preset.blurb)}">
        <span class="class-preset-sigil">${sigil(preset.sigil)}</span>
        <span class="class-preset-name">${esc(preset.name)}</span>
      </button>
    `).join("");
  }

  function renderAbilities() {
    const character = state.character;
    els.abilities.innerHTML = ABILITY_KEYS.map((key) => `
      <div class="ability">
        <label class="ability-label" for="ability-${key}">${key}</label>
        <input class="ability-score" id="ability-${key}" type="number" min="3" max="18" step="1" inputmode="numeric"
          value="${character.abilities[key]}" data-ability="${key}">
        <span class="ability-mod" id="ability-mod-${key}">${fmtMod(abilityMod(character.abilities[key]))}</span>
      </div>
    `).join("");
  }

  function renderSheetDerived() {
    const character = state.character;
    const cls = currentClass();
    const level = levelFor(character.xp);
    const prof = proficiencyFor(level);
    const saves = cls.saves.map((key) => `${key} ${fmtMod(abilityMod(character.abilities[key]) + prof)}`).join(" · ");
    const skills = cls.skills.map(([name, key]) => `${name} ${fmtMod(abilityMod(character.abilities[key]) + prof)}`).join(" · ");
    els.sheetDerived.innerHTML = `
      <p><b>Initiative</b> ${fmtMod(abilityMod(character.abilities.DEX))} · <b>Passive</b> ${10 + abilityMod(character.abilities.WIS)}</p>
      <p><b>Saves</b> ${saves}</p>
      <p><b>Skills</b> ${skills}</p>
      <p class="sheet-class-blurb">${esc(cls.blurb)}</p>
    `;
  }

  function renderPack() {
    const character = state.character;
    els.pack.innerHTML = `
      <div class="pack-head"><span>${character.gold} gp</span><span>${character.hp}/${maxHpFor(character)} HP</span></div>
      <ul class="pack-list">${packItemsMarkup()}</ul>
    `;
  }

  function renderCampaign() {
    const character = state.character;
    const cls = currentClass();
    const story = activeStory();
    if (!story) {
      els.campaign.innerHTML = `<p class="campaign-brief">No active story. Choose a prebuilt story or create one in Stories.</p>`;
      return;
    }
    const companion = storyCompanion(story);
    const quest = currentQuest(story);
    const done = story.quests.filter((entry) => entry.status === "complete").length;
    const total = story.quests.length;
    const effective = presetById(state.presetId === "custom" ? state.lastPreset : state.presetId);
    const toneName = state.presetId === "custom" ? `Custom · ${effective.name} odds` : effective.name;
    const tone = `${effective.story.dc >= 0 ? "+" : ""}${effective.story.dc} DC · ${effective.story.reward >= 0 ? "+" : ""}${effective.story.reward} rewards`;
    els.campaign.innerHTML = `
      <p class="campaign-row"><span>Story</span><b>${esc(story.title)}</b><a href="#stories">Change</a></p>
      <p class="campaign-row"><span>Companion</span><b>${esc(companion.name)}</b></p>
      <p class="campaign-row"><span>Goal</span><b>${esc(story.goal)}</b></p>
      <p class="campaign-row"><span>Quest</span><b>${esc(story.status === "completed" ? "Story complete" : quest ? quest.title : "No active quest")}</b><span>${done}/${total}</span></p>
      <p class="campaign-row"><span>Story tone</span><b>${esc(toneName)}</b><span>${tone}</span><a href="#engine">Change</a></p>
      <p class="campaign-brief">A ${esc(character.race)} ${esc(cls.name)} of the ${esc(character.background)} background, bound to ${esc(companion.name)} in ${esc(story.title)}. ${story.status === "completed" ? "The story is complete. The world is yours to wander." : "The storyboard sets the key items and where to find them. Follow the quest list."}</p>
    `;
  }

  function renderSheetVitals() {
    const character = state.character;
    const level = levelFor(character.xp);
    const max = maxHpFor(character);
    const hp = Math.max(0, Math.min(max, character.hp));
    els.sheetClassLine.textContent = `${currentClass().name} · Level ${level}`;
    els.sheetHp.textContent = `${hp}/${max}`;
    els.sheetHpFill.style.width = `${max ? Math.round((hp / max) * 100) : 0}%`;
    els.sheetHpFill.classList.toggle("low", hp <= max * 0.34);
    els.sheetHp.classList.toggle("low", hp <= max * 0.34);
    els.sheetAc.textContent = acFor(character);
    els.sheetProf.textContent = `+${proficiencyFor(level)}`;
    els.sheetLevel.textContent = level;
    els.sheetXp.textContent = `${character.xp % 10}/10`;
  }

  function renderCharacter() {
    const character = state.character;
    if (!character) return;
    if (els.charName && document.activeElement !== els.charName) els.charName.value = character.name;
    els.charRace.value = character.race;
    els.charBackground.value = character.background;
    els.sheetSigil.innerHTML = sigil(currentClass().sigil);
    renderSheetVitals();
    renderClassPresets();
    renderAbilities();
    renderSheetDerived();
    renderPack();
    renderCampaign();
  }

  function syncCharacter() {
    const character = state.character;
    if (!character) return;
    const max = maxHpFor(character);
    if (character.hp > max) character.hp = max;
    ABILITY_KEYS.forEach((key) => {
      const mod = $(`#ability-mod-${key}`);
      if (mod) mod.textContent = fmtMod(abilityMod(character.abilities[key]));
    });
    renderSheetVitals();
    renderSheetDerived();
    renderPack();
    renderSelf();
    updateSend();
  }

  function setAbility(key, value) {
    const n = Number(value);
    if (!Number.isFinite(n) || !ABILITY_KEYS.includes(key)) return;
    state.character.abilities[key] = Math.max(3, Math.min(18, Math.round(n)));
    const max = maxHpFor(state.character);
    if (state.character.hp > max) state.character.hp = max;
    persist();
    syncCharacter();
    syncSetupCharacter();
  }

  function applyClass(id) {
    const cls = classPresetById(id);
    if (!cls) return;
    state.character.classId = cls.id;
    state.character.abilities = { ...cls.abilities };
    state.character.inventory = startingInventory(cls);
    state.character.hp = maxHpFor(state.character);
    persist();
    renderCharacter();
    renderSelf();
    renderRail();
    updateSend();
    keepFocus('#class-presets .class-preset[aria-pressed="true"]');
  }

  function longRest() {
    state.character.hp = maxHpFor(state.character);
    persist();
    renderCharacter();
    renderSelf();
    renderRail();
    updateSend();
    keepFocus('#rest');
  }

  function useItem(id) {
    const entry = state.character.inventory.find((item) => item.id === id);
    const def = ITEMS[id];
    if (!entry || !def || def.kind !== "consumable") return;
    const max = maxHpFor(state.character);
    if (state.character.hp >= max) return;
    state.character.hp = Math.min(max, state.character.hp + def.heal);
    entry.qty -= 1;
    if (entry.qty <= 0) state.character.inventory = state.character.inventory.filter((item) => item.id !== id);
    persist();
    renderSelf();
    updateSend();
    renderRail();
    if (currentView() === "character") {
      renderCharacter();
      keepFocus(".pack-list .item-use:not([disabled]), #rest");
    } else {
      keepFocus('.pack-list .item-use:not([disabled]), .self-sheet');
    }
  }

  /* ---------- Focus, gamepad and screen back ---------- */

  const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), textarea:not([disabled]), [tabindex="0"]';
  let inputMode = "pointer";
  let gamepadIndex = null;
  let padPrev = { up: false, down: false, left: false, right: false, a: false, b: false };

  function clearPadFocus() {
    $$(".gamepad-focus").forEach((el) => el.classList.remove("gamepad-focus"));
  }

  function markPadFocus(el) {
    if (!el) return;
    clearPadFocus();
    el.classList.add("gamepad-focus");
  }

  function keepFocus(selector) {
    if (gamepadIndex === null && inputMode !== "keyboard") return;
    requestAnimationFrame(() => {
      const el = document.querySelector(selector);
      if (!el) return;
      el.focus();
      if (gamepadIndex !== null) markPadFocus(el);
    });
  }

  function focusInitial(view) {
    let target = null;
    if (view === "chronicle") target = els.chips.querySelector(".chip") || els.input;
    else if (view === "setup") target = els.setupBody.querySelector(".setup-source .segment[aria-pressed='true']") || els.setupNext;
    else if (view === "stories") target = els.storyActive.querySelector(".primary") || els.storyCatalog.querySelector("button, a");
    else if (view === "character") target = els.classPresets.querySelector('.class-preset[aria-pressed="true"]') || els.charName;
    else if (view === "companions") target = els.companionGrid.querySelector(".companion-card .primary") || els.companionGrid.querySelector(".companion-card .ghost");
    else if (view === "engine") target = els.presetGrid.querySelector('.preset[aria-pressed="true"]') || els.presetGrid.querySelector(".preset");
    if (!target) return;
    target.focus();
    if (gamepadIndex !== null) markPadFocus(target);
  }

  function focusables() {
    const root = els.companionDialog && els.companionDialog.open ? els.companionDialog : document;
    return $$(FOCUSABLE, root).filter((el) =>
      el.offsetParent !== null && !el.closest("[hidden]") && !el.classList.contains("skip")
    );
  }

  function moveFocus(dx, dy) {
    const list = focusables();
    if (!list.length) return;
    const current = document.activeElement;
    if (!list.includes(current)) {
      list[0].focus();
      if (gamepadIndex !== null) markPadFocus(list[0]);
      return;
    }
    // A gamepad adjusts a focused slider; all other moves are spatial.
    if (dx !== 0 && current.matches('input[type="range"]')) {
      if (dx > 0) current.stepUp(); else current.stepDown();
      current.dispatchEvent(new Event("input", { bubbles: true }));
      return;
    }
    const cr = current.getBoundingClientRect();
    const cx = cr.left + cr.width / 2;
    const cy = cr.top + cr.height / 2;
    let best = null;
    let bestScore = Infinity;
    list.forEach((el) => {
      if (el === current) return;
      const r = el.getBoundingClientRect();
      if (r.width < 2 || r.height < 2) return;
      const x = r.left + r.width / 2;
      const y = r.top + r.height / 2;
      const primary = dx ? (x - cx) * dx : (y - cy) * dy;
      if (primary < 4) return;
      const secondary = dx ? Math.abs(y - cy) : Math.abs(x - cx);
      const score = primary + secondary * 1.8;
      if (score < bestScore) {
        bestScore = score;
        best = el;
      }
    });
    if (best) {
      best.focus();
      markPadFocus(best);
    }
  }

  function activateFocus() {
    const el = document.activeElement;
    if (el && (el.tagName === "A" || el.tagName === "BUTTON" || el.tagName === "INPUT" || el.tagName === "TEXTAREA")) {
      el.click();
    }
  }

  // The setup, story, companion and engine screens are pushed from the Chronicle hub; B/Escape pops them.
  function goBack() {
    if (els.companionDialog && els.companionDialog.open) {
      closeCompanionDialog();
      return;
    }
    if (currentView() !== "chronicle") location.hash = "#chronicle";
  }

  function startGamepad(index) {
    if (gamepadIndex !== null) return;
    gamepadIndex = index;
    inputMode = "gamepad";
    padPrev = { up: false, down: false, left: false, right: false, a: false, b: false };
    focusInitial(currentView());
    requestAnimationFrame(pollGamepad);
  }

  function pollGamepad() {
    if (gamepadIndex === null) return;
    const pads = navigator.getGamepads ? navigator.getGamepads() : [];
    const pad = Array.from(pads).find((p) => p && p.index === gamepadIndex);
    if (!pad) {
      gamepadIndex = null;
      return;
    }
    const b = pad.buttons || [];
    const axisX = (pad.axes && pad.axes[0]) || 0;
    const axisY = (pad.axes && pad.axes[1]) || 0;
    const pressed = {
      up: !!(b[12] && b[12].pressed) || axisY < -0.55,
      down: !!(b[13] && b[13].pressed) || axisY > 0.55,
      left: !!(b[14] && b[14].pressed) || axisX < -0.55,
      right: !!(b[15] && b[15].pressed) || axisX > 0.55,
      a: !!(b[0] && b[0].pressed),
      b: !!(b[1] && b[1].pressed),
    };
    const anyPressed = pressed.up || pressed.down || pressed.left || pressed.right || pressed.a || pressed.b;
    if (anyPressed) {
      inputMode = "gamepad";
      if (document.activeElement && document.activeElement !== document.body) markPadFocus(document.activeElement);
    }
    if (pressed.up && !padPrev.up) moveFocus(0, -1);
    if (pressed.down && !padPrev.down) moveFocus(0, 1);
    if (pressed.left && !padPrev.left) moveFocus(-1, 0);
    if (pressed.right && !padPrev.right) moveFocus(1, 0);
    if (pressed.a && !padPrev.a) activateFocus();
    if (pressed.b && !padPrev.b) goBack();
    padPrev = pressed;
    requestAnimationFrame(pollGamepad);
  }

  /* ---------- Wiring ---------- */

  function init() {
    restore();
    buildEngine();
    renderCompanionGrid();
    syncEngine();

    els.compose.addEventListener("submit", sendMessage);

    els.input.addEventListener("input", () => {
      autoGrow();
      updateSend();
    });

    els.input.addEventListener("keydown", (event) => {
      if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
        event.preventDefault();
        els.compose.requestSubmit();
      }
    });

    els.chips.addEventListener("click", (event) => {
      const button = event.target.closest(".chip");
      if (!button) return;
      insertChip(button.dataset.action);
    });

    els.companionGrid.addEventListener("click", (event) => {
      const button = event.target.closest("[data-companion]");
      if (!button) return;
      preselectCompanion(button.dataset.companion);
    });

    els.storyCatalog.addEventListener("click", (event) => {
      const start = event.target.closest("[data-template]");
      if (start) {
        startTemplate(start.dataset.template);
        return;
      }
      const open = event.target.closest("[data-story]");
      if (open) setActiveStory(open.dataset.story);
    });

    els.storyActive.addEventListener("click", (event) => {
      const button = event.target.closest("[data-restart]");
      if (!button) return;
      const story = storyById(button.dataset.restart);
      if (story && window.confirm(`Restart "${story.title}"? Quests, key items, choices and this story's chat will reset. Your character sheet is kept.`)) {
        restartStory(story.id);
      }
    });

    els.setupNext.addEventListener("click", setupNext);
    els.setupBack.addEventListener("click", setupBack);

    els.setupSteps.addEventListener("click", (event) => {
      const button = event.target.closest("[data-setup-step]");
      if (button) setSetupStep(Number(button.dataset.setupStep));
    });

    els.setupBody.addEventListener("click", (event) => {
      const source = event.target.closest("[data-setup-source]");
      if (source) {
        setup.source = source.dataset.setupSource;
        setup.error = "";
        renderSetup();
        return;
      }
      const template = event.target.closest("[data-setup-template]");
      if (template) {
        setup.templateId = template.dataset.setupTemplate;
        setup.error = "";
        renderSetup();
        return;
      }
      const cls = event.target.closest("[data-setup-class]");
      if (cls) {
        applyClass(cls.dataset.setupClass);
        renderSetup();
        keepFocus(`[data-setup-class="${cls.dataset.setupClass}"]`);
        return;
      }
      const companion = event.target.closest("[data-setup-companion]");
      if (companion) {
        setup.companionId = companion.dataset.setupCompanion;
        setup.error = "";
        renderSetup();
        keepFocus(`[data-setup-companion="${companion.dataset.setupCompanion}"]`);
      }
    });

    els.setupBody.addEventListener("input", (event) => {
      const id = event.target.id;
      if (id === "setup-title") setup.title = event.target.value;
      else if (id === "setup-premise") setup.premise = event.target.value;
      else if (id === "setup-goal") setup.goal = event.target.value;
      else if (id === "setup-name") {
        state.character.name = event.target.value.slice(0, 40);
        persist();
        renderSelf();
      } else if (event.target.dataset.setupAbility) {
        setAbility(event.target.dataset.setupAbility, event.target.value);
      }
    });

    els.setupBody.addEventListener("change", (event) => {
      const id = event.target.id;
      if (id === "setup-setting") setup.setting = event.target.value;
      else if (id === "setup-race") {
        state.character.race = event.target.value;
        persist();
        renderSelf();
      } else if (id === "setup-background") {
        state.character.background = event.target.value;
        persist();
        renderSelf();
      } else if (id === "setup-import") {
        const file = event.target.files && event.target.files[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => {
          try {
            const data = JSON.parse(String(reader.result));
            if (!data || typeof data !== "object" || !String(data.title || "").trim()
              || !String(data.premise || "").trim() || !String(data.goal || "").trim()
              || !Array.isArray(data.quests) || !data.quests.length) {
              throw new Error("A storyboard needs a title, premise, goal and at least one quest.");
            }
            setup.importData = data;
            setup.error = "";
            renderSetup();
          } catch (error) {
            setup.importData = null;
            setupFail(error.message || "Could not read that storyboard.");
          }
        };
        reader.onerror = () => setupFail("Could not read that file.");
        reader.readAsText(file);
      }
    });

    els.companionForm.addEventListener("submit", (event) => {
      event.preventDefault();
      const field = (id) => {
        const input = document.getElementById(id);
        return input ? input.value : "";
      };
      const companion = sanitizeCompanion({
        name: field("companion-name"),
        pronouns: field("companion-pronouns"),
        archetype: field("companion-archetype"),
        sigil: field("companion-sigil"),
        scenario: field("companion-scenario"),
        location: field("companion-location"),
        outfit: field("companion-outfit"),
        mood: field("companion-mood"),
        voice: {
          welcome: field("companion-welcome"),
          guarded: field("companion-guarded"),
          open: field("companion-open"),
        },
      }, state.companions.length);
      if (!companion) {
        els.companionError.textContent = "Give the companion a name first.";
        els.companionError.hidden = false;
        return;
      }
      els.companionError.hidden = true;
      afterCompanionAdded(companion);
    });

    els.companionImport.addEventListener("change", () => {
      const file = els.companionImport.files && els.companionImport.files[0];
      if (!file) return;
      els.companionImportError.hidden = true;
      parseCompanionFile(file).then((companion) => {
        afterCompanionAdded(companion);
      }).catch((error) => {
        els.companionImportError.textContent = error.message || "Could not import that companion.";
        els.companionImportError.hidden = false;
      });
      els.companionImport.value = "";
    });

    window.addEventListener("hashchange", () => showView(currentView()));

    els.classPresets.addEventListener("click", (event) => {
      const button = event.target.closest("[data-class]");
      if (button) applyClass(button.dataset.class);
    });

    els.abilities.addEventListener("input", (event) => {
      const input = event.target.closest("[data-ability]");
      if (input) setAbility(input.dataset.ability, input.value);
    });

    els.abilities.addEventListener("focusout", (event) => {
      const input = event.target.closest("[data-ability]");
      if (input) input.value = state.character.abilities[input.dataset.ability];
    });

    els.charName.addEventListener("input", () => {
      state.character.name = els.charName.value.slice(0, 40);
      persist();
      renderSelf();
    });

    els.charName.addEventListener("blur", () => {
      if (!state.character.name.trim()) {
        state.character.name = "Unnamed";
        els.charName.value = "Unnamed";
        persist();
        renderSelf();
      }
    });

    els.charRace.addEventListener("change", () => {
      state.character.race = els.charRace.value;
      persist();
      renderCampaign();
      renderSelf();
    });

    els.charBackground.addEventListener("change", () => {
      state.character.background = els.charBackground.value;
      persist();
      renderCampaign();
      renderSelf();
    });

    els.rest.addEventListener("click", longRest);

    document.addEventListener("click", (event) => {
      const button = event.target.closest("[data-use]");
      if (button) useItem(button.dataset.use);
      if (event.target.closest("[data-open-companion]")) {
        openCompanionDialog(currentView() === "setup" ? "setup" : null);
      }
      if (event.target.closest("[data-close-companion]")) closeCompanionDialog();
    });

    window.addEventListener("gamepadconnected", (event) => {
      if (event.gamepad) startGamepad(event.gamepad.index);
    });
    window.addEventListener("gamepaddisconnected", () => {
      gamepadIndex = null;
      padPrev = { up: false, down: false, left: false, right: false, a: false, b: false };
      clearPadFocus();
    });

    document.addEventListener("keydown", (event) => {
      inputMode = "keyboard";
      clearPadFocus();
      if (event.key === "Escape") goBack();
    }, true);

    document.addEventListener("pointerdown", () => {
      inputMode = "pointer";
      clearPadFocus();
    }, true);

    document.addEventListener("focusin", (event) => {
      if (gamepadIndex !== null && inputMode === "gamepad") {
        markPadFocus(event.target);
      }
    }, true);

    document.addEventListener("focusout", (event) => {
      if (event.target.classList) event.target.classList.remove("gamepad-focus");
    }, true);

    autoGrow();
    showView(currentView());
  }

  init();
})();
