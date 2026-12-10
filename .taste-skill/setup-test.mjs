import { Browser } from "/Users/davinalfarizkypb/.agents/skills/design-taste-frontend/scripts/lib/cdp.mjs";
import { writeFileSync } from "node:fs";

const browser = await Browser.launch({ width: 1440, height: 900 });
const page = await browser.newPage({ width: 1440, height: 900 });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const out = {};
const summary = () => page.eval(`({
  view: location.hash,
  chat: document.querySelector('#chat-title')?.textContent || '',
  story: document.querySelector('#side-story-title')?.textContent || '',
  sideMeta: document.querySelector('#side-story-meta')?.textContent || '',
  messages: document.querySelectorAll('#messages li').length,
  first: document.querySelector('#messages .msg-them .msg-body')?.textContent.slice(0, 50) || '',
  quests: document.querySelectorAll('.quest-row').length,
  progress: document.querySelector('.story-progress')?.textContent || '',
  status: document.querySelector('.story-active-side .story-status')?.textContent || '',
  companions: document.querySelectorAll('.companion-card').length,
  customCards: [...document.querySelectorAll('.companion-card')].filter((c) => c.textContent.includes('Custom')).length,
})`);

const go = async (hash) => { await page.eval(`location.hash=${JSON.stringify(hash)}`); await wait(350); };

await page.goto("http://localhost:8123/", { settleMs: 700 });
await page.eval(`localStorage.clear()`);
await page.goto("http://localhost:8123/", { settleMs: 700 });

out.shell = await page.eval(`({
  nav: [...document.querySelectorAll('.sidebar .nav a')].map((a) => a.textContent.trim()),
  characterInNav: [...document.querySelectorAll('.sidebar .nav a')].some((a) => a.getAttribute('href') === '#character'),
  campaign: document.querySelector('#side-story-title')?.textContent,
  sheetLink: !!document.querySelector('.side-campaign a[href="#character"]'),
  sheetInHeader: !!document.querySelector('#chat-self a[href="#character"]'),
})`);

// 1. Prebuilt through the wizard: story -> character -> fixed companion -> begin.
await go('#setup');
await page.eval(`document.querySelector('[data-setup-template="ashmoor-blight"]').click()`);
await page.eval(`document.querySelector('#setup-next').click()`);
await wait(250);
await page.eval(`(() => {
  const name = document.querySelector('#setup-name');
  name.value = 'Ilsa Vane';
  name.dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('[data-setup-class="rogue"]').click();
  document.querySelector('#setup-next').click();
})()`);
await wait(300);
out.prebuiltCompanion = await page.eval(`({
  step: [...document.querySelectorAll('.setup-step')].findIndex((b) => b.classList.contains('active')),
  fixed: document.querySelector('.setup-fixed h2')?.textContent,
  cards: document.querySelectorAll('.setup-companion').length,
})`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
out.prebuiltReview = await page.eval(`({
  names: [...document.querySelectorAll('.setup-review .panel h2')].map((h) => h.textContent),
  button: document.querySelector('#setup-next')?.textContent,
})`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(700);
out.prebuiltBegun = await summary();

// 2. Create a story through the wizard and choose a companion.
await go('#setup');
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
out.sharedSheet = await page.eval(`({
  step: [...document.querySelectorAll('.setup-step')].findIndex((b) => b.classList.contains('active')),
  name: document.querySelector('#setup-name')?.value,
  cls: document.querySelector('.setup-classes .class-preset[aria-pressed="true"]')?.textContent.trim(),
})`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('[data-setup-companion="fen"]').click()`); await wait(200);
out.createdCompanionChoice = await page.eval(`document.querySelector('.setup-companion[aria-pressed="true"]')?.textContent.replace(/\\s+/g, ' ').trim().slice(0, 60)`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(650);
out.createdBegun = await summary();
out.createdChat = await page.eval(`({
  first: document.querySelector('#messages .msg-them .msg-body')?.textContent,
  chain: document.querySelector('#chips .chip')?.dataset.action,
})`);

// 3. Add a custom companion from the roster dialog.
await go('#companions');
await page.eval(`document.querySelector('[data-open-companion]').click()`); await wait(250);
await page.eval(`(() => {
  const set = (id, value) => { const el = document.getElementById(id); el.value = value; };
  set('companion-name', 'Wren Ash');
  set('companion-pronouns', 'they/them');
  set('companion-archetype', 'Lantern keeper');
  set('companion-sigil', 'sun');
  set('companion-scenario', 'They keep the last lit lantern on the road and have stopped expecting company.');
  set('companion-location', 'The lantern road');
  set('companion-mood', 'Quiet');
  set('companion-welcome', 'The lantern lifts. "You are late, but the road kept a place for you."');
  set('companion-guarded', '"The dark is patient. Do not spend your trust on it."');
  set('companion-open', '"I am glad the road chose you."');
  document.querySelector('#companion-form').requestSubmit();
})()`);
await wait(400);
out.customRoster = await summary();

// 4. New story with the custom companion: she must be selectable and speak first.
await go('#setup');
await page.eval(`document.querySelector('[data-setup-source="create"]').click()`); await wait(200);
await page.eval(`(() => {
  const put = (id, value) => { const el = document.getElementById(id); el.value = value; el.dispatchEvent(new Event('input', { bubbles: true })); };
  put('setup-title', 'The Lantern Road');
  put('setup-premise', 'A road that only appears after dark.');
  put('setup-goal', 'Light the last lantern before dawn.');
  document.querySelector('#setup-next').click();
})()`);
await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
out.customChoice = await page.eval(`({
  customAvailable: [...document.querySelectorAll('.setup-companion')].some((b) => b.textContent.includes('Wren Ash')),
  count: document.querySelectorAll('.setup-companion').length,
})`);
await page.eval(`document.querySelector('[data-setup-companion^="custom-"]').click()`); await wait(200);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
out.customReview = await page.eval(`({
  names: [...document.querySelectorAll('.setup-review .panel h2')].map((h) => h.textContent),
  pronouns: [...document.querySelectorAll('.setup-review .panel')].map((p) => p.textContent).find((t) => t.includes('They keep')),
})`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(650);
out.customBegun = await summary();
out.customWelcome = await page.eval(`document.querySelector('#messages .msg-them .msg-body')?.textContent`);

// Send a turn; the custom voice replies and bond moves.
await page.eval(`(() => {
  const input = document.querySelector('#input');
  input.value = '*I lift the lantern and walk beside them.*';
  input.dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('#compose').requestSubmit();
})()`);
await wait(1200);
out.customTurn = await page.eval(`({
  chat: document.querySelector('#chat-title')?.textContent,
  last: document.querySelector('#messages li:last-child .msg-body')?.textContent.slice(0, 50),
  bond: document.querySelector('.bond-value')?.textContent.trim(),
  errors: window.__errors || [],
})`);

// 5. Import a companion JSON from the dialog.
const companionPath = "/Users/davinalfarizkypb/Project/fantasy-ai/.taste-skill/import-companion.json";
writeFileSync(companionPath, JSON.stringify({
  name: "Mara Voss",
  pronouns: "she/her",
  archetype: "Storm cartographer",
  sigil: "wand",
  scenario: "She maps roads that move after rain.",
  location: "The drowned coast",
  voice: { welcome: '"The map is wrong again. Good."', guarded: '"Weather first. Trust after."', open: '"You read the sky like a local."' },
}, null, 2));
await go('#companions');
await page.eval(`document.querySelector('[data-open-companion]').click()`); await wait(200);
await page.send("DOM.enable");
const doc = await page.send("DOM.getDocument");
const inputNode = await page.send("DOM.querySelector", { nodeId: doc.root.nodeId, selector: "#companion-import" });
await page.send("DOM.setFileInputFiles", { files: [companionPath], nodeId: inputNode.nodeId });
await wait(700);
out.importedCompanion = await page.eval(`({
  dialogOpen: document.querySelector('#companion-dialog')?.open,
  cards: document.querySelectorAll('.companion-card').length,
  found: [...document.querySelectorAll('.companion-card')].some((c) => c.textContent.includes('Mara Voss')),
  custom: [...document.querySelectorAll('.companion-card')].some((c) => c.textContent.includes('Mara Voss') && c.textContent.includes('Custom')),
  error: document.querySelector('#companion-import-error')?.hidden === false ? document.querySelector('#companion-import-error').textContent : null,
})`);

// 6. Import a storyboard through the wizard.
const storyPath = "/Users/davinalfarizkypb/Project/fantasy-ai/.taste-skill/import-story.json";
writeFileSync(storyPath, JSON.stringify({
  title: "The Glass Orchard",
  premise: "Every tree in the orchard is a promise someone broke.",
  goal: "Return the last shard before the orchard closes.",
  setting: "wood",
  startLocation: "The orchard gate",
  quests: [
    { title: "The First Shard", description: "Find the Glass Shard at the root bridge. Use it at the orchard gate.", findLocation: "The root bridge", keyItem: "Glass Shard", keyItemDescription: "A shard that shows a different sky.", useLocation: "The orchard gate", ability: "WIS", dc: 12 },
    { title: "The Last Shard", description: "Find the Orchard Key in the hollow oak. Use it at the glass tree.", findLocation: "The hollow oak", keyItem: "Orchard Key", keyItemDescription: "A key grown, not cut.", useLocation: "The glass tree", ability: "INT", dc: 13 },
  ],
}, null, 2));
await go('#setup');
await page.eval(`document.querySelector('[data-setup-source="import"]').click()`); await wait(200);
const setupDoc = await page.send("DOM.getDocument");
const storyInput = await page.send("DOM.querySelector", { nodeId: setupDoc.root.nodeId, selector: "#setup-import" });
await page.send("DOM.setFileInputFiles", { files: [storyPath], nodeId: storyInput.nodeId });
await wait(700);
out.importParsed = await page.eval(`({
  name: document.querySelector('.setup-import-file strong')?.textContent,
  quests: document.querySelector('.setup-import-file span')?.textContent,
})`);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('[data-setup-companion="mira"]').click()`); await wait(150);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(250);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(700);
out.importedStoryBegun = await summary();
out.importedQuest = await page.eval(`({
  quest: document.querySelector('.quest-objective')?.textContent,
  detail: document.querySelector('.quest-detail')?.textContent,
})`);

// 7. Switch story without completing, then restart the custom story.
await go('#stories');
out.catalog = await page.eval(`[...document.querySelectorAll('.story-card h3')].map((h) => h.textContent)`);
await page.eval(`document.querySelector('[data-story="gilded-archive"]').click()`); await wait(400);
out.switched = await page.eval(`document.querySelector('.story-active-copy h2')?.textContent`);
await page.eval(`window.confirm = () => true`);
await page.eval(`document.querySelector('[data-restart]').click()`); await wait(400);
out.restarted = await page.eval(`({
  title: document.querySelector('.story-active-copy h2')?.textContent,
  status: document.querySelector('.story-active-side .story-status')?.textContent,
  progress: document.querySelector('.story-progress')?.textContent,
  keys: document.querySelectorAll('.key-items li.found').length,
})`);

// 8. Persistence: reload and verify stories, active story, custom companions.
await page.eval(`location.hash='#chronicle'`); await wait(300);
await page.goto("http://localhost:8123/", { settleMs: 900 });
out.reloaded = await page.eval(`({
  chat: document.querySelector('#chat-title')?.textContent || '',
  story: document.querySelector('#side-story-title')?.textContent,
  nav: [...document.querySelectorAll('.sidebar .nav a')].map((a) => a.textContent.trim()),
  save: (() => { const s = JSON.parse(localStorage.getItem('personaforge.prototype.v1')); return { version: s.version, stories: s.stories.length, companions: s.companions.length, active: s.activeStoryId }; })(),
})`);
await go('#companions');
out.reloadedCompanions = await page.eval(`({
  cards: document.querySelectorAll('.companion-card').length,
  custom: [...document.querySelectorAll('.companion-card')].filter((c) => c.textContent.includes('Custom')).length,
  names: [...document.querySelectorAll('.companion-card h2')].map((h) => h.textContent),
})`);

// 9. v3 save upgrades without losing the built-in campaign.
await page.eval(`(() => {
  const raw = JSON.parse(localStorage.getItem('personaforge.prototype.v1'));
  raw.version = 3;
  delete raw.companions;
  localStorage.setItem('personaforge.prototype.v1', JSON.stringify(raw));
  localStorage.removeItem('personaforge.prototype.v1.bak');
})()`);
await page.goto("http://localhost:8123/", { settleMs: 900 });
out.migrated3 = await page.eval(`({
  version: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).version,
  companions: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).companions.length,
  stories: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).stories.length,
  active: document.querySelector('#side-story-title')?.textContent,
  chat: document.querySelector('#chat-title')?.textContent || '',
})`);

out.errors = page.consoleErrors;
await browser.close();
console.log(JSON.stringify(out, null, 2));
