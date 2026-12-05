/* Runs only in the top document. Cross-origin player controls use the native pointer. */
(function () {
  'use strict';
  if (window.__tvNav) { window.__tvNav.refresh(); return; }
  var current = null;
  var selector = 'a[href],button,input:not([type="hidden"]),select,textarea,summary,' +
    '[role="button"],[role="link"],[tabindex],video,iframe,[onclick]';
  var frame = document.createElement('div');
  frame.id = '__stotv_focus_overlay';
  frame.setAttribute('aria-hidden', 'true');
  frame.style.cssText = 'position:fixed;display:none;pointer-events:none;z-index:2147483647;' +
    'box-sizing:border-box;border:3px solid #f0f0f0;border-radius:6px;' +
    'box-shadow:0 0 0 2px #171717,0 0 12px #ffffff42;';
  document.documentElement.appendChild(frame);

  function visible(el) {
    if (!el || !el.isConnected || el.disabled || el.getAttribute('aria-disabled') === 'true' ||
        el.closest('[inert],[aria-hidden="true"]') || el === frame) return false;
    var s = getComputedStyle(el), r = el.getBoundingClientRect();
    return s.visibility !== 'hidden' && s.display !== 'none' && Number(s.opacity) !== 0 &&
      r.width >= 6 && r.height >= 6 && r.right > 0 && r.left < innerWidth;
  }
  function inViewport(el) {
    var r = el.getBoundingClientRect();
    return r.bottom > 0 && r.top < innerHeight;
  }
  function hitPoint(el) {
    var r = el.getBoundingClientRect();
    var x = (Math.max(1, r.left) + Math.min(innerWidth - 1, r.right)) / 2;
    var y = (Math.max(1, r.top) + Math.min(innerHeight - 1, r.bottom)) / 2;
    return {x:x, y:y};
  }
  function uncovered(el) {
    if (!inViewport(el)) return true;
    var p = hitPoint(el), top = document.elementFromPoint(p.x, p.y);
    return !!top && (top === el || el.contains(top));
  }
  function candidates() {
    return Array.prototype.filter.call(document.querySelectorAll(selector), function (el) {
      return visible(el) && uncovered(el);
    });
  }
  function paint() {
    if (!visible(current) || !inViewport(current)) { frame.style.display = 'none'; return; }
    var r = current.getBoundingClientRect();
    frame.style.left = Math.max(0, r.left - 3) + 'px';
    frame.style.top = Math.max(0, r.top - 3) + 'px';
    frame.style.width = Math.min(r.width + 6, innerWidth) + 'px';
    frame.style.height = r.height + 6 + 'px';
    frame.style.display = 'block';
  }
  function set(el) {
    if (current && current !== el) current.dispatchEvent(new MouseEvent('mouseout', {bubbles:true}));
    current = el;
    if (el) {
      el.scrollIntoView({block:'nearest', inline:'nearest', behavior:'instant'});
      // Hover menus can expose their links without clicking or triggering the keyboard.
      el.dispatchEvent(new MouseEvent('mouseover', {bubbles:true}));
      el.dispatchEvent(new MouseEvent('mouseenter', {bubbles:false}));
    }
    paint();
  }
  function first(items) {
    var shown = items.filter(inViewport);
    shown.sort(function (a,b) {
      var ar = a.getBoundingClientRect(), br = b.getBoundingClientRect();
      return ar.top * 2 + ar.left - br.top * 2 - br.left;
    });
    return shown[0] || null;
  }
  function move(direction) {
    var items = candidates();
    if (!visible(current) || !inViewport(current) || !uncovered(current)) {
      var initial = first(items);
      if (initial) { set(initial); return 'selected'; }
      window.scrollBy(0, direction === 'up' ? -innerHeight * 0.65 : innerHeight * 0.65);
      return 'scrolled';
    }
    var r = current.getBoundingClientRect(), cx = (r.left+r.right)/2, cy = (r.top+r.bottom)/2;
    var horizontal = direction === 'left' || direction === 'right';
    var sign = direction === 'left' || direction === 'up' ? -1 : 1;
    var best = null, score = Infinity;
    items.forEach(function (el) {
      if (el === current || el.contains(current) || current.contains(el)) return;
      var b = el.getBoundingClientRect(), dx = (b.left+b.right)/2-cx, dy = (b.top+b.bottom)/2-cy;
      var along = (horizontal ? dx : dy) * sign, across = Math.abs(horizontal ? dy : dx);
      if (along <= 4) return;
      var value = along + across * 2 + across * across / Math.max(along, 1);
      if (value < score) { score = value; best = el; }
    });
    if (best) { set(best); return 'selected'; }
    if (direction === 'up' && window.scrollY <= 1) return 'top';
    if (!horizontal) { window.scrollBy(0, sign * innerHeight * 0.65); paint(); }
    return 'edge';
  }
  function select() {
    if (!visible(current) || !uncovered(current) || !inViewport(current)) set(first(candidates()));
    if (!current) return null;
    var p = hitPoint(current);
    // Android synthesizes a real touch here so input fields and user-gesture players work.
    return {x:p.x,y:p.y,w:innerWidth,h:innerHeight};
  }
  function playPause() {
    var videos = Array.prototype.slice.call(document.querySelectorAll('video'));
    document.querySelectorAll('iframe').forEach(function (f) {
      try { videos = videos.concat(Array.prototype.slice.call(f.contentDocument.querySelectorAll('video'))); }
      catch (ignored) { /* Cross-origin player: use pointer mode. */ }
    });
    var v = videos.filter(function (item) { return !item.paused; })[0] || videos[0];
    if (!v) return false;
    if (v.paused) { var p = v.play(); if (p && p.catch) p.catch(function () {}); }
    else v.pause();
    return true;
  }
  window.__tvNav = {move:move,select:select,playPause:playPause,refresh:paint,
    clear:function () { current = null; paint(); }};
  window.addEventListener('scroll', paint, true);
  window.addEventListener('resize', paint);
  // Re-evaluate dynamically inserted links on each key; only repaint after DOM updates.
  var queued = false;
  new MutationObserver(function (records) {
    if (queued || records.every(function (record) { return record.target === frame; })) return;
    queued = true;
    requestAnimationFrame(function () { queued = false; paint(); });
  }).observe(document.documentElement, {childList:true,subtree:true,attributes:true,
    attributeFilter:['style','class','hidden','disabled']});
}());
