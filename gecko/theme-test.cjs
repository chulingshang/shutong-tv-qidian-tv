// Theme lifecycle + CSS contract + real computed-style regression.
// No npm dependencies. The browser pass uses an installed Edge/Chrome in headless
// mode when available; set SHUTONG_BROWSER to an executable to choose one.
'use strict';
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const cp = require('node:child_process');

const SCRIPT_PATH = path.join(__dirname, 'src/main/assets/reader/theme.js');
const FIXTURE_PATH = path.join(__dirname, 'theme-fixtures/site.html');
const DARK = 'html[data-shutong-theme="dark"]';
const script = fs.readFileSync(SCRIPT_PATH, 'utf8');

function runPage(initialDark, deferRoot, modern) {
  const children = [];
  const attributes = {};
  let change;
  let mutation;
  let disconnected = false;
  let observers = 0;
  let observed = 0;
  let listeners = 0;
  let styleWrites = 0;
  const root = {
    appendChild(node) { children.push(node); },
    setAttribute(key, val) { attributes[key] = val; }
  };
  const document = {
    documentElement: deferRoot ? null : root,
    getElementById(id) { return children.find(n => n.id === id); },
    createElement(tag) {
      const node = { tagName: tag };
      let text = '';
      Object.defineProperty(node, 'textContent', {
        get() { return text; },
        set(value) { text = String(value); styleWrites++; }
      });
      return node;
    }
  };
  const media = { matches: initialDark };
  if (modern) {
    media.addEventListener = (name, fn) => {
      assert.equal(name, 'change');
      listeners++;
      change = fn;
    };
  } else {
    media.addListener = fn => { listeners++; change = fn; };
  }
  const context = {
    document,
    window: { matchMedia(query) { assert.equal(query, '(prefers-color-scheme: dark)'); return media; } },
    MutationObserver: class {
      constructor(fn) { observers++; mutation = fn; }
      observe() { observed++; }
      disconnect() { disconnected = true; }
    }
  };
  vm.runInNewContext(script, context);
  if (deferRoot) {
    assert.equal(children.length, 0, 'No stylesheet before a documentElement exists');
    assert.equal(observed, 1);
    document.documentElement = root;
    mutation();
    assert.ok(disconnected, 'Root observer stops as soon as it can apply the theme');
  }
  assert.equal(attributes['data-shutong-theme'], initialDark ? 'dark' : 'light');
  assert.equal(children.length, 1);
  assert.equal(listeners, 1);
  media.matches = !initialDark;
  change();
  assert.equal(attributes['data-shutong-theme'], initialDark ? 'light' : 'dark');
  assert.equal(children.length, 1, 'Live switching reuses the stylesheet without reloading');
  assert.equal(styleWrites, 1, 'Live switching only changes the root attribute');
  vm.runInNewContext(script, context);
  assert.equal(children.length, 1, 'Reinjection must be idempotent');
  assert.equal(listeners, 1, 'Reinjection must not duplicate media listeners');
  assert.equal(styleWrites, 1, 'Reinjection must not rewrite the same stylesheet');
  media.matches = initialDark;
  change();
  assert.equal(attributes['data-shutong-theme'], initialDark ? 'dark' : 'light');
  return children[0].textContent;
}

let css;
for (const dark of [true, false]) {
  for (const defer of [true, false]) {
    for (const modern of [true, false]) css = runPage(dark, defer, modern);
  }
}
console.log('Web page theme: 8 startup/live-switch/reinjection VM cases passed');

// ---- CSS contract -----------------------------------------------------------
assert.match(css, /\.qrcode/);

const rules = [];
for (const match of css.matchAll(/([^{}]+)\{([^{}]*)\}/g)) {
  rules.push({ selector: match[1].trim(), body: match[2].trim() });
}
assert.ok(rules.length >= 12, 'Expected layered dark-theme rules');
assert.doesNotMatch(css, /@(?:media|import|supports)/i, 'Theme is driven by the root attribute, not a second media query');

function declarations(body) {
  return body.split(';').map(s => s.trim()).filter(Boolean).map(s => {
    const at = s.indexOf(':');
    assert.ok(at > 0, 'Malformed declaration: ' + s);
    return { prop: s.slice(0, at).trim().toLowerCase(), value: s.slice(at + 1).trim() };
  });
}
function plain(value) { return value.replace(/\s*!important\s*$/i, '').trim(); }
function valueOf(list, prop) {
  const found = list.find(d => d.prop === prop);
  return found ? found.value : null;
}
function ruleWith(fragment) {
  const rule = rules.find(r => r.selector.includes(fragment));
  assert.ok(rule, 'Missing CSS rule containing: ' + fragment);
  return rule;
}

for (const rule of rules) {
  assert.ok(rule.selector.startsWith(DARK), 'Every rule must be dark-only so light mode is a no-op: ' + rule.selector.slice(0, 80));
  for (const d of declarations(rule.body)) {
    assert.ok(!/^background(?:-image|-repeat|-size|-position|-attachment|-origin|-clip)?$/.test(d.prop),
      'Never wipe or replace background images: ' + d.prop);
    assert.ok(!['display', 'visibility', 'opacity', 'content', 'transform', 'animation', 'transition'].includes(d.prop),
      'Presentation must not hide, move or rewrite content: ' + d.prop);
    assert.ok(!/backdrop-filter/.test(d.prop));
    if (d.prop === 'filter') assert.equal(plain(d.value), 'none', 'The only filter declaration may be the media guard');
    if (d.prop === 'mix-blend-mode') assert.equal(plain(d.value), 'normal');
  }
}
assert.doesNotMatch(css, /invert\(|hue-rotate\(|grayscale\(|sepia\(|brightness\(|contrast\(|saturate\(|blur\(/i);

const mediaGuard = ruleWith(':is(img, picture, source, video, canvas, svg');
for (const token of ['img', 'picture', 'source', 'video', 'canvas', 'svg', '[class*="cover"', '[class*="banner"', '[class*="poster"', '[class*="thumbnail"']) {
  assert.ok(mediaGuard.selector.includes(token), 'Media guard must explicitly protect ' + token);
}
assert.equal(plain(valueOf(declarations(mediaGuard.body), 'filter')), 'none');
assert.equal(plain(valueOf(declarations(mediaGuard.body), 'mix-blend-mode')), 'normal');

const surfaces = ruleWith('.book-info,');
assert.equal(plain(valueOf(declarations(surfaces.body), 'background-color')), 'var(--shutong-surface)');
assert.equal(declarations(surfaces.body).some(d => d.prop === 'color'), false,
  'Outer wrappers are painted dark without forcing light text on unknown child cards');
const surfaceText = rules.find(r => r.selector.includes('.book-info,') && declarations(r.body).some(d => d.prop === 'color'));
assert.ok(surfaceText, 'Known content scopes need light text');
assert.equal(plain(valueOf(declarations(surfaceText.body), 'color')), 'var(--shutong-text)');
assert.ok(!surfaces.selector.includes('.book-wrap'), 'Do not paint cover-capable .book-wrap containers');
for (const token of ['.book-info', '.book-intro', '.book-img-text', '.read-content', '.login-wrap', '.detail__summary__content', '[class*="_bookDesc_"]']) {
  assert.ok(surfaces.selector.includes(token), 'Theme should cover ' + token);
}

const bodyRule = rules.find(r => r.selector === DARK + ' body');
assert.ok(bodyRule);
assert.equal(declarations(bodyRule.body).some(d => d.prop === 'color'), false,
  'Do not force body text light: unknown white cards outside themed scopes must inherit the site color');
const rootRule = rules.find(r => r.selector === DARK);
assert.ok(rootRule);
const tokens = {};
for (const d of declarations(rootRule.body)) if (d.prop.startsWith('--shutong-')) tokens[d.prop] = plain(d.value);

const textRule = ruleWith(' :is(h1,h2,h3,h4,h5,h6,p,div,li,dt,dd,td,th,blockquote,pre,figcaption,caption,label,legend,span,strong,b,em,small,font,u)');
assert.equal(plain(valueOf(declarations(textRule.body), 'color')), 'var(--shutong-text)');
assert.ok(textRule.selector.includes(':not(.ui-checkbox):not(.ui-radio)'), 'Custom checkbox/radio glyphs keep their own colors');
const headingRule = ruleWith('.detail__header-detail__title');
assert.equal(plain(valueOf(declarations(headingRule.body), 'color')), 'var(--shutong-heading)');
const mutedRule = ruleWith('.detail__summary__content,[class*="_bookDesc_"]');
assert.equal(plain(valueOf(declarations(mutedRule.body), 'color')), 'var(--shutong-muted)');

const linkRule = ruleWith(' a:not([class*="btn" i])');
assert.ok(linkRule.selector.includes(':not([class*="button" i])'));
assert.ok(linkRule.selector.includes(':not([role="button"])'));
assert.equal(plain(valueOf(declarations(linkRule.body), 'color')), 'var(--shutong-link)');
const buttonReset = ruleWith(' :is(span, strong, b, em, small, font, u, div, p)');
assert.ok(buttonReset.selector.includes('a[class*="btn" i]'));
assert.equal(plain(valueOf(declarations(buttonReset.body), 'color')), 'inherit', 'Button labels keep their original button color');

const tagRule = ruleWith('.tag span');
const tagDecls = declarations(tagRule.body);
assert.equal(plain(valueOf(tagDecls, 'background-color')), 'var(--shutong-surface-2)');
assert.equal(plain(valueOf(tagDecls, 'color')), 'var(--shutong-text)');

const inputRule = ruleWith('input:not([type="checkbox"])');
assert.ok(inputRule.selector.includes('input:not([type="checkbox"]):not([type="radio"])'));
assert.ok(inputRule.selector.includes('textarea') && inputRule.selector.includes('select'));
assert.equal(plain(valueOf(declarations(inputRule.body), 'background-color')), 'var(--shutong-surface-2)');
assert.equal(plain(valueOf(declarations(inputRule.body), 'color')), 'var(--shutong-text)');
const nativeCheck = ruleWith('input[type="checkbox"], input[type="radio"], progress');
assert.ok(nativeCheck.body.includes('accent-color'));
assert.ok(!nativeCheck.body.includes('background'));

const qrRule = rules.find(r => r.selector.includes('.qrcode') && r.selector.includes('.qr-code') && r.body.includes('background-color: #fff'));
assert.ok(qrRule, 'QR containers need a white surface');
const qrDecls = declarations(qrRule.body);
assert.equal(plain(valueOf(qrDecls, 'background-color')), '#fff');
assert.equal(plain(valueOf(qrDecls, 'color')), '#151412');
assert.equal(plain(valueOf(qrDecls, 'color-scheme')), 'light');
assert.ok(rules.some(r => r.selector.includes('a:not([class*="btn" i])') && r.selector.includes('.qrcode') && r.body.includes('#151412')),
  'Links inside QR codes must not inherit the dark-theme accent color');

// ---- Token contrast (WCAG relative luminance) ------------------------------
function luminance(hex) {
  const value = hex.replace('#', '');
  assert.match(value, /^[0-9a-f]{6}$/i);
  const channels = [0, 2, 4].map(i => parseInt(value.slice(i, i + 2), 16) / 255)
    .map(c => c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2];
}
function contrast(a, b) {
  const x = luminance(a), y = luminance(b);
  return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
}
for (const key of ['--shutong-bg', '--shutong-surface', '--shutong-surface-2', '--shutong-text', '--shutong-heading', '--shutong-muted', '--shutong-link', '--shutong-line', '--shutong-accent']) {
  assert.ok(tokens[key], 'Missing token ' + key);
}
const contrastPairs = [
  ['--shutong-text', '--shutong-surface', 7],
  ['--shutong-heading', '--shutong-surface', 7],
  ['--shutong-text', '--shutong-bg', 7],
  ['--shutong-text', '--shutong-surface-2', 7],
  ['--shutong-muted', '--shutong-surface', 4.5],
  ['--shutong-muted', '--shutong-surface-2', 4.5],
  ['--shutong-link', '--shutong-surface', 4.5],
  ['--shutong-link', '--shutong-surface-2', 4.5]
];
for (const [fg, bg, min] of contrastPairs) {
  const ratio = contrast(tokens[fg], tokens[bg]);
  assert.ok(ratio >= min, `${fg} on ${bg} contrast ${ratio.toFixed(2)} < ${min}`);
}
assert.ok(contrast('#151412', '#ffffff') >= 7, 'QR text must stay dark on white');
console.log(`CSS contract: ${rules.length} dark-only rules, media guard, QR surface, inputs/buttons and ${contrastPairs.length} contrast pairs passed`);

// ---- Real computed styles in a headless browser (optional on hosts without Edge/Chrome) ----
function findBrowser() {
  const candidates = [
    process.env.SHUTONG_BROWSER,
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    '/usr/bin/microsoft-edge', '/usr/bin/google-chrome', '/usr/bin/chromium'
  ].filter(Boolean);
  return candidates.find(p => fs.existsSync(p)) || null;
}

function runFixture(browser, mode) {
  const template = fs.readFileSync(FIXTURE_PATH, 'utf8');
  const html = template.replace('__THEME_MODE__', mode).replace('__THEME_CSS__', mode === 'off' ? '' : css);
  const outDir = path.join(__dirname, '..', 'out', 'theme-lab');
  fs.mkdirSync(outDir, { recursive: true });
  const htmlPath = path.join(outDir, `theme-fixture-${mode}.html`);
  fs.writeFileSync(htmlPath, html);
  const profile = path.join(outDir, 'edge-profile-theme');
  const url = 'file:///' + htmlPath.replace(/\\/g, '/');
  const args = [
    '--headless=new', '--disable-gpu', '--no-first-run', '--disable-extensions',
    '--disable-background-networking', '--disable-sync', '--disable-default-apps',
    '--no-default-browser-check', '--user-data-dir=' + profile, '--dump-dom', url
  ];
  const result = cp.spawnSync(browser, args, { encoding: 'utf8', timeout: 45000, maxBuffer: 8 * 1024 * 1024 });
  const stdout = result.stdout || '';
  const match = stdout.match(/<pre id="theme-result">([\s\S]*?)<\/pre>/);
  assert.ok(match, 'Headless browser did not produce computed styles (status=' + result.status + '): ' + String(result.stderr || '').slice(-500));
  return JSON.parse(match[1].replace(/&quot;/g, '"').replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>'));
}

const browser = findBrowser();
if (!browser) {
  console.log('Computed-style browser checks skipped: no Edge/Chrome found (set SHUTONG_BROWSER to enable).');
} else {
  const off = runFixture(browser, 'off');
  const light = runFixture(browser, 'light');
  assert.deepEqual(light, off, 'Light mode must not change any computed style');
  const dark = runFixture(browser, 'dark');

  const BG = 'rgb(21, 23, 26)';
  const SURFACE = 'rgb(29, 32, 36)';
  const SURFACE2 = 'rgb(37, 42, 48)';
  const TEXT = 'rgb(236, 231, 223)';
  const HEADING = 'rgb(246, 241, 233)';
  const MUTED = 'rgb(197, 190, 180)';
  const LINK = 'rgb(244, 182, 162)';
  const QR_INK = 'rgb(21, 20, 18)';

  assert.equal(dark.body.backgroundColor, BG);
  assert.equal(dark['book-info'].backgroundColor, SURFACE);
  assert.equal(dark['book-info'].color, TEXT);
  assert.equal(dark['book-title'].color, HEADING);
  assert.equal(dark['book-author'].color, MUTED);
  assert.equal(dark['book-intro'].color, MUTED);
  assert.equal(dark['book-intro-div'].color, MUTED);
  assert.equal(dark['book-intro-p'].color, MUTED);
  assert.equal(dark['tag-chip'].backgroundColor, SURFACE2);
  assert.equal(dark['tag-chip'].color, TEXT);
  assert.equal(dark['volume-title'].color, HEADING);
  assert.equal(dark['catalog-link'].color, LINK);
  assert.equal(dark['read-content'].backgroundColor, SURFACE);
  assert.equal(dark['reader-p'].color, TEXT);
  assert.equal(dark['reader-span'].color, TEXT);
  assert.equal(dark['list-title'].color, LINK);
  assert.equal(dark['list-author'].color, LINK);
  assert.equal(dark['list-intro'].color, MUTED);
  assert.equal(dark['list-update'].color, MUTED);

  // Covers and banners: no filter, no removed background image, CSS cover still has its URL.
  for (const id of ['cover-img', 'css-cover', 'list-cover', 'logo', 'qr-img', 'css-banner']) {
    assert.equal(dark[id].filter, 'none', id + ' must not be filtered');
  }
  assert.match(dark['css-cover'].backgroundImage, /url\(/, 'CSS background cover must survive');
  assert.match(dark['css-banner'].backgroundImage, /linear-gradient\(/, 'CSS banner background must survive');
  assert.match(dark['logo'].backgroundImage, /url\(/, 'Logo sprite must survive');

  // Login controls keep their own affordances.
  assert.equal(dark['login-wrap'].backgroundColor, SURFACE);
  assert.equal(dark['login-tab'].color, TEXT);
  assert.equal(dark['user'].backgroundColor, SURFACE2);
  assert.equal(dark['user'].color, TEXT);
  assert.equal(dark['password'].backgroundColor, SURFACE2);
  assert.equal(dark['select'].backgroundColor, SURFACE2);
  assert.equal(dark['textarea'].backgroundColor, SURFACE2);
  assert.equal(dark['remember'].accentColor, 'rgb(231, 119, 98)');
  assert.equal(dark['custom-checkbox'].backgroundColor, 'rgb(255, 255, 255)', 'Custom checkbox surface stays intact');
  assert.equal(dark['custom-checkbox'].color, 'rgb(191, 191, 191)', 'Custom checkbox glyph color is not overridden');
  assert.equal(dark['login-btn'].backgroundColor, 'rgb(191, 44, 36)', 'Login button keeps its red surface');
  assert.equal(dark['login-btn'].color, 'rgb(255, 255, 255)', 'Login button label stays white');
  assert.equal(dark['login-btn-text'].color, 'rgb(255, 255, 255)');
  assert.equal(dark['plain-button'].backgroundColor, 'rgb(240, 240, 240)', 'Ordinary buttons are not recolored');
  assert.equal(dark['plain-button'].color, 'rgb(34, 34, 34)');

  // QR: white card, dark text, untouched QR bitmap.
  assert.equal(dark['qr-wrap'].backgroundColor, 'rgb(255, 255, 255)');
  assert.equal(dark['qr-wrap'].color, QR_INK);
  assert.equal(dark['qr-text'].color, QR_INK);
  assert.equal(dark['qr-img'].filter, 'none');

  // Unknown white cards stay white with readable inherited dark text.
  assert.equal(dark['unknown-card'].backgroundColor, 'rgb(255, 255, 255)');
  assert.equal(dark['unknown-copy'].color, 'rgb(51, 51, 51)');
  assert.equal(dark['unknown-inner'].backgroundColor, 'rgb(255, 255, 255)');
  assert.equal(dark['unknown-inner-copy'].color, 'rgb(51, 51, 51)', 'Outer wrappers must not leak light text onto unknown white cards');
  assert.equal(dark['modal'].backgroundColor, SURFACE);
  assert.equal(dark['modal-text'].color, TEXT);
  assert.equal(dark['footer'].backgroundColor, SURFACE);
  assert.equal(dark['footer-text'].color, TEXT);

  console.log('Computed styles: light equals original; dark covers, summaries, lists, reader, tags, login, QR and unknown cards passed');
}
