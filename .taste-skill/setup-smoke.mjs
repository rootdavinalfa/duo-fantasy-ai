import { Browser } from "/Users/davinalfarizkypb/.agents/skills/design-taste-frontend/scripts/lib/cdp.mjs";

const browser = await Browser.launch({ width: 1440, height: 900 });
const page = await browser.newPage({ width: 1440, height: 900 });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const out = {};

await page.goto("http://localhost:8123/", { settleMs: 700 });
await page.eval(`localStorage.clear()`);
await page.goto("http://localhost:8123/", { settleMs: 800 });

out.initial = await page.eval(`({
  title: document.title,
  story: document.querySelector('#side-story-title')?.textContent,
  nav: [...document.querySelectorAll('.sidebar .nav a')].map((a) => a.textContent.trim()),
  view: location.hash,
})`);

await page.eval(`location.hash='#setup'`);
await wait(400);
out.setup0 = await page.eval(`({
  title: document.querySelector('#setup-title')?.textContent,
  steps: [...document.querySelectorAll('.setup-step')].map((b) => ({ text: b.textContent.trim(), active: b.classList.contains('active') })),
  stories: document.querySelectorAll('.setup-story').length,
  next: document.querySelector('#setup-next')?.textContent,
  selected: document.querySelector('.setup-story[aria-pressed="true"]')?.textContent.slice(0, 30),
})`);

await page.eval(`document.querySelector('[data-setup-source="create"]').click()`);
await wait(200);
out.create = await page.eval(`({
  fields: ['setup-title','setup-premise','setup-goal','setup-setting'].map((id) => !!document.getElementById(id)),
  source: document.querySelector('[data-setup-source="create"]')?.getAttribute('aria-pressed'),
})`);

await page.eval(`(() => {
  document.querySelector('#setup-title').value = 'The Lantern Road';
  document.querySelector('#setup-title').dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('#setup-premise').value = 'A road that only appears after dark.';
  document.querySelector('#setup-premise').dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('#setup-goal').value = 'Light the last lantern before dawn.';
  document.querySelector('#setup-goal').dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('#setup-next').click();
})()`);
await wait(300);
out.setup1 = await page.eval(`({
  step: [...document.querySelectorAll('.setup-step')].findIndex((b) => b.classList.contains('active')),
  classes: document.querySelectorAll('.setup-classes .class-preset').length,
  name: document.querySelector('#setup-name')?.value,
  abilities: document.querySelectorAll('[data-setup-ability]').length,
})`);

await page.eval(`document.querySelector('[data-setup-class="wizard"]').click()`);
await wait(200);
await page.eval(`(() => {
  const name = document.querySelector('#setup-name');
  name.value = 'Ilsa Vane';
  name.dispatchEvent(new Event('input', { bubbles: true }));
  document.querySelector('#setup-next').click();
})()`);
await wait(300);
out.setup2 = await page.eval(`({
  step: [...document.querySelectorAll('.setup-step')].findIndex((b) => b.classList.contains('active')),
  companions: document.querySelectorAll('.setup-companion').length,
  selected: document.querySelector('.setup-companion[aria-pressed="true"]')?.textContent.slice(0, 30),
  canAdd: !!document.querySelector('[data-open-companion]'),
})`);

await page.eval(`document.querySelector('[data-open-companion]').click()`);
await wait(250);
out.dialog = await page.eval(`({
  open: document.querySelector('#companion-dialog')?.open,
  name: !!document.querySelector('#companion-name'),
  import: !!document.querySelector('#companion-import'),
})`);

await page.eval(`(() => {
  const set = (id, value) => { const el = document.getElementById(id); el.value = value; };
  set('companion-name', 'Wren Ash');
  set('companion-pronouns', 'they/them');
  set('companion-archetype', 'Lantern keeper');
  set('companion-sigil', 'sun');
  set('companion-scenario', 'They keep the last lit lantern on the road and have stopped expecting company.');
  set('companion-location', 'The lantern road');
  set('companion-welcome', 'The lantern lifts. "You are late, but the road kept a place for you."');
  set('companion-guarded', '"The dark is patient. Do not spend your trust on it."');
  set('companion-open', '"I am glad the road chose you."');
  document.querySelector('#companion-form').requestSubmit();
})()`);
await wait(350);
out.created = await page.eval(`({
  open: document.querySelector('#companion-dialog')?.open,
  selected: document.querySelector('.setup-companion[aria-pressed="true"]')?.textContent.slice(0, 40),
  customCard: [...document.querySelectorAll('.setup-companion')].some((b) => b.textContent.includes('Wren Ash')),
})`);

await page.eval(`document.querySelector('#setup-next').click()`);
await wait(300);
out.review = await page.eval(`({
  step: [...document.querySelectorAll('.setup-step')].findIndex((b) => b.classList.contains('active')),
  story: [...document.querySelectorAll('.setup-review .panel')].map((p) => p.querySelector('h2')?.textContent),
  next: document.querySelector('#setup-next')?.textContent,
})`);

await page.eval(`document.querySelector('#setup-next').click()`);
await wait(700);
out.begun = await page.eval(`({
  hash: location.hash,
  appTitle: document.querySelector('#chat-title')?.textContent,
  story: document.querySelector('#side-story-title')?.textContent,
  messages: document.querySelectorAll('#messages li').length,
  first: document.querySelector('#messages .msg-them .msg-body')?.textContent.slice(0, 60),
})`);

await page.eval(`location.hash='#companions'`);
await wait(350);
out.roster = await page.eval(`({
  count: document.querySelectorAll('.companion-card').length,
  custom: [...document.querySelectorAll('.companion-card')].filter((c) => c.textContent.includes('Wren Ash')).length,
  note: document.querySelector('#companions-note')?.textContent,
})`);

await page.eval(`location.reload()`);
await wait(900);
out.reloaded = await page.eval(`({
  story: document.querySelector('#side-story-title')?.textContent,
  title: document.querySelector('#chat-title')?.textContent,
  custom: [...document.querySelectorAll('.companion-card')].filter((c) => c.textContent.includes('Wren Ash')).length,
  version: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).version,
  companions: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).companions.length,
  stories: JSON.parse(localStorage.getItem('personaforge.prototype.v1')).stories.length,
})`);

out.errors = page.consoleErrors;
await browser.close();
console.log(JSON.stringify(out, null, 2));
