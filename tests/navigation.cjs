/* Real DOM smoke tests; pass PLAYWRIGHT_MODULE if Playwright is outside node_modules. */
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const path = require('node:path');

(async () => {
  const browser = await chromium.launch({executablePath: process.env.CHROMIUM_PATH || '/usr/bin/chromium',
    headless: true, args: ['--no-sandbox']});
  try {
    const page = await browser.newPage({viewport: {width: 960, height: 540}});
    await page.setContent(`<!doctype html><style>
      body{margin:0;background:#101723;color:white;height:1600px}
      button,input,a{position:absolute;width:150px;height:45px}
      #a{left:40px;top:40px}#b{left:240px;top:40px}#c{left:240px;top:140px}
      #field{left:40px;top:140px}#disabled{left:420px;top:40px}
      #bottom{left:240px;top:1200px}#hidden{display:none}
    </style><button id="a">Home</button><button id="b">Series</button>
    <button id="c" onclick="window.clicked=(window.clicked||0)+1">Open</button>
    <input id="field" aria-label="Search"><button id="disabled" disabled>Disabled</button>
    <a id="bottom" href="#end">Next page</a><button id="hidden">Hidden</button>`);
    const script = fs.readFileSync(path.join(__dirname, '../app/src/main/assets/tv-navigation.js'), 'utf8');
    await page.evaluate(script);
    const move = direction => page.evaluate(d => window.__tvNav.move(d), direction);
    const selected = () => page.evaluate(() => {
      const p = window.__tvNav.select();
      return p && document.elementFromPoint(p.x, p.y).id;
    });
    assert.equal(await move('down'), 'selected'); assert.equal(await selected(), 'a');
    await move('right'); assert.equal(await selected(), 'b');
    await move('down'); assert.equal(await selected(), 'c');
    const p = await page.evaluate(() => window.__tvNav.select());
    await page.mouse.click(p.x, p.y);
    assert.equal(await page.evaluate(() => window.clicked), 1);
    await move('left'); assert.equal(await selected(), 'field');
    const field = await page.evaluate(() => window.__tvNav.select());
    await page.mouse.click(field.x, field.y); await page.keyboard.type('Fernbedienung');
    assert.equal(await page.inputValue('#field'), 'Fernbedienung');
    await move('right'); await move('down');
    assert.equal(await selected(), 'bottom');
    assert.ok(await page.evaluate(() => scrollY > 600), 'offscreen targets must scroll into view');
    await page.evaluate(() => { document.getElementById('bottom').remove(); scrollTo(0,0); });
    await move('down'); assert.equal(await selected(), 'a');
    assert.equal(await move('up'), 'top');
    await page.evaluate(() => {
      const el = document.createElement('button'); el.id='dynamic'; el.textContent='Dynamic';
      el.style.cssText='left:240px;top:250px'; document.body.appendChild(el);
    });
    await move('right'); await move('down'); await move('down');
    assert.equal(await selected(), 'dynamic');
    await page.evaluate(() => {
      const modal = document.createElement('div'); modal.id='modal';
      modal.style.cssText='position:fixed;inset:0;z-index:100;background:#222';
      modal.innerHTML='<button id="consent" style="left:100px;top:100px">Consent</button>';
      document.body.appendChild(modal);
    });
    await move('down'); assert.equal(await selected(), 'consent', 'covered background links must be skipped');
    await page.evaluate(script);
    assert.equal(await page.locator('#__stotv_focus_overlay').count(), 1, 'reinjection must not duplicate state');
    assert.equal(await page.evaluate(() => window.__tvNav.playPause()), false);
    console.log('PASS: spatial selection, real click, text entry, scrolling, removed elements, top edge, dynamic links, modal occlusion, reinjection, missing player.');
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode=1; });
