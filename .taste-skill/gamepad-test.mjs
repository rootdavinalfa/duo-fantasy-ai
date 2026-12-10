import { Browser } from "/Users/davinalfarizkypb/.agents/skills/design-taste-frontend/scripts/lib/cdp.mjs";
const browser = await Browser.launch({ width: 1440, height: 900 });
const page = await browser.newPage({ width: 1440, height: 900 });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));
const out = {};
await page.goto("http://localhost:8123/", { settleMs: 900 });

await page.eval(`(() => {
  const fake = { index: 0, buttons: Array.from({ length: 17 }, () => ({ pressed: false, value: 0 })), axes: [0, 0, 0, 0] };
  window.__fakePad = fake;
  Object.defineProperty(navigator, 'getGamepads', { configurable: true, value: () => [fake] });
  const ev = new Event('gamepadconnected');
  Object.defineProperty(ev, 'gamepad', { value: fake });
  window.dispatchEvent(ev);
})()`);
await wait(250);
out.padConnect = await page.eval(`({
  tag: document.activeElement.tagName,
  cls: document.activeElement.className,
  action: document.activeElement.dataset.action,
  ring: document.activeElement.classList.contains('gamepad-focus'),
})`);

await page.eval(`window.__fakePad.buttons[0].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[0].pressed = false`); await wait(150);
out.padActivate = await page.eval(`({ tag: document.activeElement.tagName, id: document.activeElement.id, input: document.querySelector('#input').value, ring: document.activeElement.classList.contains('gamepad-focus') })`);

await page.eval(`window.__fakePad.buttons[13].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[13].pressed = false`); await wait(150);
out.padMove = await page.eval(`({ tag: document.activeElement.tagName, cls: document.activeElement.className, text: document.activeElement.textContent.slice(0, 30), ring: document.activeElement.classList.contains('gamepad-focus') })`);

await page.eval(`window.__fakePad.buttons[0].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[0].pressed = false`); await wait(1250);
out.padStoryAction = await page.eval(`({
  pending: document.querySelector('#messages').getAttribute('aria-busy'),
  scenes: document.querySelectorAll('.msg-scene').length,
  input: document.querySelector('#input').value,
  last: document.querySelector('#messages li:last-child .msg-body')?.textContent.slice(0, 60),
  quest: document.querySelector('.quest-objective')?.textContent,
  detail: document.querySelector('.quest-detail')?.textContent,
  hp: document.querySelector('#self-hp')?.textContent,
})`);

await page.eval(`location.hash = '#stories'`); await wait(350);
out.storiesFocus = await page.eval(`({ hash: location.hash, tag: document.activeElement.tagName, text: document.activeElement.textContent.trim(), ring: document.activeElement.classList.contains('gamepad-focus') })`);
await page.eval(`window.__fakePad.buttons[0].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[0].pressed = false`); await wait(350);
out.padEnter = await page.eval(`({ hash: location.hash, quest: document.querySelector('.quest-objective')?.textContent })`);

await page.eval(`window.__fakePad.buttons[1].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[1].pressed = false`); await wait(300);
out.padBack = await page.eval(`({ hash: location.hash, focus: document.activeElement.className })`);

await page.eval(`window.dispatchEvent(new Event('gamepaddisconnected'))`); await wait(120);
await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true }))`);
await page.eval(`location.hash = '#character'`); await wait(350);
out.characterFocus = await page.eval(`({ hash: location.hash, cls: document.activeElement.className, pressed: document.activeElement.getAttribute('aria-pressed') })`);

await page.eval(`location.hash = '#setup'`); await wait(350);
out.setupFocus = await page.eval(`({ hash: location.hash, cls: document.activeElement.className, text: document.activeElement.textContent.trim(), pressed: document.activeElement.getAttribute('aria-pressed') })`);
await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))`); await wait(350);
out.setupEscape = await page.eval(`({ hash: location.hash })`);

await page.eval(`(() => {
  const ev = new Event('gamepadconnected');
  Object.defineProperty(ev, 'gamepad', { value: window.__fakePad });
  window.dispatchEvent(ev);
})()`);
await wait(200);
await page.eval(`location.hash = '#companions'`); await wait(350);
await page.eval(`(() => { const el = document.querySelector('[data-open-companion]'); el.focus(); })()`); await wait(120);
await page.eval(`window.__fakePad.buttons[0].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[0].pressed = false`); await wait(300);
out.dialogFocus = await page.eval(`({ open: document.querySelector('#companion-dialog')?.open, tag: document.activeElement.tagName, id: document.activeElement.id })`);
await page.eval(`window.__fakePad.buttons[1].pressed = true`); await wait(150);
await page.eval(`window.__fakePad.buttons[1].pressed = false`); await wait(300);
out.dialogClose = await page.eval(`({ open: document.querySelector('#companion-dialog')?.open, hash: location.hash })`);

await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true }))`);
await page.eval(`location.hash = '#stories'`); await wait(350);
out.storiesKeyboard = await page.eval(`({ hash: location.hash, tag: document.activeElement.tagName, text: document.activeElement.textContent.trim() })`);

await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true }))`);
await page.eval(`location.hash = '#companions'`); await wait(350);
out.companionsFocus = await page.eval(`({ hash: location.hash, tag: document.activeElement.tagName, text: document.activeElement.textContent.trim(), href: document.activeElement.getAttribute('href') })`);

await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true }))`);
await page.eval(`location.hash = '#engine'`); await wait(350);
out.engineFocus = await page.eval(`({ hash: location.hash, cls: document.activeElement.className, pressed: document.activeElement.getAttribute('aria-pressed') })`);

await page.eval(`document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))`); await wait(350);
out.escapeBack = await page.eval(`({ hash: location.hash, focus: document.activeElement.className })`);

out.errors = page.consoleErrors;
await browser.close();
console.log(JSON.stringify(out, null, 2));
