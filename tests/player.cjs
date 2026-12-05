const { chromium } = require(process.env.PLAYWRIGHT_MODULE || 'playwright');
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');

(async () => {
  const browser = await chromium.launch({executablePath:process.env.CHROMIUM_PATH || '/usr/bin/chromium',
    headless:true,args:['--no-sandbox']});
  try {
    const page = await browser.newPage({viewport:{width:1280,height:720}});
    const media = 'data:video/mp4;base64,' + fs.readFileSync(path.join(__dirname,
      '../app/src/androidTest/assets/corners-16x9.mp4')).toString('base64');
    const script = fs.readFileSync(path.join(__dirname,'../app/src/main/assets/tv-player.js'),'utf8');
    await page.setContent(`<style>body{margin:0}#wrapper{transform:translateX(90px) scale(.8);overflow:hidden;width:640px;height:250px;position:relative;z-index:0}
      video{width:640px;height:360px;object-fit:cover}#header{position:fixed;inset:0 0 auto;height:30px;z-index:999;background:red}</style>
      <div id="header"></div><div id="wrapper"><video id="video" loop muted playsinline src="${media}"></video></div>
      <button id="play" onclick="video.play()">Play</button>`);
    await page.click('#play');
    await page.waitForFunction(() => video.currentTime > .1 && video.readyState >= 2);
    await page.evaluate(script);
    const original = await page.locator('#wrapper').getAttribute('style');
    assert.equal(await page.evaluate(() => __tvPlayer.toggle()),'entered');
    const bounds = await page.locator('#video').boundingBox();
    assert.deepEqual(bounds,{x:0,y:0,width:1280,height:720});
    assert.equal(await page.locator('#video').evaluate(el => getComputedStyle(el).objectFit),'contain');
    assert.equal(await page.evaluate(() => document.elementFromPoint(50,10).id),'video','header must not cover focused video');
    assert.equal(await page.evaluate(() => video.paused),false);
    assert.equal(await page.evaluate(() => __tvPlayer.toggle()),'exited');
    assert.equal(await page.locator('#wrapper').getAttribute('style'),original === null ? '' : original);
    assert.equal(await page.locator('#video').evaluate(el => getComputedStyle(el).objectFit),'cover');

    // An opaque-origin frame reproduces the same DOM boundary as an external VOE embed.
    const child = `<style>html,body{margin:0;width:100%;height:100%;background:black}video{width:100%;height:100%;object-fit:contain}</style>
      <video id="v" loop muted playsinline onclick="this.play()" src="${media}"></video>
      <script>parent.postMessage('boot','*')</script>`;
    await page.setContent(`<script>window.boots=0;addEventListener('message',e=>{if(e.data==='boot')boots++})</script>
      <div style="transform:translateX(50px);overflow:hidden;height:280px"><iframe id="player" allowfullscreen sandbox="allow-scripts" style="width:640px;height:360px;border:0"></iframe></div>`);
    await page.locator('#player').evaluate((el,html) => el.srcdoc=html,child);
    const frame = page.frameLocator('#player');
    await frame.locator('#v').click();
    await frame.locator('#v').evaluate(v => v.play());
    await page.waitForFunction(() => boots===1);
    await page.evaluate(script);
    assert.equal(await page.locator('#player').evaluate(el => el.contentDocument),null);
    assert.equal(await page.evaluate(() => __tvPlayer.toggle()),'entered');
    assert.deepEqual(await page.locator('#player').boundingBox(),{x:0,y:0,width:1280,height:720});
    await page.waitForTimeout(400);
    assert.equal(await frame.locator('#v').evaluate(v => v.paused),false);
    assert.equal(await page.evaluate(() => boots),1,'resizing must not reload the stream');
    await page.evaluate(() => __tvPlayer.exit());
    assert.equal(await page.evaluate(() => boots),1);
    assert.equal(await page.locator('#player').evaluate(el => Math.round(el.getBoundingClientRect().height)),360);
    await page.evaluate(script);
    assert.equal(await page.evaluate(() => __tvPlayer.active()),false);
    await page.setContent('<iframe style="width:900px;height:500px" title="advertisement"></iframe>');
    await page.evaluate(script);
    assert.equal(await page.evaluate(() => __tvPlayer.toggle()),'missing','unrelated iframe is not a player');
    console.log('PASS: decoded inline video; unclipped player-only sizing; contain aspect ratio; style restoration; opaque-origin player; playback survives entry/exit; no iframe reload; unrelated embeds ignored.');
  } finally { await browser.close(); }
})().catch(e => {console.error(e);process.exitCode=1;});
