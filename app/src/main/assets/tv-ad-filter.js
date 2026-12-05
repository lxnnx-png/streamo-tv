/* Hide marked ad slots, including banners inserted after the page loads. */
(function () {
  'use strict';
  if (window.__stotvAdFilter) return;
  document.addEventListener('click', function (event) {
    var link = event.target.closest('a[target="_blank"][href]');
    if (!link || (link.protocol !== 'https:' && link.protocol !== 'http:')) return;
    if (link.origin === location.origin ||
        (event.isTrusted && link.origin === 'https://filmo.to')) link.target = '_self';
  }, true);
  var selectors = [
    'ins.adsbygoogle', 'iframe[id^="google_ads_iframe"]', '[data-ad-slot]',
    '[data-ad-unit]', '[data-ad-banner]', '[data-ad-overlay]',
    '.ad-banner', '.ad-overlay', '.ad-popup', '#ad-banner', '#ad-overlay', '#ad-popup'
  ];
  var rules = selectors.join(',') + '{display:none!important}';
  if (typeof CSSStyleSheet.prototype.replaceSync === 'function' && 'adoptedStyleSheets' in document) {
    var sheet = new CSSStyleSheet();
    sheet.replaceSync(rules);
    document.adoptedStyleSheets = document.adoptedStyleSheets.concat(sheet);
  } else {
    var style = document.createElement('style');
    style.textContent = rules;
    document.documentElement.appendChild(style);
  }
  window.__stotvAdFilter = true;
}());
