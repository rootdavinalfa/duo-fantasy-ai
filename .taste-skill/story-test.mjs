import { Browser } from "/Users/davinalfarizkypb/.agents/skills/design-taste-frontend/scripts/lib/cdp.mjs";
import { writeFileSync } from "node:fs";

const browser = await Browser.launch({ width: 1440, height: 900 });
const page = await browser.newPage({ width: 1440, height: 900 });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const out = {};
const summary = () => page.eval(`({
  story: document.querySelector('.story-name')?.textContent || '',
  quest: document.querySelector('.quest-objective')?.textContent || '',
  detail: document.querySelector('.quest-detail')?.textContent || '',
  keys: [...document.querySelectorAll('.key-list li')].map((li) => li.textContent.replace(/\\s+/g, ' ').trim()),
  chips: [...document.querySelectorAll('#chips .chip')].map((b) => b.dataset.action),
  hp: document.querySelector('#self-hp')?.textContent || '',
  status: document.querySelector('.story-status')?.textContent || '',
  count: document.querySelector('.quest-count')?.textContent || '',
  scenes: document.querySelectorAll('.msg-scene').length,
  chat: document.querySelectorAll('#messages li').length,
  bond: document.querySelector('.bond-value')?.textContent.trim() || '',
  companion: document.querySelector('#chat-title')?.textContent || '',
})`);
const sendText = async (text) => {
  await page.eval(`(() => {
    const input = document.querySelector('#input');
    input.value = ${JSON.stringify(text)};
    input.dispatchEvent(new Event('input', { bubbles: true }));
    document.querySelector('#compose').requestSubmit();
  })()`);
  await wait(1150);
};
const rest = async () => {
  await page.eval(`location.hash='#character'`); await wait(250);
  await page.eval(`document.querySelector('#rest').click()`); await wait(180);
  await page.eval(`location.hash='#chronicle'`); await wait(320);
};

await page.goto("http://localhost:8123/", { settleMs: 900 });
out.initial = await summary();

// Wizard with high stats: checks use ability + class proficiency.
await page.eval(`location.hash='#character'`); await wait(300);
await page.eval(`document.querySelector('[data-class="wizard"]').click()`); await wait(250);
for (const key of ["STR", "DEX", "CON", "INT", "WIS", "CHA"]) {
  await page.eval(`(() => { const el=document.querySelector('#ability-${key}'); el.value='18'; el.dispatchEvent(new Event('input',{bubbles:true})); })()`);
  await wait(80);
}
out.character = await page.eval(`({ cls: document.querySelector('#sheet-class-line').textContent, hp: document.querySelector('#sheet-hp').textContent, ac: document.querySelector('#sheet-ac').textContent })`);
await page.eval(`location.hash='#chronicle'`); await wait(350);

// Follow the storyboard to completion using the generated story-action chip.
let actions = 0;
while (actions < 40) {
  const state = await summary();
  if (state.status.includes("Completed")) break;
  if (state.hp.startsWith("0/")) await rest();
  const chip = state.chips[0];
  if (!chip) break;
  await sendText(chip);
  actions += 1;
}
out.actions = actions;
out.completed = await summary();
out.completedScenes = await page.eval(`[...document.querySelectorAll('.msg-scene')].slice(-4).map((s) => ({
  title: s.querySelector('h3')?.textContent,
  check: s.querySelector('.scene-check')?.textContent,
  effects: s.querySelector('.scene-effects')?.textContent,
}))`);

// Post-completion is proactive: no scene, no story or meter change.
const beforePost = await summary();
const freeChip = (await summary()).chips[0];
if (freeChip) await sendText(freeChip);
const afterPost = await summary();
out.post = { before: beforePost, after: afterPost, chip: freeChip };

// Story detail: quest list, key items, catalog, status.
await page.eval(`location.hash='#stories'`); await wait(400);
out.storyView = await page.eval(`({
  title: document.querySelector('.story-active-copy h2')?.textContent,
  status: document.querySelector('.story-active-side .story-status')?.textContent,
  progress: document.querySelector('.story-progress')?.textContent,
  questStatuses: [...document.querySelectorAll('.quest-status')].map((el) => el.textContent),
  questDescriptions: [...document.querySelectorAll('.quest-row-desc')].map((el) => el.textContent),
  keyItems: [...document.querySelectorAll('.key-items li')].map((li) => li.textContent.replace(/\\s+/g, ' ').trim()),
  catalog: [...document.querySelectorAll('.story-card')].map((c) => ({ title: c.querySelector('h3')?.textContent, status: c.querySelector('.story-card-status')?.textContent, action: c.querySelector('button, .story-card-active')?.textContent })),
  hasRestart: !!document.querySelector('[data-restart]'),
  hasEnter: !!document.querySelector('a[href="#chronicle"].primary'),
})`);

// Restart the completed story after confirmation.
await page.eval(`window.confirm = () => true`);
await page.eval(`document.querySelector('[data-restart]').click()`); await wait(400);
out.restarted = await page.eval(`({
  status: document.querySelector('.story-active-side .story-status')?.textContent,
  progress: document.querySelector('.story-progress')?.textContent,
  questStatuses: [...document.querySelectorAll('.quest-status')].map((el) => el.textContent),
  keysFound: [...document.querySelectorAll('.key-items li.found')].length,
})`);

// A free action while a story is active delays it but does not advance it.
await page.eval(`location.hash='#chronicle'`); await wait(320);
const beforeDelay = await summary();
await sendText("*I tell Lyra a joke about the rain.*");
const afterDelay = await summary();
out.delay = { before: beforeDelay, after: afterDelay };
await page.eval(`location.hash='#stories'`); await wait(320);

// Switch to another story without beating the current one.
await page.eval(`document.querySelector('[data-template="ashen-keep"]').click()`); await wait(400);
out.switched = await page.eval(`({
  story: document.querySelector('.story-active-copy h2')?.textContent,
  companion: document.querySelector('.story-active-meta')?.textContent,
  activeCards: [...document.querySelectorAll('.story-card.active h3')].map((h) => h.textContent),
  progress: document.querySelector('.story-progress')?.textContent,
})`);

// Create a custom story through the setup wizard.
await page.eval(`location.hash='#setup'`); await wait(350);
await page.eval(`document.querySelector('[data-setup-source="create"]').click()`); await wait(200);
await page.eval(`(() => {
  const put = (id, value) => { const el = document.getElementById(id); el.value = value; el.dispatchEvent(new Event('input', { bubbles: true })); };
  put('setup-title', 'The Sunken Bell');
  put('setup-premise', 'A drowned town wakes under a bell that should not ring.');
  put('setup-goal', 'Ring the bell before the tide returns.');
  const setting = document.querySelector('#setup-setting'); setting.value = 'wood'; setting.dispatchEvent(new Event('change', { bubbles: true }));
  document.querySelector('#setup-next').click();
})()`);
await wait(300);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('[data-setup-companion="fen"]').click()`); await wait(200);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(650);
out.customStarted = await page.eval(`({ chat: document.querySelector('#chat-title')?.textContent, story: document.querySelector('#side-story-title')?.textContent })`);
await page.eval(`location.hash='#stories'`); await wait(400);
out.custom = await page.eval(`({
  story: document.querySelector('.story-active-copy h2')?.textContent,
  meta: document.querySelector('.story-active-meta')?.textContent,
  status: document.querySelector('.story-active-side .story-status')?.textContent,
  quests: [...document.querySelectorAll('.quest-row-title')].map((el) => el.textContent),
  keyItems: [...document.querySelectorAll('.key-items .key-name')].map((el) => el.textContent),
  catalogHasCustom: [...document.querySelectorAll('.story-card h3')].some((h) => h.textContent === 'The Sunken Bell'),
})`);
await page.eval(`location.hash='#chronicle'`); await wait(350);
out.customChat = await page.eval(`({
  companion: document.querySelector('#chat-title')?.textContent,
  firstScene: document.querySelector('.msg-scene .scene-text')?.textContent,
  welcome: [...document.querySelectorAll('.msg-them .msg-body')][0]?.textContent,
  chips: [...document.querySelectorAll('#chips .chip')].map((b) => b.dataset.action),
})`);

// Import a storyboard JSON.
const importPath = "/Users/davinalfarizkypb/Project/fantasy-ai/.taste-skill/import-story.json";
writeFileSync(importPath, JSON.stringify({
  title: "The Lantern Road",
  premise: "A road that only exists between dusk and dawn.",
  goal: "Light the last lantern before dawn.",
  setting: "wood",
  quests: [
    { title: "The First Lantern", description: "Find the Lantern Key in the hollow oak. Use it at the first lantern.", findLocation: "The hollow oak", keyItem: "Lantern Key", keyItemDescription: "A brass key with a wick for a tooth.", useLocation: "The first lantern", ability: "WIS", dc: 12 },
    { title: "The Last Lantern", description: "Find the Wick of Dawn at the sunken shrine. Use it at the last lantern.", findLocation: "The sunken shrine", keyItem: "Wick of Dawn", keyItemDescription: "A thread of light that does not burn.", useLocation: "The last lantern", ability: "INT", dc: 13 },
  ],
}, null, 2));
await page.eval(`location.hash='#setup'`); await wait(350);
await page.eval(`document.querySelector('[data-setup-source="import"]').click()`); await wait(200);
await page.send("DOM.enable");
const doc = await page.send("DOM.getDocument");
const inputNode = await page.send("DOM.querySelector", { nodeId: doc.root.nodeId, selector: "#setup-import" });
await page.send("DOM.setFileInputFiles", { files: [importPath], nodeId: inputNode.nodeId });
await wait(700);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('[data-setup-companion="mira"]').click()`); await wait(150);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(650);
out.importedStarted = await page.eval(`({ chat: document.querySelector('#chat-title')?.textContent, story: document.querySelector('#side-story-title')?.textContent })`);
await page.eval(`location.hash='#stories'`); await wait(400);
out.imported = await page.eval(`({
  story: document.querySelector('.story-active-copy h2')?.textContent,
  meta: document.querySelector('.story-active-meta')?.textContent,
  quests: [...document.querySelectorAll('.quest-row-title')].map((el) => el.textContent),
  keyItems: [...document.querySelectorAll('.key-items .key-name')].map((el) => el.textContent),
  error: document.querySelector('#import-error')?.hidden === false ? document.querySelector('#import-error').textContent : null,
})`);

// Full persistence: reload and verify stories, active story, quest progress, sheet.
await page.eval(`location.hash='#chronicle'`); await wait(300);
const savedBefore = await page.eval(`localStorage.getItem('personaforge.prototype.v1')`);
await page.goto("http://localhost:8123/", { settleMs: 900 });
out.reloaded = await page.eval(`({
  companion: document.querySelector('#chat-title')?.textContent,
  story: document.querySelector('.story-name')?.textContent,
  quest: document.querySelector('.quest-objective')?.textContent,
  chips: [...document.querySelectorAll('#chips .chip')].map((b) => b.dataset.action),
  hp: document.querySelector('#self-hp')?.textContent,
  savedVersion: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).version,
  stories: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).stories.length,
  active: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).activeStoryId,
})`);

// Corrupt primary: backup loads.
await page.eval(`localStorage.setItem('personaforge.prototype.v1', '{broken')`);
await page.goto("http://localhost:8123/", { settleMs: 900 });
out.backup = await page.eval(`({
  story: document.querySelector('.story-name')?.textContent,
  hp: document.querySelector('#self-hp')?.textContent,
  companion: document.querySelector('#chat-title')?.textContent,
})`);

// v2 migration: old per-persona save becomes a prebuilt story.
await page.eval(`(() => {
  const current = JSON.parse(localStorage.getItem('personaforge.prototype.v1.bak'));
  const legacyStory = current.stories.find((story) => story.templateId === 'gilded-archive');
  const legacy = {
    version: 2,
    personaId: 'lyra',
    presetId: current.presetId,
    lastPreset: current.lastPreset,
    values: current.values,
    character: current.character,
    chats: { lyra: legacyStory.chat },
    meters: { lyra: legacyStory.meters },
    story: { lyra: { act: 1, progress: 1, objective: 'Crack the astral seal' } },
    lastReply: { lyra: 0 },
  };
  localStorage.setItem('personaforge.prototype.v1', JSON.stringify(legacy));
  localStorage.removeItem('personaforge.prototype.v1.bak');
})()`);
await page.goto("http://localhost:8123/", { settleMs: 900 });
out.migrated = await page.eval(`({
  story: document.querySelector('.story-name')?.textContent,
  companion: document.querySelector('#chat-title')?.textContent,
  messages: document.querySelectorAll('#messages li').length,
  hp: document.querySelector('#self-hp')?.textContent,
  version: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).version,
})`);

out.errors = page.consoleErrors;
await browser.close();
console.log(JSON.stringify(out, null, 2));
