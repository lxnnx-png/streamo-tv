/* Player-only fullscreen without reparenting/reloading cross-origin hoster frames. */
(function () {
  'use strict';
  if (window.__tvPlayer) return;
  var focused = null, changes = [], oldMarker = null;
  function rect(el) { return el.getBoundingClientRect(); }
  function visible(el) {
    var r = rect(el), s = getComputedStyle(el);
    return r.width > 100 && r.height > 60 && r.bottom > 0 && r.top < innerHeight &&
      r.right > 0 && r.left < innerWidth && s.display !== 'none' && s.visibility !== 'hidden';
  }
  function find() {
    var best = null, score = 0;
    Array.prototype.forEach.call(document.querySelectorAll('video,iframe'), function (el) {
      if (!visible(el)) return;
      var r = rect(el), value = Math.min(r.width, innerWidth) * Math.min(r.height, innerHeight);
      if (el.tagName === 'VIDEO') value += 1000000 + (!el.paused && !el.ended ? 1000000 : 0);
      else {
        // Prefer hoster frames over unrelated embeds, even if a sidebar advertisement is larger.
        var videoFrame = el.hasAttribute('allowfullscreen') || el.hasAttribute('webkitallowfullscreen') ||
          /voe[.-]|streamtape\.|vidoza\./i.test(el.src) || /fullscreen/.test(el.getAttribute('allow') || '');
        try { videoFrame = videoFrame || !!el.contentDocument.querySelector('video'); } catch (ignored) {}
        if (!videoFrame) return;
        value += 500000;
      }
      if (value > score) { score = value; best = el; }
    });
    if (best && best.tagName === 'VIDEO') {
      var player = best.closest('.jwplayer,.plyr,.video-js,.flowplayer,.fp-player,[data-player],.player');
      if (player && rect(player).width * rect(player).height < rect(best).width * rect(best).height * 4)
        best = player;
    }
    return best;
  }
  function css(el, key, value) {
    changes.push([el,key,el.style.getPropertyValue(key),el.style.getPropertyPriority(key)]);
    el.style.setProperty(key,value,'important');
  }
  function exit() {
    if (!focused) return false;
    for (var i = changes.length - 1; i >= 0; i--) {
      var c = changes[i];
      if (c[2]) c[0].style.setProperty(c[1],c[2],c[3]); else c[0].style.removeProperty(c[1]);
    }
    if (oldMarker === null) focused.removeAttribute('data-stotv-player-focus');
    else focused.setAttribute('data-stotv-player-focus',oldMarker);
    focused = null; changes = []; oldMarker = null;
    window.dispatchEvent(new Event('resize'));
    return true;
  }
  function enter() {
    var target = find();
    if (!target) return false;
    focused = target; oldMarker = target.getAttribute('data-stotv-player-focus');
    target.setAttribute('data-stotv-player-focus','true');
    // Fixed descendants must not inherit a small transformed/clipped containing block.
    // Keep the original DOM parent: moving an iframe would restart the stream.
    for (var p = target.parentElement; p; p = p.parentElement) {
      css(p,'transform','none'); css(p,'perspective','none'); css(p,'filter','none');
      css(p,'contain','none'); css(p,'overflow','visible'); css(p,'clip','auto');
      css(p,'clip-path','none'); css(p,'content-visibility','visible'); css(p,'will-change','auto');
      css(p,'z-index','auto'); css(p,'isolation','auto');
    }
    css(document.documentElement,'overflow','hidden');
    css(document.body,'overflow','hidden'); css(document.body,'background-color','#000');
    var properties = {position:'fixed',top:'0px',left:'0px',right:'auto',bottom:'auto',
      width:'100vw',height:'100vh','max-width':'none','max-height':'none','min-width':'0px',
      'min-height':'0px',margin:'0px',padding:'0px',border:'0px','border-radius':'0px',
      transform:'none','z-index':'2147483646','box-sizing':'border-box',
      'background-color':'#000','object-fit':'contain','aspect-ratio':'auto'};
    Object.keys(properties).forEach(function (key) { css(target,key,properties[key]); });
    Array.prototype.forEach.call(target.querySelectorAll('video'), function (video) {
      css(video,'width','100%'); css(video,'height','100%'); css(video,'max-height','none');
      css(video,'max-width','none'); css(video,'object-fit','contain');
    });
    window.dispatchEvent(new Event('resize'));
    return true;
  }
  window.__tvPlayer = {
    toggle:function () { if (focused) { exit(); return 'exited'; } return enter() ? 'entered' : 'missing'; },
    exit:exit, active:function () { return !!focused; }
  };
  window.addEventListener('pagehide',exit);
}());
