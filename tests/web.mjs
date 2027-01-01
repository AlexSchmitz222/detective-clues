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
const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.png': 'image/png', '.webmanifest': 'application/manifest+json' };

const asked = [];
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
async function until(what, check) {
  for (let i = 0; i < 60; i++) {
    const found = await check();
    if (found) return found;
    await sleep(50);
  }
  throw new Error(`nothing: ${what}\non the page: ${await text()}`);
}

const IN_FRONT = `const front = document.querySelector('dialog[open]') ?? document;
  const named = (e) => (e.getAttribute('aria-label') ?? e.innerText ?? '').trim().replace(/\\s+/g, ' ');`;
/** The control with this name, in the dialog if one is open. */
const find = (name) => until(name, () => run(`${IN_FRONT}
  const all = [...front.querySelectorAll('button, a, input, summary, label')].concat(...document.querySelectorAll('.notes button')).filter((e) => e.checkVisibility());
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
  for (const e of front.querySelectorAll('.scroll, .sheet-body, .table-frame')) if (e.clientHeight < 100) wrong.add(e.className + ' has only ' + e.clientHeight + ' px');
  for (const e of front.querySelectorAll('button, a, summary, label:has(input), input')) {
    if (!seen(e) || e.matches('label input')) continue;
    const box = e.getBoundingClientRect();
    const about = e.matches('.player > input') ? { width: 48, height: 48 } : box;
    if (about.width < 47.5 || about.height < 47.5) wrong.add(label(e) + ' is only ' + Math.round(box.width) + ' x ' + Math.round(box.height));
    if (!table?.contains(e) && (box.left < -0.5 || box.right > innerWidth + 0.5)) wrong.add(label(e) + ' sticks out');
  }
  const rgb = (color) => color.match(/[\\d.]+/g).map(Number);
  const light = (color) => rgb(color).slice(0, 3).map((c) => (c /= 255) <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4).reduce((sum, c, i) => sum + c * [0.2126, 0.7152, 0.0722][i], 0);
  const contrast = (a, b) => { const [x, y] = [light(a), light(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
  const behind = (e) => { for (; e; e = e.parentElement) { const c = getComputedStyle(e).backgroundColor; if ((rgb(c)[3] ?? 1) > 0) return c; } return 'rgb(255, 255, 255)'; };
  const all = [...front.querySelectorAll('*'), ...document.querySelectorAll('.notes *')].filter((e) => seen(e) && !e.closest(':disabled, .dot, .emoji'));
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
async function look(name) {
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
/** The size of the screen in the units of the page. A window cannot be as narrow as a phone. */
const screen = async (width, height) => bidi('browsingContext.setViewport', { context: await driver('GET', '/window'), viewport: { width, height } });

const steps = {
  async 'begins without games, in the language of the browser'() {
    await driver('POST', '/url', { url: HOME });
    await says('Noch keine Spiele');
    assert.equal(await run('return document.documentElement.lang'), 'de');
    await look('first');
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
    await tap('Fräulein Gloria', 'Seil', 'Küche', 'Halle');
    await tap('Mitkombinieren');
    await look('setup');
    await tap('Spiel starten');
  },
  async 'asks who has one card more, as the cards do not divide evenly'() {
    await says('Wer hat eine Karte mehr?');
    await tap('Ben', 'Clara');
    await gone('dialog');
    await says('Mitkombinieren ist an');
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
    await tap('Einstellungen');
    const file = path.join(ROOT, 'tests/android-backup.json');
    const choose = async () => driver('POST', `/element/${id(await run("return document.querySelector('input[type=file]')"))}/value`, { text: file });
    const before = Object.keys(await stored()).filter((name) => name.includes('.game.')).length;
    await choose();
    await until('imported', async () => Object.keys(await stored()).filter((name) => name.includes('.game.')).length > before);
    await until('outcome', () => run("return document.querySelector('.outcome') !== null"));
    await look('settings');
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
  async 'a long game with many players fits on every screen, light and dark, with large letters'() {
    const outcome = "return document.querySelector('.outcome')?.innerText ?? ''";
    await driver('POST', `/element/${id(await run("return document.querySelector('input[type=file]')"))}/value`, { text: path.join(ROOT, 'tests/long-game.json') });
    await until('imported', async () => (await run(outcome)).trim() === '1 Spiel hinzugefügt.');
    const pages = {
      games: async () => { await driver('POST', '/url', { url: `${HOME}#/` }); await says('Neues Spiel'); },
      settings: async () => { await driver('POST', '/url', { url: `${HOME}#/settings` }); await says('Farben'); },
      setup: async () => { await driver('POST', '/url', { url: `${HOME}#/game/long/setup` }); await says('Mitspieler'); },
      table: async () => { await driver('POST', '/url', { url: `${HOME}#/game/long` }); await tap('Tabelle'); },
      history: async () => tap('Verlauf'),
      menu: async () => tap('Mehr'),
      help: async () => tap('Hilfe'),
      entry: async () => { await tap('Schließen', 'Verdacht eintragen'); await says('Wer zeigt eine Karte?'); },
    };
    const faults = [];
    for (const [size, width, height, letters] of [['tall', 360, 640, 1], ['wide', 640, 360, 1], ['large', 360, 640, 2], ['tablet', 1000, 700, 1]]) {
      await screen(width, height);
      for (const theme of ['light', 'dark']) for (const [page, open] of Object.entries(pages)) {
        await open();
        await run("document.documentElement.style.fontSize = arguments[0]; document.documentElement.dataset.theme = arguments[1]", `${letters * 100}%`, theme);
        await shot(`${size}-${theme}-${page}`);
        for (const fault of await run(LAYOUT)) faults.push(`${size}, ${theme}, ${page}: ${fault}`);
      }
    }
    assert.equal(faults.join('\n'), '');
    await run("document.documentElement.removeAttribute('style')");
    await screen(360, 720);
    // Leaves the game, or it would be opened again below.
    await pages.games();
    await pages.settings();
  },
  async 'language and colours follow the choice at once and stay'() {
    await run("document.querySelectorAll('input[type=radio]')[5].click()");
    await says('Your games are only in this browser');
    await run("document.querySelectorAll('input[type=radio]')[2].click()");
    assert.equal(await run('return getComputedStyle(document.body).backgroundColor'), 'rgb(20, 18, 24)');
    await driver('POST', '/refresh');
    await says('Your games are only in this browser');
    assert.equal(await run('return getComputedStyle(document.body).backgroundColor'), 'rgb(20, 18, 24)');
    await look('dark');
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
  },
  async 'asked for nothing but its own files, and nothing broke'() {
    assert.deepEqual([...new Set(asked)].filter((name) => !name.startsWith('/app/') && name !== '/favicon.ico'), []);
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
    'browser.download.folderList': 2, 'browser.download.dir': DOWNLOADS, 'browser.download.useDownloadDir': true } };
  const { sessionId, capabilities } = await driver('POST', '/session', { capabilities: { alwaysMatch: { browserName: 'firefox', webSocketUrl: true, 'moz:firefoxOptions': options } } });
  session = `/session/${sessionId}`;
  socket = new WebSocket(capabilities.webSocketUrl);
  await new Promise((open, fail) => { socket.onopen = open; socket.onerror = fail; });
  socket.addEventListener('message', ({ data }) => {
    const { method, params } = JSON.parse(data);
    if (method === 'log.entryAdded' && ['error', 'warn'].includes(params.level)) complaints.push(`${params.level}: ${params.text}`);
  });
  await bidi('session.subscribe', { events: ['log.entryAdded'] });
  await screen(360, 720);
  assert.deepEqual(await run('return [innerWidth, innerHeight]'), [360, 720]);
  for (const [name, step] of Object.entries(steps)) {
    try { await step(); } catch (error) {
      failed = true;
      await shot('failed');
      console.error(`FAILED ${name}: ${error.message.slice(0, 1500)}`);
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
