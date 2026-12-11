// Render each Balise artboard (and key states) at 390x844 @2x, save PNGs, and report mechanical layout faults.
import { chromium } from 'playwright';
const dir = new URL('../mockups', import.meta.url).pathname;
const out = process.argv[2];
const shots = [
  ['Onboarding', '', []], ['Onboarding-2', '', ['next']], ['Onboarding-3', '', ['next', 'next', 'board']], ['Onboarding-4', '', ['next', 'next', 'next']],
  ['Main', '', []], ['Main-lift', '?phase=lift', []], ['Day', '', []], ['Run', '', []], ['Air', '', []], ['Snow', '', []], ['Crew', '', []], ['Crew-resort', '', ['resort']], ['Settings', '', []], ['Settings-board', '', ['setboard']], ['Settings-nobaro', '?barometer=missing', []]
].filter(([n]) => !process.argv[3] || n.startsWith(process.argv[3]));
const browser = await chromium.launch({ executablePath: '/usr/bin/chromium' });
const timer = setTimeout(() => { console.error('timeout'); process.exit(2); }, 120000);
try {
  const ctx = await browser.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });
  const page = await ctx.newPage();
  const errs = []; page.on('pageerror', (e) => errs.push(e.message)); page.on('console', (m) => m.type() === 'error' && errs.push(m.text()));
  for (const [name, q, steps] of shots) {
    const file = name.split('-')[0];
    await page.setViewportSize({ width: 390, height: file === 'Settings' ? 1680 : 844 });
    await page.goto(`file://${dir}/${file}.dc.html${q}`); await page.waitForLoadState('networkidle');
    await page.evaluate(() => document.fonts.ready);
    for (const s of steps) {
      if (s === 'next') await page.evaluate(() => window.__dc.setState({ step: window.__dc.state.step + 1 }));
      if (s === 'board') await page.evaluate(() => window.__dc.setState({ sport: 'Snowboard' }));
      if (s === 'setboard') await page.evaluate(() => window.__dc.setState({ sport: 'Board' }));
      if (s === 'resort') await page.evaluate(() => window.__dc.setState({ scope: '[RESORT]' }));
    }
    await page.waitForTimeout(2200);
    const r = await page.evaluate(() => {
      const root = document.querySelector('x-dc > div'); const nav = document.querySelector('nav');
      const navTop = nav ? nav.getBoundingClientRect().top : 844;
      const faults = []; let maxBottom = 0;
      const col = root.querySelector(':scope > div');
      if (col) for (const c of col.children) maxBottom = Math.max(maxBottom, c.getBoundingClientRect().bottom);
      for (const el of root.querySelectorAll('*')) {
        if (nav && nav.contains(el)) continue;
        const b = el.getBoundingClientRect(); if (!b.width) continue;
        if (b.right > 390.5 || b.left < -0.5) faults.push(`x-overflow ${el.tagName} "${(el.textContent || '').trim().slice(0, 30)}" ${Math.round(b.left)}..${Math.round(b.right)}`);
        if (el.scrollWidth > el.clientWidth + 1 && getComputedStyle(el).overflow === 'visible' && el.children.length === 0) faults.push(`text-overflow ${el.tagName} "${el.textContent.trim().slice(0, 30)}"`);
      }
      const icons = [...document.querySelectorAll('.i')].filter((e) => e.getBoundingClientRect().width > e.getBoundingClientRect().height * 1.6).map((e) => e.textContent);
      if (icons.length) faults.push('icon-not-rendered: ' + icons.join(','));
      const holes = document.body.innerText.match(/\{\{[^}]*\}\}/g); if (holes) faults.push('raw-hole ' + holes.join(','));
      return { navTop: Math.round(navTop), contentBottom: Math.round(maxBottom), faults };
    });
    await page.screenshot({ path: `${out}/${name}.png` });
    console.log(name, JSON.stringify(r));
  }
  console.log('errors', JSON.stringify(errs));
} finally { clearTimeout(timer); await browser.close(); }
