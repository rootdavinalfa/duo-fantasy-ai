import { Browser } from "/Users/davinalfarizkypb/.agents/skills/design-taste-frontend/scripts/lib/cdp.mjs";

const browser = await Browser.launch({ width: 1440, height: 900 });
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

async function fresh(width, height) {
  const page = await browser.newPage({ width, height });
  await page.goto("http://localhost:8123/", { settleMs: 700 });
  await page.eval(`localStorage.clear()`);
  await page.goto("http://localhost:8123/", { settleMs: 700 });
  return page;
}

const page = await fresh(1440, 900);
await page.eval(`location.hash='#setup'`); await wait(250);
await page.eval(`document.querySelector('[data-setup-source="create"]').click()`); await wait(150);
await page.eval(`(() => {
  const put = (id, value) => { const el = document.getElementById(id); el.value = value; el.dispatchEvent(new Event('input', { bubbles: true })); };
  put('setup-title', 'The Lantern Road');
  put('setup-premise', 'A road that only appears after dark, and the keeper who waits on it.');
  put('setup-goal', 'Light the last lantern before dawn.');
  document.querySelector('#setup-next').click();
})()`);
await wait(300);
await page.screenshot({ path: ".taste-skill/shot-setup-character.jpg", fullPage: true });
await page.eval(`document.querySelector('[data-setup-class="wizard"]').click(); document.querySelector('#setup-next').click()`); await wait(300);
await page.screenshot({ path: ".taste-skill/shot-setup-companion.jpg", fullPage: true });
await page.eval(`document.querySelector('[data-open-companion]').click()`); await wait(250);
await page.screenshot({ path: ".taste-skill/shot-companion-dialog.jpg" });
await page.eval(`document.querySelector('[data-close-companion]').click()`); await wait(150);
await page.eval(`document.querySelector('#setup-next').click()`); await wait(300);
await page.screenshot({ path: ".taste-skill/shot-setup-review.jpg", fullPage: true });

await page.eval(`location.hash='#stories'`); await wait(350);
await page.screenshot({ path: ".taste-skill/shot-stories.jpg", fullPage: true });

const mobile = await fresh(390, 844);
await mobile.eval(`location.hash='#companions'`); await wait(350);
await mobile.screenshot({ path: ".taste-skill/shot-mobile-companions.jpg" });
await mobile.eval(`location.hash='#setup'`); await wait(300);
await mobile.screenshot({ path: ".taste-skill/shot-mobile-setup.jpg" });
await mobile.eval(`document.querySelector('[data-setup-source="import"]').click()`); await wait(200);
await mobile.screenshot({ path: ".taste-skill/shot-mobile-import.jpg" });

await browser.close();
console.log("done");
