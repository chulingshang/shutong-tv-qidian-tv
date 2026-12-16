// Presentation only. Follow Gecko's application color scheme without reading login data.
(function () {
  'use strict';
  const media = window.matchMedia('(prefers-color-scheme: dark)');
  const styleId = 'shutong-page-theme';
  const stateKey = '__shutongPageTheme';

  // Only the regions we actually repaint are allowed to force light text. Unknown
  // site cards outside these regions keep their own light surface and dark text
  // instead of becoming light-on-light.
  const chrome = [
    'header', 'nav', 'footer', 'dialog', '[role="dialog"]',
    '.header', '.header-wrap', '.footer', '.footer-wrap', '.nav', '.nav-wrap',
    '.top-nav', '.main-nav', '.site-nav', '.q-header',
    '.dialog', '.dialog-box', '.modal-box', '.popup-box', '.qidian-dialog',
    '.qd-dialog', '.layer-box'
  ];
  const content = [
    // Qidian desktop book detail, catalog and reader.
    '.book-info', '.book-intro', '.book-content-wrap', '.book-content',
    '.volume-wrap', '.volume', '[id="j-catalogWrap"]', '.catalog-wrap', '.catalog-content-wrap',
    // Qidian desktop lists, rankings, search and bookcase rows.
    '.book-img-text', '.book-img-text li', '.book-mid-info', '.book-right-info',
    '.rank-body', '.rank-list', '.rank-view-list', '.rank-page',
    '.classify-wrap', '.classify-box', '.left-box', '.right-box',
    '.search-result-page', '.search-list', '.result-list', '.res-book-item',
    '.book-result-item', '.book-info-title',
    // Qidian personal bookshelf / bookcase rows.
    '.shelf-wrap', '.shelf-content', '.book-shelf-wrap', '.shelf-list',
    '.bookcase-wrap', '.bookcase-list', '.personal-sideBar', '.personal-main',
    // Current detail layout (including CSS-module hashed spellings).
    '.detail__header', '.detail__header-detail', '.detail__summary',
    '.detail__summary__wrapper', '.detail__summary__content', '.detail__chapters',
    '.tags-wrapper', '[class*="bookInfoContainer"]', '[class*="_bookInfoContainer_"]',
    '[class*="_bookDesc_"]', '[class*="_bookName_"]',
    // Reader text.
    '.read-main-wrap', '.read-content-wrap', '.read-content', '.read-section',
    '.chapter-content', '.chapter-name', '.main-text-wrap', '[id="chaptercontent"]'
  ];
  const login = [
    '.login-wrap', '.login-box', '.login-form', '.login-container', '.qd-login',
    '.yw-login', '.web-login-wrap', '.login-switch-wrap', '.login-tab-wrap',
    '.login-input-mode', '.login-mode', '.login-common-wrap', '.other-way',
    '.pact', '.auto-login-box', '.reg-wrap', '.login-tabs', '.login-tab'
  ];
  const filters = ['.select-wrap', '.select-list', '.site'];
  const textScopes = chrome.concat(content, login, filters);
  // Outer wrappers are painted dark but keep their inherited site text color;
  // only the known content scopes above force light text. An unknown white card
  // nested in a wrapper therefore stays dark-on-white instead of light-on-white.
  const surfaces = Array.from(new Set(textScopes.concat([
    '.book-detail-wrap', '.book-information', '.login-area-wrap'
  ])));
  const scope = surfaces.join(',\n');
  const textScope = textScopes.join(',\n');
  const textElements = [
    'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'p', 'div', 'li', 'dt', 'dd', 'td', 'th',
    'blockquote', 'pre', 'figcaption', 'caption', 'label', 'legend', 'span',
    'strong', 'b', 'em', 'small', 'font', 'u'
  ].join(',');
  const buttons = [
    'button', '[role="button"]', 'a[class*="btn" i]', 'a[class*="button" i]',
    '.btn', '.button', '.red-btn', '.blue-btn', '.more-btn',
    'input[type="button"]', 'input[type="submit"]', 'input[type="reset"]'
  ].join(',');
  const qr = [
    '.qrcode', '.qr-code', '.qrcode-wrap', '.qr-code-wrap', '.qrCode', '.qrCode-wrap',
    '[id*="qrcode" i]', '[id*="qr-code" i]', '[class*="qrcode" i]',
    '[class*="qr-code" i]', '[class*="qrCode" i]', '[class*="qr_code" i]'
  ].join(',');
  const muted = [
    '.author', '.intro', '.book-intro', '.book-intro p', '.book-desc', '.bookDesc',
    '.update', '.chapter-name', '.book-state', '.gray', '.muted', '.desc', '.summary',
    '.detail__summary__content', '[class*="_bookDesc_"]'
  ].join(',');
  const tags = [
    'span.tag', 'em.tag', 'a.tag', '.tag a', '.tag span', '.tag em',
    '.tags .tag', '.tags a', '.tags span',
    '.tag-list a', '.tag-list span',
    '.book-tag', '.book-tags a', '.book-tags span', '.book-tag-item', '.book-tags em',
    '[class*="bookTag"] a', '[class*="bookTag"] span',
    '[class*="tagContainer"] a', '[class*="tagContainer"] span'
  ].join(',');

  const css = `
html[data-shutong-theme="dark"] {
  color-scheme: dark !important;
  --shutong-bg: #15171a;
  --shutong-surface: #1d2024;
  --shutong-surface-2: #252a30;
  --shutong-text: #ece7df;
  --shutong-heading: #f6f1e9;
  --shutong-muted: #c5beb4;
  --shutong-link: #f4b6a2;
  --shutong-line: #3d434b;
  --shutong-accent: #e77762;
  background-color: #15171a !important;
  accent-color: var(--shutong-accent) !important;
}
html[data-shutong-theme="dark"] body {
  background-color: var(--shutong-bg) !important;
}
html[data-shutong-theme="dark"] :is(html, body, .wrap, .page, .page-wrap) {
  background-color: var(--shutong-bg) !important;
}
html[data-shutong-theme="dark"] :is(${scope}) {
  background-color: var(--shutong-surface) !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) {
  color: var(--shutong-text) !important;
}
html[data-shutong-theme="dark"] :is(img, picture, source, video, canvas, svg, object, embed, iframe,
[class*="cover" i], [class*="banner" i], [class*="poster" i], [class*="thumbnail" i]) {
  filter: none !important;
  mix-blend-mode: normal !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) :is(${textElements}):where(:not(.ui-checkbox):not(.ui-radio)) {
  color: var(--shutong-text) !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) :is(h1, h2, h3, h4, h5, h6,
.book-name, .book-title, .bookName, .book-info-title,
.detail__header-detail__title, [class*="_bookName_"]) {
  color: var(--shutong-heading) !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) :is(${muted}) {
  color: var(--shutong-muted) !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) a:not([class*="btn" i]):not([class*="button" i]):not([role="button"]) {
  color: var(--shutong-link) !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) a:not([class*="btn" i]):not([class*="button" i]):not([role="button"]):hover {
  color: #ffd6c9 !important;
}
html[data-shutong-theme="dark"] :is(${textScope}) :is(${tags}) {
  color: var(--shutong-text) !important;
  background-color: var(--shutong-surface-2) !important;
  border-color: var(--shutong-line) !important;
}
html[data-shutong-theme="dark"] body :is(${buttons}) :is(span, strong, b, em, small, font, u, div, p) {
  color: inherit !important;
}
html[data-shutong-theme="dark"] :is(input:not([type="checkbox"]):not([type="radio"]):not([type="button"]):not([type="submit"]):not([type="reset"]):not([type="image"]):not([type="range"]):not([type="color"]):not([type="file"]), textarea, select) {
  color: var(--shutong-text) !important;
  background-color: var(--shutong-surface-2) !important;
  border-color: #737a82 !important;
  caret-color: var(--shutong-text) !important;
}
html[data-shutong-theme="dark"] :is(input, textarea)::placeholder {
  color: #aaa49b !important;
}
html[data-shutong-theme="dark"] :is(input[type="checkbox"], input[type="radio"], progress) {
  accent-color: var(--shutong-accent) !important;
}
html[data-shutong-theme="dark"] :is(${qr}):is(${qr}) {
  background-color: #fff !important;
  color: #151412 !important;
  color-scheme: light !important;
  border-color: #d4d4d4 !important;
}
html[data-shutong-theme="dark"] body :is(${qr}) :is(div, span, p, a, strong, b, em, small, label, li, button) {
  color: #151412 !important;
}
html[data-shutong-theme="dark"] :is(${qr}) a:not([class*="btn" i]):not([class*="button" i]):not([role="button"]) {
  color: #151412 !important;
}
html[data-shutong-theme="dark"] :is(${qr}) a:not([class*="btn" i]):not([class*="button" i]):not([role="button"]):hover {
  color: #151412 !important;
}
html[data-shutong-theme="dark"] dialog::backdrop {
  background-color: rgba(0, 0, 0, 0.68) !important;
}
html[data-shutong-theme="dark"] ::selection {
  color: #1a1412;
  background-color: #e7a08d;
}
`;

  function apply() {
    const root = document.documentElement;
    if (!root) return false;
    let style = document.getElementById(styleId);
    if (!style) {
      style = document.createElement('style');
      style.id = styleId;
      style.textContent = css;
      root.appendChild(style);
    } else if (style.textContent !== css) {
      style.textContent = css;
    }
    root.setAttribute('data-shutong-theme', media.matches ? 'dark' : 'light');
    return true;
  }

  let state = window[stateKey];
  if (!state) {
    state = { apply: apply, observer: null };
    window[stateKey] = state;
    const onSchemeChange = function () { state.apply(); };
    if (media.addEventListener) media.addEventListener('change', onSchemeChange);
    else if (media.addListener) media.addListener(onSchemeChange);
  } else {
    // A newer content-script copy replaces the callback without adding a second listener.
    state.apply = apply;
  }

  if (!apply() && !state.observer) {
    const observer = new MutationObserver(function () {
      if (state.apply()) {
        observer.disconnect();
        state.observer = null;
      }
    });
    state.observer = observer;
    observer.observe(document, { childList: true, subtree: true });
  }
})();
