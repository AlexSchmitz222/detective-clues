// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Plays a game in the finished web app (web/build/site) in a real Firefox without a window. Needs node, firefox and geckodriver.
// node tests/web.mjs [FOLDER]: puts screenshots into the folder.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const SITE = path.join(ROOT, 'web/build/site');
const SHOTS = process.argv[2];
const DOWNLOADS = path.join(ROOT, 'build/downloads');
const PORT = 8937;
const DRIVER = 4459;
const HOME = `http://127.0.0.1:${PORT}/app/`;
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.png': 'image/png', '.webmanifest': 'application/manifest+json', '.wasm': 'application/wasm' };

/** What the server was asked for, and everything the browser wanted from anywhere. */
const asked = [];
const wanted = [];
const server = http.createServer((request, response) => {
  const name = new URL(request.url, HOME).pathname;
  asked.push(name);
  const file = path.join(SITE, name.replace(/^\/app\//, '') || 'index.html');
  if (!name.startsWith('/app/') || !file.startsWith(SITE) || !fs.existsSync(file)) return response.writeHead(404).end();
  response.writeHead(200, { 'content-type': TYPES[path.extname(file)] ?? 'application/octet-stream' });
  response.end(fs.readFileSync(file));
});

const sleep = (millis) => new Promise((done) => setTimeout(done, millis));
let session = '';
async function driver(method, url, body) {
  const answer = await fetch(`http://127.0.0.1:${DRIVER}${session}${url}`, {
    method, headers: { 'content-type': 'application/json' }, body: method === 'POST' ? JSON.stringify(body ?? {}) : undefined,
  });
  const { value } = await answer.json();
  if (value?.error) throw new Error(`${value.error}: ${value.message}`);
  return value;
}
const run = (script, ...args) => driver('POST', '/execute/sync', { script, args });

/** Tries until [check] gives something, for at most a few seconds. */
async function until(what, check, tries = 60) {
  for (let i = 0; i < tries; i++) {
    const found = await check();
    if (found) return found;
    await sleep(50);
  }
  throw new Error(`nothing: ${what}\non the page: ${await text()}`);
}

const IN_FRONT = `const front = document.querySelector('dialog[open]') ?? document;
  const named = (e) => (e.getAttribute('aria-label') ?? e.innerText ?? '').trim().replace(/\\s+/g, ' ');`;
/** The control with this name, in the dialog if one is open. Those in the picture of the guide are only painted. */
const find = (name) => until(name, () => run(`${IN_FRONT}
  const all = [...front.querySelectorAll('button, a, input, summary, label, .handle, .field')].concat(...document.querySelectorAll('.notes button')).filter((e) => e.checkVisibility() && !e.closest('[inert]'));
  return all.find((e) => named(e) === arguments[0]) ?? all.find((e) => named(e).startsWith(arguments[0])) ?? null`, name));
const id = (element) => Object.values(element)[0];
/** The control, away from the edge, where a note can lie over it. */
async function reach(name) {
  const element = await find(name);
  await run("arguments[0].scrollIntoView({ block: 'center' })", element);
  return element;
}
async function tap(...names) {
  for (const name of names) await driver('POST', `/element/${id(await reach(name))}/click`);
}
/** A choice under this heading of the open sheet: the names of the players stand there twice. */
async function pick(group, name) {
  const choice = await until(`${group}: ${name}`, () => run(`return [...document.querySelectorAll('dialog .group')].find((g) => g.querySelector('h3').innerText === arguments[0])
    ?.querySelectorAll('.chip').values().find((c) => c.innerText.trim() === arguments[1]) ?? null`, group, name));
  await driver('POST', `/element/${id(choice)}/click`);
}
async function hold(name) {
  const origin = await reach(name);
  const press = { type: 'pointer', id: 'finger', parameters: { pointerType: 'touch' }, actions: [
    { type: 'pointerMove', origin, x: 0, y: 0 }, { type: 'pointerDown', button: 0 }, { type: 'pause', duration: 700 }, { type: 'pointerUp', button: 0 },
  ] };
  await driver('POST', '/actions', { actions: [press] });
}
async function type(player, name) {
  await driver('POST', `/element/${id(await until(player, () => run('return document.getElementById(arguments[0])', `name-${player}`)))}/value`, { text: name });
}
const key = (value) => driver('POST', '/actions', { actions: [{ type: 'key', id: 'keys', actions: [{ type: 'keyDown', value }, { type: 'keyUp', value }] }] });
const text = () => run("return document.body.innerText + ' ' + [...document.querySelectorAll('[aria-label]')].map((e) => e.getAttribute('aria-label')).join(' | ')");
const says = (what) => until(what, async () => (await text()).includes(what));
const field = (name) => run("return [...document.querySelectorAll('.field')].map((e) => e.getAttribute('aria-label')).find((l) => l.startsWith(arguments[0]))", `${name}: `);
const is = async (name, state) => until(`${name}: ${state}`, async () => (await field(name)) === `${name}: ${state}`);
const stored = () => run("const all = {}; for (let i = 0; i < localStorage.length; i++) all[localStorage.key(i)] = localStorage.getItem(localStorage.key(i)); return all");
const gone = (selector) => until(`no ${selector}`, async () => !(await run('return document.querySelector(arguments[0])', selector)));
async function shot(name) {
  if (SHOTS) fs.writeFileSync(path.join(SHOTS, `web-${name}.png`), Buffer.from(await driver('GET', '/screenshot'), 'base64'));
}

/** What is wrong with what is on the screen: too wide, cut off, too small for a finger, or too faint. */
const LAYOUT = `const wrong = new Set();
  const front = document.querySelector('dialog[open]') ?? document.getElementById('app');
  const label = (e) => e.tagName.toLowerCase() + ' "' + (e.getAttribute('aria-label') ?? e.innerText ?? '').trim().slice(0, 40) + '"';
  const seen = (e) => e.checkVisibility() && e.getClientRects().length > 0;
  const table = front.querySelector('.table-frame');
  if (document.documentElement.scrollWidth > innerWidth || document.documentElement.scrollHeight > innerHeight) wrong.add('the page itself scrolls');
  for (const e of front.querySelectorAll('.scroll, .sheet-body, .head')) if (e.scrollWidth > e.clientWidth) wrong.add(e.className + ' is too wide');
  for (const e of front.querySelectorAll('.scroll, .sheet-body, .table-frame')) if (e.clientHeight < 100 && e.scrollHeight > e.clientHeight) wrong.add(e.className + ' has only ' + e.clientHeight + ' px');
  for (const e of front.querySelectorAll('.row, .pill, .chip, .tip')) if (e.scrollHeight > e.clientHeight + 1) wrong.add(label(e) + ' is higher than its box');
  for (const e of front.querySelectorAll('button, a, summary, label:has(input), input')) {
    if (!seen(e) || e.matches('label input')) continue;
    const box = e.getBoundingClientRect();
    const about = e.matches('.player > input') ? { width: 48, height: 48 } : box;
    if (about.width < 47.5 || about.height < 47.5) wrong.add(label(e) + ' is only ' + Math.round(box.width) + ' x ' + Math.round(box.height));
    if (!table?.contains(e) && (box.left < -0.5 || box.right > innerWidth + 0.5)) wrong.add(label(e) + ' sticks out');
  }
  for (const e of front.querySelectorAll('.field:has(svg)')) if (/: (noch offen|open)/.test(e.getAttribute('aria-label'))) wrong.add(label(e) + ' shows a sign');
  const aimed = front.querySelector('[data-aim]')?.getBoundingClientRect();
  if (aimed) {
    const finger = front.querySelector('.finger').getBoundingClientRect();
    const around = front.querySelector('.guide').getBoundingClientRect();
    const head = front.querySelector('[data-aim]').closest('tbody') ? table.querySelector('thead').getBoundingClientRect().bottom : around.top;
    if (finger.left < aimed.left || finger.left > aimed.right || finger.top < aimed.top || finger.top > aimed.bottom) wrong.add('the finger points beside the field');
    if (finger.top < head || finger.top > around.bottom || finger.left < around.left || finger.left > around.right) wrong.add('the finger points at something out of sight');
    const guide = front.querySelector('.guide');
    const picture = front.querySelector('.guide-picture').getBoundingClientRect();
    if (guide.scrollHeight > guide.clientHeight + 1 && picture.bottom + guide.scrollTop + parseFloat(getComputedStyle(guide).paddingBottom) <= around.bottom + 1) wrong.add('the finger makes the page scroll');
  }
  const rgb = (color) => color.match(/[\\d.]+/g).map(Number);
  const light = (color) => rgb(color).slice(0, 3).map((c) => (c /= 255) <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4).reduce((sum, c, i) => sum + c * [0.2126, 0.7152, 0.0722][i], 0);
  const contrast = (a, b) => { const [x, y] = [light(a), light(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
  const behind = (e) => { for (; e; e = e.parentElement) { const c = getComputedStyle(e).backgroundColor; if ((rgb(c)[3] ?? 1) > 0) return c; } return 'rgb(255, 255, 255)'; };
  const all = [...front.querySelectorAll('*'), ...document.querySelectorAll('.notes *')].filter((e) => seen(e) && !e.closest(':disabled, .dot, .emoji, .unseen') && getComputedStyle(e).clipPath === 'none');
  for (const e of all) {
    const style = getComputedStyle(e);
    const words = [...e.childNodes].some((n) => n.nodeType === 3 && n.data.trim());
    if (words && e.scrollWidth > e.clientWidth + 1 && style.display !== 'inline') wrong.add(label(e) + ' does not fit');
    const need = words ? 4.5 : e.matches('svg') ? 3 : 0;
    if (!need) continue;
    const ratio = contrast(style.color, behind(e));
    if (ratio < need) wrong.add(label(e) + ' in ' + e.parentElement.className + ' has a contrast of only ' + ratio.toFixed(2));
  }
  return [...wrong];`;
/** Until the browser has laid out and painted what has changed. */
const painted = () => run('return new Promise((done) => requestAnimationFrame(() => requestAnimationFrame(() => done())))');

async function look(name) {
  await painted();
  await shot(name);
  assert.deepEqual(await run(LAYOUT), [], name);
}
/** WebDriver BiDi, for what the older protocol cannot do. */
let socket;
let asks = 0;
async function bidi(method, params) {
  const number = ++asks;
  const answer = new Promise((done) => socket.addEventListener('message', function hear({ data }) {
    const said = JSON.parse(data);
    if (said.id !== number) return;
    socket.removeEventListener('message', hear);
    done(said);
  }));
  socket.send(JSON.stringify({ id: number, method, params }));
  const { error, message } = await answer;
  if (error) throw new Error(`${error}: ${message}`);
}
/** What the browser complained about: errors of the scripts, and what the page may not load. */
const complaints = [];
/** What is as it should be: Tesseract talks to itself while it reads, and the tests offer a picture that is none and a storage that is full. */
const expected = (entry) => entry.type === 'console' && (entry.stackTrace?.callFrames[0]?.url.includes('/app/ocr/') || /^(no picture|could not store) /.test(entry.text));
/** The size of the screen in the units of the page. A window cannot be as narrow as a phone. */
const screen = async (width, height) => bidi('browsingContext.setViewport', { context: await driver('GET', '/window'), viewport: { width, height } });

/** Holds the phone at this angle to the table for a moment. A computer has no sensor for it, so the events are made here. */
const tilt = (degrees, millis = 500) => run(`return new Promise((done) => {
    const angle = arguments[0] * Math.PI / 180;
    const end = performance.now() + arguments[1];
    const timer = setInterval(() => {
      dispatchEvent(new DeviceMotionEvent('devicemotion', { accelerationIncludingGravity: { x: 0, y: 9.81 * Math.sin(angle), z: 9.81 * Math.cos(angle) } }));
      if (performance.now() > end) { clearInterval(timer); done(); }
    }, 20);
  })`, degrees, millis);
const page = async (address, words) => { await driver('POST', '/url', { url: `${HOME}#/${address}` }); await says(words); };
const fill = async (label, value) => {
  const element = await until(label, () => run(`${IN_FRONT} return [...front.querySelectorAll('.text-field')].find((e) => e.innerText.startsWith(arguments[0]))?.querySelector('input') ?? null`, label));
  // All of it is marked and replaced, as with a keyboard: clearing it through the driver would not tell the page.
  await driver('POST', `/element/${id(element)}/value`, { text: '\uE009a\uE000\uE003' });
  if (value) await driver('POST', `/element/${id(element)}/value`, { text: value });
};
/** Gives this file to the last field for files that is in front. */
const give = async (file) => driver('POST', `/element/${id(await run(`${IN_FRONT} return [...front.querySelectorAll('input[type=file]')].at(-1)`))}/value`, { text: path.join(ROOT, file) });
/** Waits for what was found on a photo: that takes longer than anything else. */
const recognised = (what) => until(what, async () => (await text()).includes(what), 600);
/** Moves the slider for the level of help with these keys. */
const HOME_KEY = '\uE011';
const END_KEY = '\uE010';
const LEFT_KEY = '\uE012';
async function level(...keys) {
  await run('arguments[0].focus()', await until('the slider', () => run(`${IN_FRONT} return front.querySelector('.help-choice .slider')`)));
  for (const one of keys) await key(one);
}
const names = () => run("return [...document.querySelectorAll('.player input[type=text]')].map((e) => e.value)");
const games = async () => Object.entries(await stored()).filter(([name]) => name.includes('.game.')).map(([, game]) => JSON.parse(game));
/** The game that the first steps have played; the others come from files. */
const mine = async () => (await games()).sort((a, b) => b.created - a.created).find((one) => one.entries.length === 4);

const steps = {
  async 'shows new users around, in the language of the browser'() {
    await driver('POST', '/url', { url: HOME });
    await says('Willkommen bei Detective Clues');
    assert.equal(await run('return document.documentElement.lang'), 'de');
    for (const title of ['Niemand schaut in deine Notizen', 'Dein Spielstil', 'Eine von drei Karten', 'Aussehen', 'Spiele von einem anderen Gerät', 'Gut zu wissen', 'Alles bereit']) {
      await look(`tour-${title.split(' ')[0]}`);
      await tap('Weiter');
      await says(title);
    }
    await look('tour-done');
    // At the end stands what was chosen, and each line leads back to its page.
    for (const chosen of ['die Sprache deines Geräts', 'selbst mit dem Auge', 'Verdachte eintragen und', 'setzt die App nur eine kleine Zahl', 'Hilfe in neuen Spielen: Ausfüllen', 'Das Aussehen folgt deinem Gerät']) await says(chosen);
    await tap('Du kannst Verdachte eintragen und in der Tabelle markieren.');
    await says('Dein Spielstil');
    await tap('Verdachte eintragen');
    for (const title of ['Eine von drei Karten', 'Aussehen', 'Spiele von einem anderen Gerät', 'Gut zu wissen', 'Alles bereit']) { await tap('Weiter'); await says(title); }
    await says('Du markierst nur in der Tabelle.');
    await run("document.documentElement.style.fontSize = '200%'");
    await look('tour-done-large');
    await tap('Zurück');
    await says('Gut zu wissen');
    await look('tour-tips-large');
    await run("document.documentElement.removeAttribute('style')");
    await tap('Weiter', 'Du markierst nur in der Tabelle.', 'Verdachte eintragen', 'Weiter', 'Weiter', 'Weiter', 'Weiter', 'Weiter', 'Los geht’s');
    await says('Ein Spiel beginnen');
  },
  async 'then shows new users how to use the app, until they have seen it or skip it'() {
    await says('Ein Spiel beginnen');
    await driver('POST', '/refresh');
    await says('Seite 1 von 9: Ein Spiel beginnen');
    const pages = ['Deine Karten', 'Jemand hat eine Karte nicht', 'Jemand zeigt dir eine Karte', 'Die App hilft dir', 'Vertippt?', 'Jemand fragt nach drei Karten', 'Die Lösung finden', 'Niemand soll mitlesen'];
    for (const [index, title] of pages.entries()) {
      await look(`guide-${index + 1}`);
      // The finger keeps to its field when the phone is turned.
      if (title === 'Die App hilft dir') {
        await screen(640, 360);
        await look('guide-turned');
        await screen(360, 720);
        await look('guide-turned-back');
      }
      await tap('Weiter');
      await says(`Seite ${index + 2} von 9: ${title}`);
    }
    await look('guide-9');
    await says('jederzeit in den Einstellungen');
    await tap('Zurück');
    // What stands there without any motion: the tick, and the cross beside it that the app makes.
    await is('Frau Weiß, Lösung', 'ist die Lösung');
    await is('Frau Weiß, Ben', 'hat die Karte nicht');
    assert.deepEqual(await run("return [...document.querySelectorAll('.guide-scene .changed')].map((e) => e.getAttribute('aria-label').split(':')[0])"), ['Frau Weiß, Lösung', 'Frau Weiß, Ben']);
    // The finger is at the field, and nobody can get into the picture.
    const near = () => run(`const box = (s) => document.querySelector(s).getBoundingClientRect(); const [f, a] = [box('.finger'), box('[data-aim]')];
      return f.left > a.left && f.left < a.right && f.top > a.top && f.top < a.bottom`);
    await until('the finger at the field', near);
    assert.equal(await run("return document.querySelector('.guide-scene').inert"), true);
    await tap('Weiter', 'Los geht’s');
    await says('Noch keine Spiele');
    await driver('POST', '/refresh');
    await says('Noch keine Spiele');
    assert.deepEqual(await games(), []);
    await look('first');
  },
  async 'the guide can be seen again, and its finger moves for those who like motion'() {
    await tap('So benutzt du die App');
    await tap('Überspringen');
    await says('Noch keine Spiele');
    await run("const ask = window.matchMedia.bind(window); window.matchMedia = (what) => what.includes('reduced-motion') ? { matches: false } : ask(what)");
    // The clicks of this test are those of a mouse, so the guide shows its pointer; after a touch it is a finger.
    const pointer = () => run("return document.querySelector('.finger').className");
    await tap('So benutzt du die App');
    assert.equal(await pointer(), 'finger mouse');
    await look('guide-mouse');
    await run("dispatchEvent(new PointerEvent('pointerdown', { pointerType: 'touch' }))");
    await until('a finger', async () => (await pointer()).split(' ')[1] !== 'mouse');
    await until('the names after a tap on “Neues Spiel”', () => run("return document.querySelectorAll('.guide-scene .text-field').length === 3"), 120);
    await tap('Überspringen');
    await page('settings', 'Einführung');
    await tap('So benutzt du die App', 'Überspringen');
    await says('Am Tisch');
    // With large letters the words need the whole screen. The finger waits until one has scrolled down to the picture, and takes nothing away.
    await screen(360, 640);
    await run("document.documentElement.style.fontSize = '200%'");
    await tap('So benutzt du die App', 'Weiter');
    await says('Deine Karten');
    const scrolled = () => run("const page = document.querySelector('.guide'); return [page.scrollTop, page.scrollHeight > page.clientHeight + 50, !!document.querySelector('[data-aim]')]");
    await sleep(2500);
    assert.deepEqual(await scrolled(), [0, true, false]);
    await run("const page = document.querySelector('.guide'); page.scrollTop = page.scrollHeight");
    await until('the finger points at something', async () => (await scrolled())[2]);
    await run("document.querySelector('.guide').scrollTop = 0");
    await sleep(2500);
    assert.equal((await scrolled())[0], 0);
    await tap('Überspringen');
    await run("document.documentElement.removeAttribute('style')");
    await screen(360, 720);
    await driver('POST', '/url', { url: `${HOME}#/` });
    await says('Noch keine Spiele');
  },
  async 'tells how to get the app onto the home screen, as the device and the browser need it'() {
    const IOS = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko)';
    const become = async (agent, touch = 5) => {
      await page('settings', 'Am Tisch');
      await run(`for (const [name, value] of [['userAgent', arguments[0]], ['maxTouchPoints', arguments[1]]]) Object.defineProperty(navigator, name, { value, configurable: true })`, agent, touch);
      await page('', 'Noch keine Spiele');
    };
    // Firefox on a computer cannot do it, so nothing is said.
    assert.ok(!(await text()).includes('Startbildschirm') && !(await text()).includes('Als App'));

    await become('Mozilla/5.0 (Android 14; Mobile; rv:146.0) Gecko/146.0 Firefox/146.0');
    await look('install-row');
    await tap('App auf den Startbildschirm legen');
    await says('App zum Startbildschirm hinzufügen');
    await look('install-firefox');
    assert.ok(!(await text()).includes('Sie beginnt leer'));
    await tap('Schließen');

    // On an iPhone the installed app begins empty, so the introduction tells it before anything else.
    await become(`${IOS} Version/18.6 Mobile/15E148 Safari/604.1`);
    await page('settings/introduction', 'Willkommen');
    await tap('Weiter');
    await says('App auf den Home-Bildschirm legen');
    await says('Zu Home-Bildschirm hinzufügen');
    await says('Sie beginnt leer');
    await look('install-tour');
    await run("document.documentElement.style.fontSize = '200%'");
    await look('install-tour-large');
    await run("document.documentElement.removeAttribute('style')");

    await become('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Safari/605.1.15', 0);
    await tap('App ins Dock legen');
    await says('Zum Dock hinzufügen');
    await look('install-mac');
    await tap('Schließen');

    // Where the browser asks by itself there is a button for it, which goes with the question.
    await become('Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36', 0);
    assert.ok(!(await text()).includes('Als App'));
    const offer = () => run(`const event = new Event('beforeinstallprompt', { cancelable: true });
      event.prompt = () => { window.questions = (window.questions ?? 0) + 1; };
      dispatchEvent(event); return event.defaultPrevented`);
    assert.equal(await offer(), true);
    await tap('Als App installieren');
    assert.equal(await run('return window.questions'), 1);
    assert.ok(!(await text()).includes('Als App'));
    // Dismissed, it is only left in the settings, until the app is installed.
    await offer();
    await says('Als App installieren');
    await tap('Ausblenden');
    assert.ok(!(await text()).includes('Als App'));
    await page('settings', 'Als App installieren');
    await look('install-settings');
    await run("dispatchEvent(new Event('appinstalled'))");
    assert.ok(!(await text()).includes('Als App'));

    await run("localStorage.removeItem('clue-detective.setting.install_dismissed')");
    await page('', 'Noch keine Spiele');
    await driver('POST', '/refresh');
    await says('Noch keine Spiele');
  },
  async 'says what is missing before a game can begin'() {
    await tap('Neues Spiel', 'Spiel starten');
    await says('Name fehlt');
    await says('Wähle die Karten auf deiner Hand aus.');
  },
  async 'a new game keeps the focus while names are typed'() {
    await tap('Mitspieler hinzufügen');
    await type(1, 'Anna');
    assert.equal(await run('return document.activeElement.id + document.activeElement.value'), 'name-1Anna');
    await key('\uE007');
    assert.equal(await run('return document.activeElement.id'), 'name-2');
    await type(2, 'Ben');
    await type(3, 'Clara');
    await type(4, 'David');
    await look('names');
    await tap('Fräulein Gloria', 'Seil', 'Küche', 'Halle');
    await says('2 von 4: Ausfüllen');
    await level(END_KEY);
    await says('4 von 4: Mitkombinieren');
    await look('setup');
    await tap('Spiel starten');
  },
  async 'asks who has one card more, as the cards do not divide evenly'() {
    await says('Wer hat eine Karte mehr?');
    await tap('Ben', 'Clara');
    await gone('dialog');
    await says('noch 5 möglich');
  },
  async 'the table knows my cards'() {
    await is('Seil, Anna', 'hat die Karte');
    await is('Seil, Lösung', 'ist nicht die Lösung');
    await is('Dolch, Anna', 'hat die Karte nicht');
    await is('Dolch, Ben', 'noch offen');
    assert.equal(await run("return document.querySelectorAll('thead th[scope=col]').length"), 5);
    assert.equal(await run("return document.querySelectorAll('tbody th[scope=row]').length"), 21);
  },
  async 'a suspicion saves itself with the last choice'() {
    await tap('Verdacht eintragen', 'Oberst von Gatow', 'Leuchter', 'Arbeitszimmer');
    await pick('Wer zeigt eine Karte?', 'Clara');
    await says('Welche Karte hast du gesehen?');
    await look('entry');
    await pick('Welche Karte hast du gesehen?', 'Oberst von Gatow');
    await gone('dialog');
    await is('Oberst von Gatow, Clara', 'hat die Karte');
    await is('Leuchter, Ben', 'hat die Karte nicht');
    await says('Eingetragen');
  },
  async 'a card that was shown cannot be one of none, and the message about it goes with the notes'() {
    const none = async () => { await tap('Clara', 'Oberst von Gatow', 'Dolch', 'Billardzimmer', 'Hat keine davon'); await gone('dialog'); };
    await none();
    await says('Clara hat schon gezeigt: Oberst von Gatow. Der Haken dort bleibt.');
    await is('Oberst von Gatow, Clara', 'hat die Karte');
    await is('Dolch, Clara', 'hat die Karte nicht');
    await look('none-shown');
    await tap('Rückgängig');
    await is('Dolch, Clara', 'noch offen');
    await none();
    await says('Clara hat schon gezeigt');
    await tap('Notizen verdecken');
    await says('verdeckt');
    assert.ok(!(await text()).includes('Gatow'));
    await tap('Notizen zeigen', 'Dolch, Clara', 'Dolch, Clara', 'Dolch, Clara', 'Billardzimmer, Clara', 'Billardzimmer, Clara', 'Billardzimmer, Clara');
    await is('Billardzimmer, Clara', 'noch offen');
  },
  async 'taps go through the marks and keep the focus'() {
    await tap('Dolch, Ben');
    await is('Dolch, Ben', 'hat die Karte nicht');
    assert.match(await run("return document.activeElement.getAttribute('aria-label')"), /^Dolch, Ben/);
    await key('\uE007');
    await is('Dolch, Ben', 'hat die Karte');
    await is('Dolch, David', 'hat die Karte nicht');
    await look('table');
  },
  async 'a long press offers all marks and is no tap'() {
    await hold('Pistole, David');
    await until('dialog', () => run("return document.querySelector('dialog[open]') !== null"));
    await is('Pistole, David', 'noch offen');
    await tap('hat die Karte vielleicht');
    await is('Pistole, David', 'hat die Karte vielleicht');
    await tap('Pistole, David');
    await is('Pistole, David', 'noch offen');
  },
  async 'a field that is emptied again leaves nothing behind, nor does what followed from it'() {
    // What the table shows, not only what it says to a screen reader.
    const shown = () => run("return [...document.querySelectorAll('tbody .field')].map((e) => [e.getAttribute('aria-label'), e.className, e.innerHTML].join(' '))");
    const before = await shown();
    const name = before.find((field) => /, Lösung: noch offen/.test(field)).split(':')[0];
    await tap(name);
    await tap(name);
    await is(name, 'ist die Lösung');
    const followed = (await shown()).filter((field, index) => field !== before[index]);
    assert.ok(followed.some((field) => field.includes('erschlossen')), followed.join());
    await tap(name);
    await tap(name);
    await is(name, 'noch offen');
    assert.deepEqual(await shown(), before);
  },
  async 'Escape closes what lies over the page'() {
    await tap('Mehr');
    await look('menu');
    await key('\uE00C');
    await gone('dialog');
  },
  async 'beside my cards a tap notes who has seen them'() {
    await tap('Seil, Ben');
    await is('Seil, Ben', 'hat die Karte gesehen');
  },
  async 'covered notes are gone from the page, and entries still work'() {
    await tap('Notizen verdecken');
    await says('Deine Notizen sind verdeckt');
    const page = await text();
    for (const secret of ['Gatow', 'Seil', 'Clara', 'hat die Karte']) assert.ok(!page.includes(secret), secret);
    await look('hidden');
    await tap('Verdacht eintragen', 'Fräulein Gloria', 'Pistole', 'Salon');
    await pick('Wer zeigt eine Karte?', 'Anna (ich)');
    // All three are offered: only mine would tell which ones I have.
    assert.equal(await run("return [...document.querySelectorAll('dialog .group')].at(-1).querySelectorAll('.chip').length"), 4);
    assert.ok(!(await text()).includes('kennt schon'));
    await pick('Welche Karte hast du gezeigt?', 'Fräulein Gloria');
    await gone('dialog');
  },
  async 'a reload keeps everything, also that it is covered'() {
    await driver('POST', '/refresh');
    await says('Deine Notizen sind verdeckt');
    await tap('Notizen zeigen');
    await is('Fräulein Gloria, Ben', 'hat die Karte gesehen');
    await is('Dolch, Ben', 'hat die Karte');
  },
  async 'a deleted entry comes back with undo'() {
    await tap('Verlauf');
    await says('2. Ben fragt');
    await look('history');
    await tap('Eintrag 1 löschen');
    await says('Eintrag gelöscht');
    assert.ok(!(await text()).includes('Clara hat dir gezeigt'));
    await tap('Rückgängig');
    await says('Clara hat dir gezeigt: Oberst von Gatow');
    await says('1. Anna fragt');
  },
  async 'an entry can be changed, and a contradiction is pointed out'() {
    await tap('2. Ben fragt', 'Niemand', 'Speichern');
    await says('Niemand zeigt eine Karte');
    // My own card was named and I did not show it: that cannot be.
    await says('Eintrag 2 passt nicht');
    await look('conflict');
    await tap('2. Ben fragt');
    await pick('Wer zeigt eine Karte?', 'Anna (ich)');
    await tap('Speichern');
    await gone('.conflict');
  },
  async 'a field that was worked out tells why'() {
    // Clara and then David ask for the same three cards, and nobody has one.
    for (let round = 0; round < 2; round++) {
      await tap('Verdacht eintragen', 'Frau Weiß', 'Rohrzange', 'Salon');
      await pick('Wer zeigt eine Karte?', 'Niemand');
      await gone('dialog');
    }
    await tap('Tabelle');
    const derived = 'Rohrzange, Lösung';
    await is(derived, 'ist die Lösung (erschlossen)');
    // Not by a finger: the note about the entry can still lie over it.
    await run('arguments[0].click()', await find(derived));
    await says('Folgt aus');
    await look('why');
    await tap('Schließen');
    await gone('dialog');
  },
  async 'the browser goes back through the pages of the app'() {
    await tap('Mehr', 'Namen und Karten');
    await until('names', () => run("return document.getElementById('name-1')?.value === 'Anna'"));
    await driver('POST', '/back');
    await says('Verlauf');
    await tap('Zurück');
    await says('Neues Spiel');
    await says('Anna, Ben, Clara, David');
    await look('games');
  },
  async 'opened again, it goes on with the last game'() {
    await tap('Anna, Ben, Clara, David');
    await is('Dolch, Ben', 'hat die Karte');
    await driver('POST', '/url', { url: 'about:blank' });
    await driver('POST', '/url', { url: HOME });
    await is('Dolch, Ben', 'hat die Karte');
    await tap('Zurück');
    await says('Neues Spiel');
  },
  async 'a backup of the Android app can be imported, once'() {
    await tap('Einstellungen', 'Daten und Info', 'Import & Export');
    const file = path.join(ROOT, 'tests/android-backup.json');
    const choose = async () => driver('POST', `/element/${id(await run("return document.querySelector('input[type=file]')"))}/value`, { text: file });
    const before = Object.keys(await stored()).filter((name) => name.includes('.game.')).length;
    await choose();
    await until('imported', async () => Object.keys(await stored()).filter((name) => name.includes('.game.')).length > before);
    await until('outcome', () => run("return document.querySelector('.outcome') !== null"));
    await look('backup');
    const after = await stored();
    await choose();
    await sleep(300);
    assert.deepEqual(await stored(), after);
  },
  async 'an exported backup holds every game as it is stored'() {
    await tap('Backup exportieren');
    const file = path.join(DOWNLOADS, 'detective-clues-backup.json');
    await until('download', () => fs.existsSync(file) && fs.statSync(file).size > 0);
    const backup = JSON.parse(fs.readFileSync(file, 'utf8'));
    const games = Object.entries(await stored()).filter(([name]) => name.includes('.game.')).map(([, game]) => JSON.parse(game));
    const byId = (list) => Object.fromEntries(list.map((game) => [game.id, game]));
    assert.equal(backup.games.length, 2);
    assert.deepEqual(byId(backup.games), byId(games));
    assert.equal(backup.library.marks[0].sign, '🔥');
  },
  async 'the seats can be changed by dragging, and with the keys'() {
    await page('new', 'Spielen mit');
    assert.deepEqual(await names(), ['Anna', 'Ben', 'Clara', 'David']);
    const handle = await reach('Platz von Anna ändern');
    const height = await run("return document.querySelectorAll('.player')[1].getBoundingClientRect().top - document.querySelector('.player').getBoundingClientRect().top");
    const drag = (...actions) => driver('POST', '/actions', { actions: [{ type: 'pointer', id: 'finger', parameters: { pointerType: 'touch' }, actions }] });
    const move = (y) => ({ type: 'pointerMove', origin: 'pointer', x: 0, y: Math.round(y), duration: 100 });
    await drag({ type: 'pointerMove', origin: handle, x: 0, y: 0 }, { type: 'pointerDown', button: 0 }, move(height), move(height * 0.8));
    assert.equal(await run("return document.querySelectorAll('.lifted').length"), 1);
    await sleep(200);
    await shot('drag');
    await drag({ type: 'pointerUp', button: 0 });
    assert.deepEqual(await names(), ['Ben', 'Clara', 'Anna', 'David']);
    await run('arguments[0].focus()', await find('Platz von David ändern'));
    await key('\uE013');
    await key('\uE013');
    assert.deepEqual(await names(), ['Ben', 'David', 'Clara', 'Anna']);
    assert.match(await run("return document.activeElement.getAttribute('aria-label')"), /David/);
    // Who I am goes along with the name.
    assert.equal(await run("return [...document.querySelectorAll('.player')].findIndex((e) => e.querySelector('input[type=radio]').checked)"), 3);
  },
  async 'a new round can begin with empty names'() {
    await tap('Neue Mitspieler');
    assert.deepEqual(await names(), ['', '', '']);
    await tap('Anna, Ben, Clara, David');
    assert.deepEqual(await names(), ['Anna', 'Ben', 'Clara', 'David']);
    await tap('David entfernen');
    assert.deepEqual(await names(), ['Anna', 'Ben', 'Clara']);
  },
  async 'a new game begins in sight, whatever was covered before'() {
    await run("localStorage.setItem('clue-detective.setting.hidden', 'true')");
    await driver('POST', '/refresh');
    const before = (await games()).length;
    await tap('Fräulein Gloria', 'Spiel starten');
    await says('noch offen');
    // The latest comes first.
    await tap('Zurück', 'Spiel mit', 'Löschen');
    await gone('dialog');
    assert.equal((await games()).length, before);
  },
  async 'laying the phone down covers the notes, picking it up shows them'() {
    await page('settings/table', 'Beim Hinlegen verdecken');
    const usable = () => run("return [...document.querySelectorAll('.switch input')].slice(0, 2).map((e) => !e.disabled)");
    // So far nothing has told how it is held, as on a computer with a touch screen.
    await says('Hier nicht verfügbar');
    assert.deepEqual(await usable(), [false, false]);
    await look('no-sensors');
    await tilt(50, 50);
    await gone('.unavailable');
    assert.deepEqual(await usable(), [true, false]);
    await says('Geht nur zusammen mit „Beim Hinlegen verdecken“.');
    await look('only-together');
    await tap('Beim Hinlegen verdecken');
    assert.deepEqual(await usable(), [true, true]);
    await tap('Beim Hochnehmen wieder zeigen');
    await look('at-the-table');
    await tap('Winkel zum Verdecken und Zeigen');
    await tilt(50);
    await says('Jetzt 50°: Notizen sichtbar');
    await look('angle');
    await tilt(30);
    await says('Jetzt 30°: Notizen bleiben, wie sie sind');
    await tap('In diesem Winkel zeigen');
    await says('Wieder zeigen ab 30°');
    await tap('Zurück');
    await page(`game/${(await mine()).id}`, 'Tabelle');
    await tilt(50);
    await tilt(0);
    await says('Deine Notizen sind verdeckt');
    await tilt(27);
    await says('Deine Notizen sind verdeckt');
    await tilt(33);
    await is('Dolch, Ben', 'hat die Karte');
    // Covered by hand they stay covered.
    await tap('Notizen verdecken');
    await tilt(0);
    await tilt(60);
    await says('Deine Notizen sind verdeckt');
    await tap('Notizen zeigen');
  },
  async 'what covers the notes also covers what lies over them'() {
    // An entry that is being changed would tell which card I have seen.
    await tap('Verlauf', '1. Anna fragt');
    const ticked = () => run("return [...document.querySelectorAll('dialog .group')].at(-1).querySelectorAll('[aria-pressed=true]').length");
    await until('the card I saw', async () => (await ticked()) === 1);
    await tilt(50);
    await tilt(0);
    await says('Deine Notizen sind verdeckt');
    assert.equal(await ticked(), 0);
    await tap('Schließen');
    await gone('dialog');
    await tap('Notizen zeigen', 'Tabelle');
    // Only what shows notes goes: who is about to say who has won puts the phone on the table.
    await tap('Spiel abschließen');
    await tilt(50);
    await tilt(0);
    await says('Deine Notizen sind verdeckt');
    await says('Wer hat gewonnen?');
    await tap('Schließen', 'Notizen zeigen');
    await hold('Dolch, Ben');
    await says('Verlauf dieses Felds');
    await tilt(50);
    await tilt(0);
    await gone('dialog');
    await tap('Notizen zeigen');
    // A finger that is still on a field opens nothing any more.
    await run("arguments[0].dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, pointerId: 7 })); arguments[1].click()", await find('Dolch, Ben'), await find('Notizen verdecken'));
    await sleep(700);
    assert.equal(await run("return document.querySelector('dialog')"), null);
    await tap('Notizen zeigen');
  },
  async 'a field tells its history, and the game can be played back from there'() {
    await hold('Dolch, Ben');
    await says('Verlauf dieses Felds');
    await says('Selbst markiert');
    await look('field-history');
    await run("[...document.querySelectorAll('dialog .row button')].at(-1).click()");
    await says('Schritt');
    assert.ok(await run("const box = document.querySelector('.changed').getBoundingClientRect(); return box.top > 0 && box.bottom < document.querySelector('.replay-side').getBoundingClientRect().top"));
    assert.equal(await run("return document.querySelectorAll('.table-frame button').length"), 0);
    await look('replay');
    const at = () => run("return document.querySelector('.slider').value");
    const before = Number(await at());
    await tap('Ein Schritt zurück');
    assert.equal(Number(await at()), before - 1);
    await tap('Abspielen');
    await until('goes on by itself', async () => Number(await at()) > before - 1);
    await tap('Zurück');
    await is('Dolch, Ben', 'hat die Karte');
  },
  async 'own marks can be made, used, changed and deleted'() {
    // Also from a field that is filled in already.
    await hold('Pistole, David');
    await tap('Eigene Markierungen verwalten');
    await says('Markierung hinzufügen');
    await tap('Markierung hinzufügen');
    await fill('Emoji', '👀👍🎲');
    await fill('Bedeutung', 'zweimal gefragt');
    assert.equal(await run("return document.querySelector('dialog input').value"), '👀👍');
    await look('edit-mark');
    await tap('Speichern');
    await gone('dialog');
    await look('marks');
    await tap('Zurück');
    await hold('Heizungsrohr, David');
    await tap('zweimal gefragt');
    await is('Heizungsrohr, David', 'zweimal gefragt');
    await page('settings/marks', 'zweimal gefragt');
    await tap('zweimal gefragt löschen', 'Löschen');
    await gone('dialog');
    assert.ok(!(await text()).includes('zweimal gefragt'));
    await driver('POST', '/back');
    // The game still shows it.
    await is('Heizungsrohr, David', 'zweimal gefragt');
  },
  async 'an edition can be copied, changed and played'() {
    await page('settings/editions', 'Kopieren und ändern');
    await look('editions');
    await tap('Klassisch, mit Frau Weiß');
    await fill('Name der Ausgabe', 'Unser Spiel');
    await fill('Karte', '');
    await tap('Speichern');
    await says('Jede Karte braucht einen Namen.');
    await fill('Karte', 'Tante Emma');
    await tap('Symbol für Tante Emma');
    await look('symbol');
    await fill('Oder ein eigenes Emoji', '🧁🧁');
    await tap('Speichern');
    await gone('dialog');
    await look('edition');
    // Changes are not lost by going back.
    await driver('POST', '/back');
    await says('Änderungen verwerfen?');
    await tap('Abbrechen');
    await gone('dialog');
    await tap('Speichern');
    await says('Eigene Ausgaben');
    await tap('Unser Spiel');
    await until('loaded', () => run("return document.querySelector('.card-fields input')?.value === 'Tante Emma'"));
    await fill('Karte', 'Onkel Otto');
    await driver('POST', '/back');
    await tap('Verwerfen');
    await says('Eigene Ausgaben');
    await page('new', 'Spielen mit');
    await tap('Ausgabe', 'Unser Spiel');
    await says('Tante Emma');
    const library = JSON.parse((await stored())['clue-detective.library']);
    assert.equal(library.editions.at(-1).cards[0].symbol, 'emoji:🧁');
  },
  async 'what another tab has stored is not overwritten, and what cannot be stored is told'() {
    const library = () => run("return JSON.parse(localStorage.getItem('clue-detective.library'))");
    await page('settings/marks', 'Markierung hinzufügen');
    await run(`const library = JSON.parse(localStorage.getItem('clue-detective.library'));
      library.editions.push({ ...library.editions[0], key: 'own.2', name: 'Vom anderen Tab' });
      localStorage.setItem('clue-detective.library', JSON.stringify(library));
      dispatchEvent(new StorageEvent('storage'));`);
    await tap('Markierung hinzufügen');
    await fill('Emoji', '🎯');
    await fill('Bedeutung', 'später');
    await tap('Speichern');
    await gone('dialog');
    assert.ok((await library()).editions.some((one) => one.name === 'Vom anderen Tab'));
    assert.ok((await library()).marks.some((one) => one.meaning === 'später'));
    // No room: the page changes, but the message stays until it was read.
    await page('settings/editions', 'Vom anderen Tab');
    await tap('Vom anderen Tab');
    await fill('Name der Ausgabe', 'Eine viel zu große Ausgabe');
    await run(`let size = 1 << 22;
      for (let n = 0; size > 0;) try { localStorage.setItem('full' + n, 'x'.repeat(size)); n++; } catch { size >>= 1; }`);
    await tap('Speichern');
    await until('left the page', async () => (await run('return location.hash')) === '#/settings/editions');
    await says('Nicht gespeichert');
    await run("for (const name of Object.keys(localStorage)) if (name.startsWith('full')) localStorage.removeItem(name)");
    await tap('OK');
    await gone('dialog');
    await tap('Eine viel zu große Ausgabe löschen', 'Löschen');
    await gone('dialog');
  },
  async 'a photo tells which edition is played'() {
    await page('', 'Anna, Ben, Clara, David');
    // Past the service worker: also then all files of the recognition must be kept, which shows once there is no connection.
    await driver('POST', '/refresh');
    await says('Anna, Ben, Clara, David');
    await page('new', 'Spielen mit');
    await type(1, ' die Erste');
    await tap('Ausgabe', 'Ausgabe per Foto erkennen');
    await says('nirgendwohin geschickt');
    await look('photo');
    // A sheet names everything, so there is nothing to ask.
    await give('tests/photos/sheet.jpg');
    await says('Das Foto wird gelesen');
    await look('photo-reading');
    await recognised('Erkannt: 2015, mit Dr. Orchidee');
    await look('photo-known');
    await tap('Diese Ausgabe nehmen');
    await gone('dialog');
    await says('Dr. Orchidee');
    assert.ok(!(await text()).includes('Tante Emma'));
    // On a board stand only the rooms, and those are the same in several editions.
    await tap('Ausgabe per Foto erkennen');
    await give('tests/photos/board.jpg');
    await recognised('Die Namen passen zu mehreren Ausgaben');
    await look('photo-several');
    await tap('2023, mit Köchin Weiß');
    await gone('dialog');
    await says('Anwältin Porz');
  },
  async 'the sheet of an unknown edition becomes one of my own'() {
    await tap('Ausgabe per Foto erkennen');
    await give('tests/photos/unknown-sheet.jpg');
    await recognised('Diese Ausgabe kennt die App noch nicht');
    await look('photo-new');
    await tap('Eigene Ausgabe anlegen');
    await until('editor', () => run("return [...document.querySelectorAll('.card-fields input')].some((e) => e.value === 'Madame Flieder')"));
    await fill('Name der Ausgabe', 'Am Hafen');
    await tap('Speichern');
    // Back where the game is being prepared, with everything that was entered before.
    await says('Spielen mit');
    await says('Angelhaken');
    assert.equal((await names())[0], 'Anna die Erste');
    const edition = JSON.parse((await stored())['clue-detective.library']).editions.find((one) => one.name === 'Am Hafen');
    assert.deepEqual(['person', 'weapon', 'room'].map((kind) => edition.cards.filter((card) => card.key.startsWith(kind)).length), [6, 5, 7]);
  },
  async 'a photo that cannot be read is no problem, and reading can be stopped'() {
    await tap('Ausgabe', 'Ausgabe per Foto erkennen');
    await give('tests/long-game.json');
    await recognised('Dieses Bild lässt sich nicht öffnen');
    await give('tests/photos/board.jpg');
    await says('Das Foto wird gelesen');
    await tap('Abbrechen');
    await says('nirgendwohin geschickt');
    await sleep(1000);
    assert.ok(!(await text()).includes('mehreren Ausgaben'));
    await tap('Schließen');
    await gone('dialog');
  },
  async 'the other settings are in order'() {
    await page('settings', 'Am Tisch');
    await look('settings');
    for (const [name, words] of [['look', 'Farben'], ['effects', 'Konfetti'], ['about', 'Marken von Hasbro'], ['licences', 'Apache'], ['news', '0.5.1']]) {
      await page(`settings/${name}`, words);
      await look(name);
    }
    assert.ok(!(await text()).includes('Unreleased'));
  },
  async 'a long game with many players fits on every screen, light and dark, with large letters'() {
    await page('settings/backup', 'Backup importieren');
    const outcome = "return document.querySelector('.outcome')?.innerText ?? ''";
    await driver('POST', `/element/${id(await run("return document.querySelector('input[type=file]')"))}/value`, { text: path.join(ROOT, 'tests/long-game.json') });
    await until('imported', async () => (await run(outcome)).trim() === '1 Spiel hinzugefügt.');
    const pages = {
      games: async () => { await driver('POST', '/url', { url: `${HOME}#/` }); await says('Neues Spiel'); },
      settings: () => page('settings', 'Am Tisch'),
      look: () => page('settings/look', 'Farben'),
      atTheTable: () => page('settings/table', 'Beim Hinlegen'),
      angle: async () => { await page('settings/angle', 'Verdecken unter'); await tilt(40, 100); },
      marks: () => page('settings/marks', 'Markierung hinzufügen'),
      editions: () => page('settings/editions', 'Kopieren und ändern'),
      edition: () => page('settings/edition/2008-de', 'Name der Ausgabe'),
      symbol: () => tap('Symbol für Gloria Roth'),
      effects: () => page('settings/effects', 'Konfetti'),
      about: () => page('settings/about', 'Marken von Hasbro'),
      backup: () => page('settings/backup', 'Backup importieren'),
      news: () => page('settings/news', '0.5.1'),
      tour: () => page('settings/introduction', 'Willkommen'),
      guide: () => page('settings/guide', 'Ein Spiel beginnen'),
      guideCards: () => tap('Weiter'),
      guideTable: () => tap('Weiter', 'Weiter'),
      guideNote: () => tap('Weiter', 'Weiter', 'Weiter'),
      guideEnd: () => tap('Weiter', 'Weiter'),
      replay: () => page('game/long/replay/20', 'Schritt 20'),
      new: () => page('new', 'Spielen mit'),
      photo: () => tap('Ausgabe', 'Ausgabe per Foto erkennen'),
      setup: async () => { await driver('POST', '/url', { url: `${HOME}#/game/long/setup` }); await says('Mitspieler'); },
      table: async () => { await driver('POST', '/url', { url: `${HOME}#/game/long` }); await tap('Tabelle'); },
      history: async () => tap('Verlauf'),
      field: async () => { await tap('Tabelle'); await hold(await run("return document.querySelector('tbody button.field').getAttribute('aria-label')")); },
      menu: async () => tap('Schließen', 'Mehr'),
      help: async () => tap('Hilfe'),
      level: async () => { await tap('Schließen', 'Mehr', 'Hilfestufe'); await says('von 4'); },
      oneOf: async () => { await tap('Schließen'); await run("document.querySelector('.name-button').click()"); await says('Was weißt du über'); },
      entry: async () => { await tap('Schließen', 'Verdacht eintragen'); await says('Wer zeigt eine Karte?'); },
    };
    const faults = [];
    for (const [size, width, height, letters] of [['tall', 360, 640, 1], ['wide', 640, 360, 1], ['large', 360, 640, 2], ['tablet', 1000, 700, 1]]) {
      await screen(width, height);
      for (const theme of ['light', 'dark']) for (const [page, open] of Object.entries(pages)) {
        await open();
        await run("document.documentElement.style.fontSize = arguments[0]; document.documentElement.dataset.theme = arguments[1]", `${letters * 100}%`, theme);
        if (page.startsWith('guide')) {
          await painted();
          // With large letters the words come first, and the picture waits below them for whoever has read them.
          await run(`const aimed = document.querySelector('[data-aim]'), guide = document.querySelector('.guide');
            if (!aimed || guide.scrollHeight <= guide.clientHeight) return;
            guide.scrollTop = guide.scrollHeight;
            const above = guide.getBoundingClientRect().top - aimed.getBoundingClientRect().top;
            if (above > 0) guide.scrollTop -= above + 8`);
        }
        await shot(`${size}-${theme}-${page}`);
        for (const fault of await run(LAYOUT)) faults.push(`${size}, ${theme}, ${page}: ${fault}`);
      }
    }
    assert.equal(faults.join('\n'), '');
    await run("document.documentElement.removeAttribute('style')");
    await screen(360, 720);
    // Leaves the game, or it would be opened again below.
    await pages.games();
  },
  async 'language and colours follow the choice at once and stay'() {
    await page('settings/look', 'Farben');
    await run("document.querySelectorAll('input[type=radio]')[5].click()");
    await says('Look and language');
    await run("document.querySelectorAll('input[type=radio]')[2].click()");
    assert.equal(await run('return getComputedStyle(document.body).backgroundColor'), 'rgb(20, 18, 24)');
    await driver('POST', '/refresh');
    await says('Look and language');
    assert.equal(await run('return getComputedStyle(document.body).backgroundColor'), 'rgb(20, 18, 24)');
    await look('dark');
  },
  async 'after an update it tells what is new, but not in the middle of a game'() {
    await page(`game/${(await mine()).id}`, 'Table');
    await run("localStorage.setItem('clue-detective.setting.seen_version', '0.5.0')");
    await driver('POST', '/refresh');
    await says('Table');
    assert.ok(!(await text()).includes('Version 0.5.1'));
    await page('', 'New game');
    await driver('POST', '/refresh');
    await says('Version 0.5.1');
    assert.ok(!(await text()).includes('Version 0.5.0'));
    await look('update');
    // The new setting comes with its control, and begins as the last round was played.
    await tap('Next');
    await says('Your way of playing');
    await says('of 4: ');
    await look('update-setting');
    await tap('Next');
    await says('One of three cards');
    await says('Show small numbers');
    await says('Set question marks');
    const both = await text();
    assert.ok(both.indexOf('Set question marks') < both.indexOf('Show small numbers'));
    await look('update-one-of');
    await tap('Let’s go');
    await says('New game');
    await driver('POST', '/refresh');
    await says('New game');
  },
  async 'a won game is celebrated'() {
    const game = await mine();
    await page(`game/${game.id}`, 'Table');
    await tap('Finish game');
    await says('Who has won?');
    await tap('Anna (me)');
    // Back to all games, without another tap.
    await until('the list of games', () => run("return location.hash === '#/'"));
    await says('won by you');
    await gone('dialog');
    assert.equal((await games()).find((one) => one.id === game.id).finished, true);
  },
  async 'the next game keeps the players, but begins without cards'() {
    await tap('New game');
    await says('0 chosen');
    assert.deepEqual(await names(), ['Anna', 'Ben', 'Clara', 'David']);
    // Also where it is folded: only the round and the edition are chosen.
    assert.deepEqual(await run("return [...document.querySelectorAll('.chip[aria-pressed=true]')].map((e) => e.textContent.trim())"),
      ['Anna, Ben, Clara, David', 'Classic (German), with Frau Weiß']);
    await tap('Back');
    await says('won by you');
  },
  async 'a finished game can be continued, and offers to finish it only then'() {
    const game = await mine();
    await page(`game/${game.id}`, 'Table');
    assert.equal(await run("return document.querySelectorAll('.foot button').length"), 1);
    await tap('More', 'Continue game');
    await gone('dialog');
    await find('Finish game');
    await page('', 'New game');
  },
  async 'after the game it can be watched together: nothing is covered, and a tap changes nothing'() {
    const game = await mine();
    const covered = async () => (await text()).includes('Your notes are hidden');
    await run("localStorage.setItem('clue-detective.setting.auto_hide', 'true')");
    await page(`game/${game.id}`, 'Table');
    await driver('POST', '/refresh');
    // Nobody has finished it yet, so it is still covered, and says how to end that.
    await tap('More', 'Play back the game');
    await tilt(50);
    await tilt(0);
    await until('covered', covered);
    await look('replay-covered');
    await run("document.documentElement.style.fontSize = '200%'");
    await look('replay-covered-large');
    await run("document.documentElement.removeAttribute('style')");
    await tap('Finish game', 'Ben');
    await gone('dialog');
    const at = async () => Number(await run("return document.querySelector('.slider')?.value ?? -1"));
    const step = await until('goes on', async () => { const now = await at(); return now >= 0 ? now + 1 : 0; });
    await tilt(50);
    await tilt(0);
    await until('goes on', async () => (await at()) >= step);
    assert.equal(await covered(), false);
    assert.ok(!(await text()).includes('Hide notes'));
    await tap('Back');
    await says('Play back the game');
    await tilt(50);
    await tilt(0);
    assert.equal(await covered(), false);
    await look('finished');
    const before = JSON.stringify((await mine()).marks);
    await tap('Table', 'Dolch, Ben');
    await says('History of this field');
    assert.ok(!(await text()).includes('Manage marks'));
    await tap('Close');
    await gone('dialog');
    await tap('History', 'More');
    await says('Continue game');
    assert.ok(!(await text()).includes('Wrong accusation'));
    assert.equal(await run("return document.querySelectorAll('.list button').length"), 0);
    await look('finished-menu');
    assert.equal(JSON.stringify((await mine()).marks), before);
    await tap('Continue game');
    await gone('dialog');
    await find('Add suspicion');
    await tap('Table');
    await run("localStorage.setItem('clue-detective.setting.auto_hide', 'false')");
    await page('', 'New game');
    await driver('POST', '/refresh');
    await says('New game');
  },
  async 'who does not enter suspicions gets only the table'() {
    const tabs = () => run("return document.querySelectorAll('[role=tab]').length");
    const offered = async () => (await text()).includes('Add suspicion');
    await page('settings/table', 'Enter suspicions');
    await tap('Enter suspicions');
    // What was entered before stays in sight.
    await page(`game/${(await mine()).id}`, 'History');
    assert.equal(await offered(), false);
    await page('', 'New game');
    await tap('New game', 'Fräulein Gloria', 'Start game');
    await says('Finish game');
    assert.deepEqual([await tabs(), await offered()], [0, false]);
    await look('table-only');
    await screen(640, 360);
    await look('table-only-wide');
    await screen(360, 640);
    await run("document.documentElement.style.fontSize = '200%'");
    await look('table-only-large');
    await run("document.documentElement.removeAttribute('style')");
    await screen(360, 720);
    await tap('More', 'Wrong accusation');
    await says('Who accused?');
    await tap('Close');
    await tap('Finish game', 'Nobody or not known');
    await says(', finished');
    // The latest comes first.
    await tap('Delete game with Anna, Ben, Clara, David', 'Delete');
    await gone('dialog');
    await page('settings/table', 'Enter suspicions');
    await tap('Enter suspicions');
    await page(`game/${(await mine()).id}`, 'Add suspicion');
    await page('', 'New game');
  },
  async 'on paper the app only enters my cards, and one of three cards can be noted'() {
    await tap('New game', 'Fräulein Gloria', 'Seil', 'Küche', 'Halle');
    await level(HOME_KEY);
    await says('1 of 4: Paper');
    await tap('Start game');
    await tap('Dolch, Ben', 'Dolch, Ben');
    await is('Dolch, Ben', 'has the card');
    await is('Dolch, Clara', 'open');
    assert.ok(!(await text()).includes('still possible'));
    await tap('Ben');
    await says('What do you know about Ben?');
    assert.equal(await run("return document.querySelectorAll('.sheet-foot button:disabled').length"), 2);
    await tap('Oberst von Gatow', 'Pistole', 'Salon');
    await look('one-of');
    await tap('Has one of them');
    await gone('dialog');
    await says('Entered');
    for (const card of ['Oberst von Gatow', 'Pistole', 'Salon']) await is(`${card}, Ben`, 'open, one of three according to entry 1');
    // If the user wants it, a question mark stands there too. It is nobody's mark, so the next tap goes on from it.
    const here = await run('return location.hash.slice(2)');
    const turn = async (name) => { await page('settings/table', name); await tap(name); await page(here, 'Finish game'); };
    await turn('Set question marks');
    const maybe = 'may have the card, one of three according to entry 1';
    for (const card of ['Oberst von Gatow', 'Pistole', 'Salon']) await is(`${card}, Ben`, maybe);
    await look('questions');
    // The numbers have a switch of their own; what a screen reader says goes with them.
    await turn('Show small numbers');
    for (const card of ['Oberst von Gatow', 'Pistole', 'Salon']) await is(`${card}, Ben`, 'may have the card');
    assert.equal(await run("return document.querySelectorAll('.field .corner').length"), 0);
    await look('no-numbers');
    await turn('Show small numbers');
    await tap('Pistole, Ben');
    await is('Pistole, Ben', 'does not have the card');
    await is('Salon, Ben', maybe);
    await tap('Pistole, Ben');
    await is('Pistole, Ben', 'has the card');
    await is('Salon, Ben', 'open');
    await tap('Pistole, Ben');
    await is('Pistole, Ben', maybe);
    await turn('Set question marks');
    await is('Pistole, Ben', 'open, one of three according to entry 1');
    // A slip with "none" can be taken back, with the tick that it has replaced.
    await tap('Pistole, Clara', 'Pistole, Clara');
    await is('Pistole, Clara', 'has the card');
    await tap('Clara', 'Oberst von Gatow', 'Pistole', 'Salon', 'Has none of them');
    await gone('dialog');
    await is('Pistole, Clara', 'does not have the card');
    await says('Entered: Clara has none of them.');
    await tap('Undo');
    await is('Pistole, Clara', 'has the card');
    await is('Salon, Clara', 'open');
    await tap('Pistole, Clara', 'Pistole, Clara');
    // Nobody else has one: for the next player the cards are still chosen.
    await tap('Clara', 'Oberst von Gatow', 'Pistole', 'Salon', 'Has none of them');
    await gone('dialog');
    await is('Pistole, Clara', 'does not have the card');
    await tap('David', 'Has none of them');
    await gone('dialog');
    await is('Salon, David', 'does not have the card');
    await look('paper');
    await tap('More', 'Play back the game');
    await says('Step');
    await tap('Back');
    // The guide shows what this user does by hand, and leads back into the game.
    await tap('More', 'Help', 'How to use the app', 'Next', 'Next', 'Next', 'Next');
    await says('The others do not have it');
    assert.equal(await run("return document.querySelectorAll('.guide-scene .changed').length"), 2);
    await tap('Next', 'Next');
    await says('Somebody has none of three cards');
    await look('guide-paper');
    await tap('Skip');
    await is('Salon, David', 'does not have the card');
  },
  async 'with hints it tells that something follows, and where only when asked'() {
    await tap('More', 'Level of help');
    await level(END_KEY, LEFT_KEY);
    await says('3 of 4: Hints');
    await look('level');
    await tap('Save');
    await says('Who has one card more?');
    await tap('Not known');
    await gone('dialog');
    await tap('Oberst von Gatow, Ben', 'Salon, Ben');
    await says('Something can be worked out.');
    await look('hints');
    assert.ok(!(await text()).includes('worked out)'));
    await tap('Where?');
    await says('Take a closer look at “Oberst von Gatow”.');
    await is('Pistole, Ben', 'open, one of three according to entry 1');
    await screen(640, 360);
    await look('hints-wide');
    await screen(360, 640);
    await run("document.documentElement.style.fontSize = '200%'");
    await look('hints-large');
    await run("document.documentElement.removeAttribute('style')");
    await screen(360, 720);
    // Who has found it gets the next hint.
    await tap('Oberst von Gatow, Solution', 'Oberst von Gatow, Solution');
    await says('Something can be worked out.');
    await says('found');
    // The same hint again has to be asked for again.
    await tap('Oberst von Gatow, Solution', 'Oberst von Gatow, Solution');
    await is('Oberst von Gatow, Solution', 'open');
    await says('Something can be worked out.');
    await tap('Where?');
    await says('Take a closer look at “Oberst von Gatow”.');
    await tap('Oberst von Gatow, Solution', 'Oberst von Gatow, Solution');
    await tap('Hide notes');
    assert.ok(!(await text()).includes('worked out'));
    await tap('Show notes');
  },
  async 'combining fills it in, and tells when the solution is certain'() {
    await tap('More', 'Level of help');
    await level(END_KEY);
    await tap('Save');
    await gone('dialog');
    await says('Combining is on');
    await is('Pistole, Ben', 'has the card (worked out)');
    await tap('Leuchter, Solution', 'Rohrzange, Solution');
    await says('The solution is certain: Oberst von Gatow, Heizungsrohr, Salon');
    await look('solved');
    await tap('History', '1. Ben has one of these');
    await says('What do you know about Ben?');
    assert.equal(await run("return document.querySelectorAll('dialog .chip[aria-pressed=true]').length"), 3);
    await tap('Close');
    await gone('dialog');
    await tap('Table', 'Finish game', 'Ben');
    await gone('dialog');
  },
  async 'the list of wins counts the finished games'() {
    await tap('List of wins');
    await says('Won 1 of 1');
    await look('wins');
    await tap('Back');
    await tap('Delete game with Anna, Ben, Clara, David', 'Delete');
    await gone('dialog');
  },
  async 'a damaged game is shown and left as it is'() {
    await run("localStorage.setItem('clue-detective.game.g1', '{\"version\": 1')");
    await driver('POST', '/url', { url: 'about:blank' });
    await driver('POST', '/url', { url: HOME });
    await says('This game cannot be read');
    assert.equal((await stored())['clue-detective.game.g1'], '{"version": 1');
  },
  async 'works without a connection'() {
    await until('service worker', () => run('return navigator.serviceWorker.controller !== null'));
    await new Promise((done) => { server.close(done); server.closeAllConnections(); });
    // Not the driver's refresh: that one goes past the service worker.
    await run('location.reload()');
    await sleep(300);
    await says('New game');
    await says('Anna, Ben, Clara, David');
    // The text recognition was kept when it was used.
    await tap('New game', 'Edition', 'Recognise the edition from a photo');
    await give('tests/photos/sheet.jpg');
    await recognised('Recognised: 2015 (German), with Dr. Orchidee');
    await tap('Close');
    await gone('dialog');
  },
  async 'the app can be reset, and begins anew'() {
    await run("localStorage.setItem('other', 'theirs')");
    await page('settings', 'Reset');
    await tap('Reset app', 'Delete everything');
    await says('Willkommen bei Detective Clues');
    assert.deepEqual(await stored(), { other: 'theirs' });
  },
  async 'asked for nothing but its own files, and nothing broke'() {
    assert.deepEqual([...new Set(asked)].filter((name) => !name.startsWith('/app/') && name !== '/favicon.ico'), []);
    assert.ok(wanted.some((url) => url.includes('/app/ocr/')));
    assert.deepEqual([...new Set(wanted)].filter((url) => !url.startsWith(HOME) && !/^(about|data|blob):/.test(url) && !url.endsWith('/favicon.ico')), []);
    assert.equal(await run("return document.getElementById('broken').hidden"), true);
    assert.deepEqual(complaints, []);
  },
};

let failed = false;
fs.rmSync(DOWNLOADS, { recursive: true, force: true });
fs.mkdirSync(DOWNLOADS, { recursive: true });
const gecko = spawn('geckodriver', ['--port', String(DRIVER)], { stdio: 'ignore' });
try {
  await new Promise((ready) => server.listen(PORT, '127.0.0.1', ready));
  await until('geckodriver', () => driver('GET', '/status').catch(() => null)).catch(() => { throw new Error('geckodriver does not answer'); });
  const options = { args: ['-headless'], prefs: { 'intl.accept_languages': 'de', 'ui.prefersReducedMotion': 1, 'ui.systemUsesDarkTheme': 0,
    // As on a phone, or the app would not offer to notice that it is laid down.
    'dom.maxtouchpoints.testing.value': 5,
    'browser.download.folderList': 2, 'browser.download.dir': DOWNLOADS, 'browser.download.useDownloadDir': true } };
  const { sessionId, capabilities } = await driver('POST', '/session', { capabilities: { alwaysMatch: { browserName: 'firefox', webSocketUrl: true, 'moz:firefoxOptions': options } } });
  session = `/session/${sessionId}`;
  socket = new WebSocket(capabilities.webSocketUrl);
  await new Promise((open, fail) => { socket.onopen = open; socket.onerror = fail; });
  socket.addEventListener('message', ({ data }) => {
    const { method, params } = JSON.parse(data);
    if (method === 'network.beforeRequestSent') wanted.push(params.request.url);
    if (method === 'log.entryAdded' && ['error', 'warn'].includes(params.level) && !expected(params)) complaints.push(`${params.level}: ${params.text}`);
  });
  await bidi('session.subscribe', { events: ['log.entryAdded', 'network.beforeRequestSent'] });
  await screen(360, 720);
  assert.deepEqual(await run('return [innerWidth, innerHeight]'), [360, 720]);
  for (const [name, step] of Object.entries(steps)) {
    try { await step(); } catch (error) {
      failed = true;
      await shot('failed');
      console.error(`FAILED ${name}: ${error.message.slice(0, 1500)}`);
      for (const complaint of complaints) console.error(complaint);
      break;
    }
  }
  if (!failed) console.log(`web: ${Object.keys(steps).length} steps in Firefox, 0 failed`);
} catch (error) {
  failed = true;
  console.error(`FAILED ${error.message}`);
} finally {
  if (session) await driver('DELETE', '').catch(() => {});
  gecko.kill();
  server.close();
}
process.exit(failed ? 1 : 0);
