// Zero played end to end in a headless browser at phone size, against the
// beach on this computer (tests/zero-beach.mjs) with Claude stood in, so
// nothing reaches the real beach or spends a key (spine:zero 4.7).
//   node tests/zero-play.mjs            every table
//   node tests/zero-play.mjs A..G       one or more: A host + 8 computer seats,
//                                       B host + 2 phones by the link + 6 computer,
//                                       C nine people by the link, D someone leaves and
//                                       comes back by the link, E the room is locked,
//                                       F Claude refuses the host's key, G three people, no key,
//                                       H Look around, I closing the game, J the foot, K voting again,
//                                       L the flip and the clock, M a bond table (three hands of joining, one sentence)
// Screenshots, when asked for with SHOTS=<dir>, land there.
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { serve } from './zero-beach.mjs';
const require = createRequire(import.meta.url);
const { chromium, devices } = require('playwright');   // the machine's own Playwright
const Z = require('../zero-law.js');
const L = require('../zero-look.js');

const PHONE = devices['iPhone 13'];
const SHOTS = process.env.SHOTS || '';
const which = (process.argv[2] || 'ABCDEFGIJLMHK').toUpperCase();

// ---- Claude, stood in -------------------------------------------------------------------
const WORDS = {
  'Child': ['puddle', 'kite', 'crayon', 'blanket', 'tadpole', 'conker'],
  'Sailor': ['fog', 'harbour', 'gale', 'rope', 'compass', 'tide'],
  'Poet': ['hush', 'ember', 'threshold', 'breath', 'salt', 'echo'],
  'Engineer': ['signal', 'circuit', 'lever', 'voltage', 'gear', 'sensor'],
  'Grandmother': ['snow', 'kettle', 'quilt', 'letter', 'jam', 'shawl'],
  'Chef': ['simmer', 'knife', 'bread', 'stock', 'pan', 'apron'],
  'Farmer': ['snow', 'lambing', 'hedge', 'mud', 'barn', 'gate'],
  'Night nurse': ['ward', 'chart', 'monitor', 'hush', 'lamp', 'pulse']
};
const PERSONAS = Object.keys(WORDS);
// What each says at the table when asked (vote: after the vote; else after the flop), and how the page should show it.
const SAYS = {
  'Child': v => v ? '"I liked that one!"' : 'Look, the same word twice!',
  'Sailor': v => 'Well now, that is how the wind sits tonight, and I have seen it sit so before on longer watches than this one, mark me.',
  'Poet': v => v ? 'That line holds the ring.' : 'A hush, then the turn.',
  'Engineer': v => '',
  'Grandmother': v => v ? 'Lovely. Well done, dear.' : 'Oh, bless.',
  'Chef': v => v ? 'Service!' : 'Hot plates, everyone.',
  'Farmer': v => v ? 'Fair enough.' : 'Aye.',
  'Night nurse': v => v ? 'Quietly done.' : '“Shh. Look.”'
};
// a remark over a hundred characters is cut there, back to the last whole word before it, and closed with …
const cutAsThePageDoes = x => x.length > 100 ? x.slice(0, 100).split(' ').slice(0, -1).join(' ') + '…' : x;
const SHOWN = {
  'Child': v => v ? 'I liked that one!' : 'Look, the same word twice!',
  'Sailor': v => cutAsThePageDoes(SAYS['Sailor'](v)),
  'Poet': v => v ? 'That sentence keeps the words.' : 'A hush, then the turn.',
  'Grandmother': v => v ? 'Lovely. Well done, dear.' : 'Oh, bless.',
  'Chef': v => v ? 'Service!' : 'Hot plates, everyone.',
  'Farmer': v => v ? 'Fair enough.' : 'Aye.',
  'Night nurse': v => v ? 'Quietly done.' : 'Shh. Look.'
};
const seatOf = (t, name) => Number(Object.keys(t.roster).find(k => t.roster[k].name === name));
const hostSeats = [];           // where each table's host was dealt, across the run
const calls = { word: 0, eye: 0, line: 0, vote: 0, pick: 0, bond: 0, bondPrompts: [], say: 0, sayPrompts: [], headersOk: true, models: new Set(), badWords: [], signed: false, voteOptions: [], sawPoem: 0, limitTold: 0, tooLong: 0, tooLongTold: [] };
const BANNED = /\b(ring|holds|lines?)\b/i;          // never on screen, nor in the computer players' instructions (spine:zero 4.23)
const turns = {};
async function claudeRoute(route) {
  const req = route.request();
  const cors = { 'access-control-allow-origin': '*', 'access-control-allow-headers': '*', 'access-control-allow-methods': 'POST, OPTIONS' };
  if (req.method() === 'OPTIONS') return route.fulfill({ status: 204, headers: cors });
  const h = req.headers();
  if (!h['x-api-key'] || h['anthropic-dangerous-direct-browser-access'] !== 'true' || !h['anthropic-version']) calls.headersOk = false;
  const body = JSON.parse(req.postData());
  calls.models.add(body.model);
  const sys = body.system, user = body.messages[0].content;
  if (BANNED.test(sys + ' ' + user)) calls.badWords.push((sys + ' ' + user).match(BANNED)[0]);
  const persona = (/playing as the ([A-Za-z ]+)\./.exec(sys) || [])[1] || 'Child';
  const pi = PERSONAS.indexOf(persona);
  let out;
  if (/Answer as \{"say"/.test(user)) {
    // a remark at the table: the Engineer stays silent, the Sailor runs on, the Poet says it in the old jargon
    calls.say++;
    calls.sayPrompts.push({ persona, user });
    out = { say: SAYS[persona](/^The (vote is|joins are) in/.test(user)) };
  } else if (/Answer as \{"word"/.test(user)) {
    calls.word++;
    const zero = /The zero word is “([^”]+)”/.exec(user)[1];
    const k = persona + zero;
    turns[k] = (turns[k] || 0) + 1;
    const list = WORDS[persona];
    out = { word: list[(zero.length + turns[k] - 1) % list.length] };
  } else if (/may send out a word/.test(user)) {
    // honest: only a word that plainly does not belong, never its own
    calls.eye++;
    const me = Number((/seat (\d): [^\n]* \(your own\)/.exec(user) || [])[1]);
    const odd = [...user.matchAll(/^seat (\d): (\S+)/gm)].find(m => /^spreadsheet$/i.test(m[2]) && Number(m[1]) !== me);
    out = { seat: odd ? Number(odd[1]) : 0, why: odd ? 'that is not a light' : 'they all belong' };
  } else if (/Answer as \{"sentence"/.test(user)) {
    calls.line++;
    const left = /still in after the flop are: ([^.]+)\./.exec(user)[1].split(', ');
    const chips = Number(/You have (\d+) chips/.exec(user)[1]);
    if (/The poem so far, the winning sentences of the hands before this one:/.test(user) && /earns 1 more chip/.test(user)) calls.sawPoem++;
    if (/The page takes 150 characters at most, spaces counted/.test(user)) calls.limitTold++;
    const told = /Your last sentence ran to (\d+) characters, which is too long for the page\./.exec(user);
    if (told) calls.tooLongTold.push(Number(told[1]));
    out = { sentence: `${left.slice(0, 3).join(' and ')}, as a ${persona.toLowerCase()} sees it.`, stake: Math.min(chips, (pi % 4) + 1) };
    // As happened live: sentences longer than the page takes. The Engineer writes one too long until told so;
    // the Sailor never learns, and is cut to fit on the third try.
    const rambling = out.sentence.replace(/\.$/, '') + ', and then it goes on about ' + 'the tolerances and the load paths and the margins of safety, '.repeat(3) + 'at length.';
    if ((persona === 'Engineer' && !told) || persona === 'Sailor') { out.sentence = rambling; calls.tooLong++; }
  } else if (/Vote for one\. Judge only by the craft as the law states it/.test(user)) {
    calls.vote++;
    // the sentences come unsigned and numbered, in no seat order, with no name anywhere
    const n = [...user.matchAll(/^(\d+)\. /gm)].length;
    if (/\bseat \d|\((Matthew|Mira|Ann|Ben|Child|Sailor|Poet|Engineer|Grandmother|Chef|Farmer|Night nurse)\)/.test(user)) calls.signed = true;
    calls.voteOptions.push(n);
    // the Poet says it in the old jargon, to see the page put it plainly
    out = { choice: (pi % n) + 1, why: persona === 'Poet' ? 'this line holds the ring best' : 'it made the words belong, to a ' + persona.toLowerCase() };
  } else if (/The words still standing:/.test(user)) {
    // the join, at a bond table: a standing word that is not its own, by its seat; the Poet gives its reason in the old jargon
    calls.bond++;
    calls.bondPrompts.push(user);
    const opts = [...user.matchAll(/^seat (\d): (\S+)( \(your own\))?$/gm)].filter(m => !m[3]).map(m => Number(m[1]));
    out = { seat: opts[pi % opts.length], why: persona === 'Poet' ? 'this line holds the ring together' : 'they belong together, to a ' + persona.toLowerCase() };
  } else {
    calls.pick++;
    const seats = [...user.matchAll(/^seat (\d):/gm)].map(m => Number(m[1]));
    out = { seat: seats[0], why: 'deeper' };
  }
  await route.fulfill({
    status: 200, headers: cors, contentType: 'application/json',
    body: JSON.stringify({ id: 'msg_test', type: 'message', role: 'assistant', model: body.model, content: [{ type: 'thinking', thinking: '', signature: 'x' }, { type: 'text', text: JSON.stringify(out) }], stop_reason: 'end_turn', usage: { input_tokens: 10, output_tokens: 10 } })
  });
}

// ---- a person at a phone -----------------------------------------------------------------
async function phone(browser, base, clipboard) {
  const ctx = await browser.newContext({ ...PHONE, ...(clipboard ? { permissions: ['clipboard-read', 'clipboard-write'] } : {}) });
  await ctx.route('https://api.anthropic.com/**', claudeRoute);
  const page = await ctx.newPage();
  const errors = [];
  page.on('pageerror', e => errors.push(String(e)));
  page.on('console', m => { if (m.type() === 'error' && !/Failed to load resource/.test(m.text())) errors.push(m.text()); });
  await page.goto(base);
  return { ctx, page, errors };
}
// Through the door (door.js), as on Matthew's other pages: "I'm new", a name,
// the three words it offers, the card. With `asked`, the sheet has already
// opened by itself (a seat taken before a name).
async function signUp(page, name, asked) {
  if (!asked) await page.locator('#f-who button', { hasText: 'I’m new' }).click();
  await page.fill('#door-name', name);
  if (name === 'Matthew') await shot(page, 'door-new');
  const words = await page.locator('.door-words span').allTextContents();
  await page.check('#door-adult');
  await page.getByRole('button', { name: 'Carry on' }).click();
  await page.getByRole('button', { name: 'I’ve kept them' }).waitFor();
  await page.waitForFunction(() => { const i = document.querySelector('.door-card'); return !i || (i.src && i.src.startsWith('data:image/png')); });
  const card = await page.locator('.door-card').getAttribute('alt');
  if (name === 'Matthew') await shot(page, 'door-card');
  await page.getByRole('button', { name: 'I’ve kept them' }).click();
  return { words, card };
}
async function shot(page, name) {
  if (!SHOTS) return;
  fs.mkdirSync(SHOTS, { recursive: true });
  await page.screenshot({ path: path.join(SHOTS, name + '.png'), fullPage: true });
}
// Word chips on the cards (spine:zero 4.32): read at the showdown, when the
// bank has paid, and again when a word is chosen.
async function earnWhere(p, hand) {
  const r = await p.page.evaluate(() => {
    const t = document.getElementById('table');
    if (!t || t.hidden) return null;
    const ph = document.getElementById('t-phase').textContent, moves = document.getElementById('t-moves').textContent;
    const labels = {};
    document.querySelectorAll('#t-ring .seat').forEach(seat => {
      const who = seat.querySelector('.who').textContent.replace(/ · left$/, '');
      const e = seat.querySelector('.earn');
      labels[who] = e ? e.textContent : '';
    });
    // every word and name on one line, inside its card (a name may reach a little past it)
    const fits = Array.from(document.querySelectorAll('#t-ring .seat')).every(seat => {
      const c = seat.querySelector('.card'), w = seat.querySelector('.card .w'), who = seat.querySelector('.who');
      return (!w || (w.offsetWidth <= c.clientWidth && w.getClientRects().length === 1)) && who.scrollWidth <= who.clientWidth + 1 && who.getBoundingClientRect().height < 24;
    });
    const slip = document.querySelector('#t-moves .slip:disabled');
    const sofar = document.querySelector('#t-moves .sofar');
    const results = Array.from(document.querySelectorAll('#t-moves .results > .result')).map(r => ({ seat: Number(r.dataset.seat), l: r.querySelector('.l').textContent, by: r.querySelector('.by').textContent,
      whys: Array.from(r.querySelectorAll('.whys li')).map(li => li.textContent), box: r.tagName === 'DETAILS', open: !!r.open, won: r.classList.contains('won') }));
    return { showdown: /the showdown/.test(ph), picked: / picked /.test(moves), labels, fits, shown: !!document.querySelector('#t-ring .card .w'), results,
      sofar: sofar ? { lines: Array.from(sofar.querySelectorAll('.sofar-line')).map(x => x.textContent), hint: /The thread: pick up a word from the poem so far and earn 1 more chip\./.test(sofar.textContent) } : null,
      slip: slip ? Number(getComputedStyle(slip).opacity) : null, chipsNote: /Word chips: \+1 for a word still standing, \+2 if it is new to the tree\./.test(moves) };
  }).catch(() => null);
  if (!r) return;
  p.saw = p.saw || {};
  if (r.shown) p.saw.fits = p.saw.fits !== false && r.fits;
  if (r.slip != null) p.saw.slip = Math.min(p.saw.slip == null ? 1 : p.saw.slip, r.slip);
  if (r.chipsNote) p.saw.chipsNote = true;
  p.saw.results = p.saw.results || {}; p.saw.sofar = p.saw.sofar || {};
  if (hand && r.results.length && !p.saw.results[hand]) p.saw.results[hand] = r.results;
  if (hand && r.sofar && !p.saw.sofar[hand]) p.saw.sofar[hand] = r.sofar;
  if (!hand) return;
  p.earn = p.earn || {}; p.chosen = p.chosen || {};
  if (r.showdown && !p.earn[hand]) p.earn[hand] = r.labels;
  if (r.picked && !p.chosen[hand]) p.chosen[hand] = r.labels;
}
// The foot of every screen (spine:zero 4.24), read from whatever screen is showing: who is at
// this phone with "not you?", Back to the lobby, Close the game on game screens, then the credits,
// in that order, beneath the screen, and the credits over no control.
async function footAt(page) {
  return page.evaluate(() => {
    const on = ['lobby', 'invited', 'waiting', 'table', 'end', 'trailview', 'look'].find(id => !document.getElementById(id).hidden);
    if (!on) return null;
    let screen = on;
    const over = on === 'table' && Array.from(document.querySelectorAll('#t-moves button')).some(b => b.textContent === 'The poem');
    if (on === 'table') {
      const moves = document.getElementById('t-moves');
      const ph = (document.getElementById('t-phase').textContent.split('·')[1] || '').trim();
      screen = over ? 'the game over' : moves.querySelector('.picks.eye') || /Does any word not belong/.test(moves.textContent) ? 'the eye' : ph || 'finding the table';
    }
    const form = document.getElementById('lobby-form');
    if (on === 'lobby' && !form.hidden) screen = !document.getElementById('host-part').hidden ? 'lobby, hosting' : 'lobby, joining';
    const vis = n => !n.hidden && n.offsetParent !== null && n.getBoundingClientRect().height > 0;
    const r = n => n.getBoundingClientRect();
    const who = document.getElementById('f-who'), back = document.getElementById('f-back-part'), close = document.getElementById('t-close'), credits = document.querySelector('footer.foot');
    const shown = [who, back, close, credits].filter(vis);
    const inOrder = shown.every((x, k) => !k || r(x).top >= r(shown[k - 1]).bottom - 1);
    const text = who.textContent;
    const signed = /^You are .+ on this phone · not you\?$/.test(text), door = text === 'I’m new · I’ve been here';
    const wantBack = !(on === 'lobby' && form.hidden), wantClose = on === 'table' && !over;
    const below = r(who).top >= r(document.getElementById(on)).bottom - 1;
    const cr = r(credits);
    const controls = Array.from(document.querySelectorAll('button, input, textarea, a[href], select')).filter(c => !credits.contains(c) && vis(c));
    const clear = controls.every(c => { const x = r(c); return x.bottom <= cr.top || x.top >= cr.bottom || x.right <= cr.left || x.left >= cr.right; });
    const last = credits.nextElementSibling === null && credits.lastElementChild.textContent === 'made by Matthew Bushell' &&
      /With thanks to David Pinto, who built the ground these pages stand on/.test(credits.textContent) && credits.querySelector('a').href === 'https://beach.happyseaurchin.com/';
    const ok = vis(who) && (signed || door) && vis(back) === wantBack && vis(close) === wantClose && inOrder && below && clear && last;
    return { screen, ok, text, why: JSON.stringify({ text, back: vis(back), wantBack, close: vis(close), wantClose, inOrder, below, clear, last }) };
  }).catch(() => null);
}
// Recorded on every screen a phone passes through: the first time, and any time it is wrong.
async function recordFoot(p) {
  const f = await footAt(p.page);
  if (!f) return f;
  p.footAt = p.footAt || {};
  if (!(f.screen in p.footAt) || !f.ok) p.footAt[f.screen] = f.ok ? true : f.why;
  p.typeAt = p.typeAt || {};
  if (!(f.screen in p.typeAt)) p.typeAt[f.screen] = await typeAt(p.page);
  return f;
}
// Every screen a person sees, read for the words that must never appear.
const seenBanned = [];
async function watchWords(p) {
  const hit = await p.page.evaluate((src) => {
    const re = new RegExp(src, 'i');
    let txt = '';
    ['lobby', 'invited', 'waiting', 'table', 'end', 'trailview', 'look', 'revote'].forEach(id => { const n = document.getElementById(id); if (n && !n.hidden) txt += ' ' + n.innerText; });
    const m = txt.match(re);
    return m ? m[0] + ' in: …' + txt.slice(Math.max(0, m.index - 60), m.index + 40).replace(/\s+/g, ' ') + '…' : '';
  }, BANNED.source).catch(() => '');
  if (hit) seenBanned.push(hit);
}
const visible = async (loc) => (await loc.count()) > 0 && await loc.first().isVisible();

// The flip, watched from inside the page: every change to which cards are face up while the cards turn.
async function watchFlip(page) {
  await page.evaluate(() => {
    if (window.__flip) return;
    window.__flip = [];
    setInterval(() => {
      const t = document.getElementById('table');
      if (!t || t.hidden) return;
      const ph = document.getElementById('t-phase').textContent, moves = document.getElementById('t-moves');
      const turning = /The cards are turning, one at a time\./.test(moves.textContent);
      const up = [], struck = [], live = [];
      document.querySelectorAll('#t-ring .seat').forEach(seat => {
        const who = seat.querySelector('.who').textContent.replace(/ · left$/, '');
        if (seat.querySelector('.card .w:not(.soft)')) up.push(who);
        if (seat.classList.contains('struck')) struck.push(who);
        if (seat.classList.contains('live')) live.push(who);
      });
      const key = [ph, turning, up, struck, live].join('|'), last = window.__flip[window.__flip.length - 1];
      if (!last || last.key !== key) window.__flip.push({ key, at: Date.now(), ph, turning, up, struck, live,
        button: Array.from(moves.querySelectorAll('button')).some(b => /Turn the cards/.test(b.textContent)), eye: !!moves.querySelector('.picks.eye') });
    }, 25);
  }).catch(() => {});
}
// What the flip looked like for one hand, against the record: every sight of the table while the cards turned
// shows exactly the first so-many cards in the order of their seals, the last of them having its moment,
// and a word struck only once its match is face up.
async function flipChecks(label, page, t, n, opts = {}) {
  const h = t.hands[n - 1], nm = s => Z.nameOf(t, s);
  const order = Z.flipOrder(h).map(nm), seen = await page.evaluate(() => window.__flip || []);
  const mine = seen.filter(x => x.turning && x.ph.startsWith('Hand ' + ['', 'one', 'two', 'three', 'four'][n]));
  const counts = [];
  let ok = mine.length > 0, why = mine.length ? '' : 'never seen turning';
  mine.forEach(x => {
    const up = x.up.filter(w => order.includes(w)), k = up.length;
    counts.push(k);
    const wordOf = w => h.words[seatOf(t, w)];
    const matched = up.filter(w => !wordOf(w) || up.some(o => o !== w && wordOf(o) && Z.same(wordOf(o), wordOf(w))));
    const good = JSON.stringify(up.slice().sort()) === JSON.stringify(order.slice(0, k).sort()) && JSON.stringify(x.live) === JSON.stringify(k ? [order[k - 1]] : []) &&
      JSON.stringify(x.struck.filter(w => order.includes(w)).sort()) === JSON.stringify(matched.sort()) && !x.button && !x.eye;
    if (!good && ok) { ok = false; why = JSON.stringify({ order, up, live: x.live, struck: x.struck, matched }); }
  });
  const steps = new Set(counts).size;
  check(label + ': the cards turn one at a time in the order of their seals, the last turned having its moment, a match struck only when its second card turns; no button turns them (hand ' + n + ', ' + order.length + ' cards)',
    ok && counts.every((k, i) => !i || k >= counts[i - 1]) && steps >= (opts.steps || Math.min(3, order.length)) && Math.max(...counts) === order.length, why || 'saw ' + counts.join(','));
  return { first: (mine.find(x => x.up.some(w => order.includes(w))) || {}).at, start: (mine[0] || {}).at };
}
// Noted as the game passes: a computer player's remark on screen, and the clocks.
async function notice(p) {
  const r = await p.page.evaluate(() => {
    const t = document.getElementById('table');
    if (!t || t.hidden) return null;
    const says = document.getElementById('t-says');
    const moves = document.getElementById('t-moves'), head = moves.querySelector('p.ask');
    const hn = ['one', 'two', 'three', 'four'].indexOf((/Hand (one|two|three|four)/.exec(document.getElementById('t-phase').textContent) || [])[1]) + 1;
    const joined = head && /was joined most, by|were each joined by|stands alone, and goes/.test(head.textContent) ? { hand: hn, head: head.textContent, phase: document.getElementById('t-phase').textContent,
      pairs: Array.from(moves.querySelectorAll('.pair-note')).map(x => x.textContent), centre: document.getElementById('t-voice').textContent, pot: document.getElementById('t-pot').textContent,
      rows: Array.from(moves.querySelectorAll('.results > .result')).map(x => ({ seat: Number(x.dataset.seat), l: x.querySelector('.l').textContent, by: x.querySelector('.by').textContent, whys: Array.from(x.querySelectorAll('.whys li')).map(li => li.textContent), won: x.classList.contains('won') })),
      cards: Array.from(document.querySelectorAll('#t-ring .seat')).map(x => ({ who: x.querySelector('.who').textContent, earn: Array.from(x.querySelectorAll('.earn')).map(e => e.textContent), paired: x.classList.contains('paired'), win: x.classList.contains('win') })),
      buttons: Array.from(moves.querySelectorAll('button')).map(b => b.textContent), dealing: /Dealing the next hand/.test(moves.textContent) } : null;
    return { joined, ph: document.getElementById('t-phase').textContent, says: says && !says.hidden ? says.textContent : '', turning: /The cards are turning/.test(document.getElementById('t-moves').textContent),
      clocks: Array.from(document.querySelectorAll('#t-moves .clock')).map(c => [c.dataset.clock, c.parentElement.textContent]) };
  }).catch(() => null);
  if (!r) return;
  p.saw = p.saw || {};
  p.saw.says = p.saw.says || [];
  if (r.says && !p.saw.says.some(x => x.text === r.says && x.ph === r.ph)) p.saw.says.push({ text: r.says, ph: r.ph, turning: r.turning });
  if (r.joined) { p.saw.joined = p.saw.joined || {}; if (!p.saw.joined[r.joined.hand]) p.saw.joined[r.joined.hand] = r.joined; }
  p.saw.clocks = p.saw.clocks || [];
  r.clocks.forEach(c => { if (c[1] && !p.saw.clocks.some(x => x[0] === c[0] && x[1] === c[1])) p.saw.clocks.push(c); });
}
// The computer players' remarks, against the record: at most one after the flop and one after the vote a hand, each
// from a computer seat and asked once; shown at the table in the page's plain words; and no person's name told to Claude.
function sayChecks(label, t, p, people, asked) {
  const said = [];
  t.hands.forEach(h => ['flop', 'vote'].forEach(w => { if (h.says[w]) said.push({ hand: h.n, when: w, name: Z.nameOf(t, h.says[w].seat), seat: h.says[w].seat, text: h.says[w].text }); }));
  check(label + ': now and then a computer player says a short thing at the table: at most one when the cards are turned and one when the vote is in, each from a computer seat', said.length >= 1 && said.every(x => Z.isComputer(t, x.seat)), said.length + ' said');
  check(label + ': each remark is asked for once and never again (' + asked + ' asked over ' + t.hands.length + ' hands), and one that comes back empty is simply not said', asked >= said.length && asked <= 2 * t.hands.length && !said.some(x => x.name === 'Engineer'), asked + ' asked, ' + said.length + ' said');
  check(label + ': a remark is kept short and put in the page\'s plain words (a long one cut at a word, the old jargon never shown)', said.every(x => x.text === SHOWN[x.name](x.when === 'vote') && x.text.length <= 101), JSON.stringify(said.filter(x => x.text !== SHOWN[x.name](x.when === 'vote')).slice(0, 2)));
  const seen = (p.saw.says || []);
  check(label + ': the table shows it as a quiet line, “…” · the speaker, and never before the cards it speaks of have turned', seen.length >= 1 && seen.every(x => !x.turning && said.some(y => x.text === '“' + y.text + '” · ' + y.name)), JSON.stringify(seen.slice(0, 3)));
  const mine = calls.sayPrompts.slice(-asked);
  check(label + ': no person\'s name is told to Claude for a remark: a person is "a person at the table"', mine.length === asked && mine.every(x => !people.some(n => x.user.includes(n))) && (people.length === 0 || mine.some(x => /a person at the table/.test(x.user))), (mine.find(x => people.some(n => x.user.includes(n))) || {}).user);
}

// Play whatever the panel asks, until the poem. words(hand) gives this person's word.
async function play(p, words, opts = {}) {
  const { page } = p;
  const seen = new Set();
  const deadline = Date.now() + (opts.timeout || 240000);
  let hand = 0;
  p.saw = p.saw || {};
  p.footAt = p.footAt || {};
  await watchFlip(page);
  while (Date.now() < deadline) {
    await watchWords(p);
    await notice(p);
    if (opts.until && await opts.until(hand)) return true;
    if (await page.locator('#end').isVisible()) return true;
    const phase = (await page.locator('#t-phase').textContent().catch(() => '')) || '';
    const m = /Hand (one|two|three|four)/.exec(phase);
    if (m) hand = ['one', 'two', 'three', 'four'].indexOf(m[1]) + 1;
    await recordFoot(p);
    await earnWhere(p, hand);
    if (opts.shots && !seen.has(phase)) { seen.add(phase); await shot(page, opts.shots + '-' + phase.replace(/[^a-z]+/gi, '-').toLowerCase()); }
    try {
      if (await visible(page.locator('#m-word'))) {
        // the word for the hand on screen at this very moment, written and sealed in one step:
        // a hand read a moment ago may have given way to the next
        await page.evaluate(list => {
          const inp = document.getElementById('m-word'), m = /Hand (one|two|three|four)/.exec(document.getElementById('t-phase').textContent);
          if (!inp || !m) return;
          inp.value = list[['one', 'two', 'three', 'four'].indexOf(m[1])];
          inp.form.querySelector('button[type=submit]').click();
        }, [1, 2, 3, 4].map(n => words(n)));
      } else if (await visible(page.locator('.picks.eye button'))) {
        p.saw.eye = p.saw.eye || /Does any word not belong under .+\? Tap one, or tap Skip\./.test(await page.textContent('#t-moves'));
        if (opts.shots && !seen.has('eye' + hand)) { seen.add('eye' + hand); await shot(page, opts.shots + '-hand-' + hand + '-the-eye'); }
        const target = opts.eye ? opts.eye(hand) : null;
        const tile = target && page.locator('.picks.eye button:not([disabled])', { hasText: new RegExp('^' + target + '$') });
        if (tile && await visible(tile)) {
          if (opts.eyeByCard) {
            // the same mark made on the table itself: a tap on the word's card
            const card = page.locator('#t-ring .seat.markable', { has: page.locator('.w', { hasText: new RegExp('^' + target + '$') }) }).locator('.card');
            await card.click();
            p.saw.cardMark = (await tile.getAttribute('aria-pressed')) === 'true' && (await page.locator('#t-ring .seat.marked .w').textContent()) === target && (await card.getAttribute('aria-pressed')) === 'true';
          } else await tile.click();
          await page.locator('#t-moves .picks:not(.eye) button', { hasText: 'Seal it' }).click();
        } else {
          await page.locator('#t-moves button', { hasText: 'Skip' }).click();
        }
      } else if (await visible(page.locator('.picks.join button'))) {
        // the join (a bond table): one standing word, never one's own; by its tile or, with joinByCard, by its card on the table
        const said = await page.textContent('#t-moves');
        p.saw.joinAsk = p.saw.joinAsk || {};
        p.saw.joinAsk[hand] = (/Join your word, \S+, to one other word\./.exec(said) || /(Your word is out this hand|You wrote no word this hand)\. Choose one word still standing: it counts as a join\./.exec(said) || [''])[0];
        p.saw.joinNote = p.saw.joinNote || /Each join a word receives pays its writer 1 chip\. Two who join to each other are a pair: 2 more each\. The word joined most goes one level deeper\./.test(said);
        p.saw.joinOwn = p.saw.joinOwn !== false && (await page.locator('.picks.join button[disabled]').count()) <= 1 && !(await page.locator('#t-ring .seat.me.markable').count());
        const want = opts.join ? opts.join(hand) : null;
        const tile = want ? page.locator('.picks.join button:not([disabled])', { hasText: new RegExp('^' + want + '$') }) : page.locator('.picks.join button:not([disabled])').first();
        if (!(await visible(tile))) { await page.locator('.picks.join button:not([disabled])').first().click(); }
        else if (opts.joinByCard) {
          const word = await tile.textContent();
          await page.locator('#t-ring .seat.markable', { has: page.locator('.w', { hasText: new RegExp('^' + word + '$') }) }).locator('.card').click();
          p.saw.cardJoin = (await tile.getAttribute('aria-pressed')) === 'true' && (await page.locator('#t-ring .seat.marked .w').textContent()) === word;
        } else await tile.click();
        await page.locator('#t-moves .picks:not(.join) button', { hasText: 'Seal it' }).click();
      } else if (await visible(page.locator('#m-line'))) {
        p.saw.turn = p.saw.turn || /Write a short sentence that brings all these words together\./.test(await page.textContent('#t-moves'));
        p.stakeMax = p.stakeMax || {};
        if (!(hand in p.stakeMax)) p.stakeMax[hand] = Number(await page.getAttribute('#m-stake', 'max'));
        // with lineFromPoem, the sentence picks up the first word of the poem so far, as the thread asks
        const picked = opts.lineFromPoem ? await page.evaluate(() => {
          const low = x => x.toLowerCase();
          const held = [document.getElementById('t-zero').textContent].concat(Array.from(document.querySelectorAll('#t-moves .ringwords span')).map(x => x.textContent)).map(low);
          return Array.from(document.querySelectorAll('#t-moves .sofar-line')).flatMap(x => x.textContent.split(' ')).filter(w => w !== 'with').find(w => !held.includes(low(w)) && !held.includes(low(w) + 's') && !held.includes(low(w).replace(/s$/, ''))) || '';
        }) : '';
        if (opts.lineFromPoem) p.saw.picked = picked;
        await page.fill('#m-line', picked ? 'A ' + picked + ' for the long night.' : opts.line ? opts.line(hand) : 'Everything here keeps someone company.');
        await page.locator('#m-stake').evaluate((el, v) => { el.value = String(Math.min(Number(el.max), v)); el.dispatchEvent(new Event('input')); }, opts.stake || 2);
        await page.locator('#t-moves form button[type=submit]').click();
      } else if (await visible(page.locator('.slip:not([disabled])'))) {
        p.saw.vote = p.saw.vote || /Vote for the sentence that brings the words together best\. Not your own\./.test(await page.textContent('#t-moves'));
        // at the vote: every sentence unsigned, no stake shown, in the order of the seals
        const slips = await page.evaluate(() => ({ lines: Array.from(document.querySelectorAll('#t-moves .slip .l')).map(x => x.textContent),
          by: Array.from(document.querySelectorAll('#t-moves .slip .by')).map(x => x.textContent), text: document.getElementById('t-moves').innerText }));
        p.saw.voteOrder = p.saw.voteOrder || {};
        if (!p.saw.voteOrder[hand]) p.saw.voteOrder[hand] = slips.lines;
        p.saw.unsigned = p.saw.unsigned !== false && slips.by.every(b => b === 'your sentence') && !/staked/.test(slips.text) && /Unsigned: names and stakes are shown once every vote is in\./.test(slips.text);
        await page.locator('.slip:not([disabled])').nth(opts.voteIndex || 0).click().catch(() => page.locator('.slip:not([disabled])').first().click());
        await page.getByRole('button', { name: 'Seal vote', exact: true }).click();
      } else if (await visible(page.locator('.picks button:not(.quiet)'))) {
        await page.locator('.picks button:not(.quiet)').first().click();
      } else if (await visible(page.getByRole('button', { name: 'The poem' }))) {
        if (opts.shots) await shot(page, opts.shots + '-last-voice');
        await page.getByRole('button', { name: 'The poem' }).click();
      }
    } catch (e) { /* the panel moved under us: look again */ }
    await page.waitForTimeout(250);
  }
  throw new Error('timed out at: ' + (await page.locator('#t-phase').textContent().catch(() => '?')) + ' / ' + (await page.locator('#t-moves').textContent().catch(() => '?')) + ' / ' + (await page.locator('#t-error').textContent().catch(() => '')));
}

// ---- checks -----------------------------------------------------------------------------
const results = [];
function check(name, ok, detail) { results.push({ name, ok: !!ok, detail }); console.log((ok ? '  ok   ' : '  FAIL ') + name + (detail && !ok ? ' — ' + detail : '')); }

// The table now playing under this code: its entries from its own open on (a code may come round again).
async function tableIn(beach, code) {
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr).filter(e => Z.codeKey(e.code) === Z.codeKey(code));
  const from = all.map(e => e.kind).lastIndexOf('open');
  return Z.derive(from > 0 ? all.slice(from) : all, code);
}
function floorOf(b) { let f = 0, n = b; while (n && typeof n === 'object' && n._ !== undefined) { f++; n = n._; } return f; }

// What this game shows, second version (spine:zero 4.91), checked wherever it is drawn.
const HINT = 'Tap a name to light only their votes.';
async function webChecks(label, page, where, g) {
  const size = await page.evaluate(w => {
    const s = document.querySelector(w + ' svg.web').getBoundingClientRect(), box = document.querySelector(w + ' .look-shows').getBoundingClientRect();
    const name = document.querySelector(w + ' svg.web .wn text').getBoundingClientRect();
    return { w: Math.round(s.width), h: Math.round(s.height), sheet: Math.round(box.width), name: Math.round(name.height) };
  }, where);
  check(label + ': the web is the full width of the sheet and about as tall as it is wide, its names larger', Math.abs(size.w - size.sheet) <= 2 && size.h / size.w > 0.9 && size.h / size.w < 1.1 && size.name >= 12, JSON.stringify(size));
  const pairs = new Set(g.votes.map(v => v.from + '>' + v.to)).size;
  // the player with the most arrows, so the lighting is seen to choose
  const who = g.people.slice().sort((a, b) => g.votes.filter(v => v.from === b || v.to === b).length - g.votes.filter(v => v.from === a || v.to === a).length)[0];
  const gave = new Set(g.votes.filter(v => v.from === who).map(v => v.to)), got = new Set(g.votes.filter(v => v.to === who).map(v => v.from));
  const node = page.locator(where + ` svg.web .wn[data-who="${who}"]`);
  await node.click();
  const lit = await page.evaluate(w => {
    const s = document.querySelector(w + ' svg.web'), n = c => s.querySelectorAll('path.edge.' + c).length;
    return { lit: s.classList.contains('lit'), out: n('out'), in: n('in'), dim: n('dim'), line: document.querySelector(w + ' .web-line').textContent, on: (s.querySelector('.wn.on') || {}).textContent };
  }, where);
  check(label + ': tapping a name (' + who + ') lights only the arrows to and from that player', lit.lit && lit.on === who && lit.out === gave.size && lit.in === got.size && lit.dim === pairs - gave.size - got.size, JSON.stringify(lit).slice(0, 160));
  check(label + ': with a line saying whom they voted for and who voted for them', (gave.size ? lit.line.startsWith(who + ' voted for ') : lit.line.startsWith(who + ' gave no vote.')) &&
    [...gave].every(n => lit.line.split('. ')[0].includes(n)) && (got.size ? [...got].every(n => lit.line.split('. ').slice(1).join('. ').includes(n)) && lit.line.endsWith(' voted for ' + who + '.') : lit.line.endsWith('Nobody voted for ' + who + '.')), lit.line);
  await node.click();
  check(label + ': and tapping it again puts every arrow back', !(await page.locator(where + ' svg.web.lit').count()) && (await page.textContent(where + ' .web-line')) === HINT);
}
// The words a game put into the tree, each once (case and singular form ignored, as the law has it).
function keptWords(g) {
  const kept = [];
  g.rounds.forEach(r => r.words.forEach(w => { if (w.kept && !kept.some(k => Z.same(k, w.word))) kept.push(w.word); }));
  return kept;
}
// What this game shows as rows that open (the expansion boxes), checked wherever it is drawn:
// every reading keeps its heading and one plain line in view, and the rows with more beneath open on a tap.
async function readingChecks(label, page, where, g) {
  const R = L.readings(g), K = L.takes(g, R);
  const n1 = x => String(Math.round(x * 10) / 10);
  const state = () => page.evaluate(w => Array.from(document.querySelectorAll(w + ' .look-shows > .look-sec')).map(s => ({
    key: s.dataset.reading, box: s.tagName === 'DETAILS', open: !!s.open, take: s.querySelector('.look-take').textContent,
    seen: s.querySelector('.look-take').checkVisibility(), more: s.querySelector('.look-more') && s.querySelector('.look-more').checkVisibility() ? s.querySelector('.look-more').getBoundingClientRect().height : 0 })), where);
  let rows = await state();
  check(label + ': every reading shows its heading and one plain line, folded or not', JSON.stringify(rows.map(r => [r.key, r.take])) === JSON.stringify(Object.keys(K).map(k => [k, K[k].text])) && rows.every(r => r.seen),
    rows.filter(r => !K[r.key] || r.take !== K[r.key].text).map(r => r.key + ': ' + r.take).join(' / ').slice(0, 200));
  check(label + ': the readings with more beneath are boxes that open; the web stands open, the rest folded', rows.every(r => K[r.key] && r.box === K[r.key].more && r.open === (r.box && r.key === 'votes') && (r.open ? r.more > 0 : r.more === 0)),
    rows.map(r => r.key + (r.box ? (r.open ? ':open' : ':shut') : ':plain')).join(' '));
  const shut = rows.find(r => r.box && r.key !== 'votes');
  if (shut) {
    const sum = page.locator(`${where} .look-sec[data-reading="${shut.key}"] > summary`), more = page.locator(`${where} .look-sec[data-reading="${shut.key}"] .look-more`);
    await sum.click();
    const opened = await more.isVisible();
    await sum.click();
    check(label + ': tapping a folded row (' + shut.key + ') opens it, and tapping again folds it', opened && !(await more.isVisible()));
  }
  const all = page.locator(where + ' .shows-all');
  const before = await all.textContent();
  await all.click();
  rows = await state();
  check(label + ': Open all opens every box at once, and then offers Close all', before === 'Open all' && rows.filter(r => r.box).every(r => r.open && r.more > 0) && (await all.textContent()) === 'Close all');
  await watchWords({ page });       // everything open: read for the words that must never appear
  const type = await typeAt(page);
  check(label + ': with everything open the words are large and dark enough to read (none under 12px; quiet text at 4.5 to 1 or better)', typeOk(type), typeSay(type));
  const sec = async k => (await page.textContent(where + ` .look-sec[data-reading="${k}"]`)) || '';
  const items = k => page.locator(where + ` .look-sec[data-reading="${k}"] .look-more li`).allTextContents();
  const cells = k => page.locator(where + ` .look-sec[data-reading="${k}"] tbody tr`).evaluateAll(trs => trs.map(r => Array.from(r.children).map(c => c.textContent)));
  // words new to the tree
  const fresh = await page.locator(where + ' .look-list.fresh .lw').allTextContents();
  check(label + ': words new to the tree: the words nobody had played anywhere in it before the game', g.fresh.length ? JSON.stringify(fresh) === JSON.stringify(g.fresh.map(x => x.word)) && K.fresh.text.startsWith(g.fresh.length === keptWords(g).length ? 'All ' + g.fresh.length + ' words' : g.fresh.length + ' of the ' + keptWords(g).length + ' words')
    : /had been played in it before|put no word/.test(await sec('fresh')), 'page: ' + fresh.join(', ') + ' | record: ' + g.fresh.map(x => x.word).join(', ') + ' | ' + K.fresh.text + ' | kept ' + keptWords(g).length);
  // who listens to whom
  const ls = await sec('listens');
  check(label + ': who listens to whom: the pairs who voted for each other, and anyone with no votes', R.listens.pairs.every(p => ls.includes(p.join(' and '))) &&
    (R.listens.pairs.length < 2 || JSON.stringify(await items('listens')) === JSON.stringify(R.listens.pairs.map(p => p.join(' and ')))) &&
    (R.listens.pairs.length || /No two players voted for each other/.test(ls)) && (R.listens.unvoted.length ? R.listens.unvoted.every(n => ls.includes(n)) && /Nobody voted for/.test(ls) : /Everyone received a vote/.test(ls)), ls.slice(19, 160));
  // bold or careful, as a small table
  const bold = await cells('bold');
  check(label + ': bold or careful: each player\'s stakes beside the votes their sentences drew, in a small table', JSON.stringify(bold) === JSON.stringify(R.bold.map(b => [b.name, b.stakes.join(', '), b.votes.join(', '), b.won ? b.won + ' of ' + b.stakes.length : 'none'])), JSON.stringify(bold.slice(0, 2)));
  // the table's eye
  const eye = await sec('eye');
  const places = new Set(R.eye.marked.map(m => m.ri)).size;      // a row for each hand's place
  check(label + ': the table\'s eye: whose words were marked, and who marked most', !R.eye.hands ? /before the table’s eye/.test(eye)
    : !R.eye.marked.length ? /Nobody marked a word/.test(eye)
      : (await items('eye')).length === places && R.eye.most.every(n => eye.includes(n)) && /marked most/.test(eye) && R.eye.marked.every(m => eye.includes(m.word + ' (' + m.name + ', ' + m.n + (m.n === 1 ? ' mark' : ' marks'))), eye.slice(16, 200));
  // short wins, each player's average as a bar
  const bars = await page.locator(where + ' .look-bars li').evaluateAll(lis => lis.map(li => [li.querySelector('.bn').textContent, li.querySelector('.bv').textContent, li.querySelector('.bar i').getBoundingClientRect().width]));
  const widest = Math.max(...bars.map(b => b[2]), 0);
  check(label + ': short wins: the winning sentences\' length beside the rest, and each player\'s average as a bar, shortest first', K.short.text.includes(n1(R.short.won)) && (!R.short.restN || K.short.text.includes('the rest, ' + n1(R.short.rest) + '.')) &&
    JSON.stringify(bars.map(b => b.slice(0, 2))) === JSON.stringify(R.short.each.map(e => [e.name, n1(e.avg)])) && bars.every((b, k) => !k || b[2] >= bars[k - 1][2] - 1) && (!bars.length || widest > 40), K.short.text);
  // words that travelled
  const tr = await items('travelled');
  check(label + ': words that travelled: from one hand back in a later one', R.travelled.length ? tr.length === R.travelled.length && R.travelled.every((x, k) => tr[k].startsWith(x.word + ' (')) : /No word from one hand came back/.test(await sec('travelled')), tr.slice(0, 2).join(' / ') || 'none');
  // the thread: who picked up which word
  if (g.threaded) {
    const want = [];
    g.rounds.forEach(r => r.lines.forEach(l => { if (l.thread) want.push(l.thread); }));
    const got = await page.locator(where + ' .look-list.threads .lw').allTextContents();
    check(label + ': the thread: every word a sentence picked up from the poem before it', want.length ? JSON.stringify(got) === JSON.stringify(want) : /No sentence picked up a word/.test(await sec('thread')), got.slice(0, 5).join(', ') || 'none');
  }
  // where the trail went
  const stops = await page.locator(where + ' .look-sec[data-reading="trail"] svg.trail-map circle.tm-stop').count();
  const words = await page.locator(where + ' .look-sec[data-reading="trail"] svg.trail-map text').allTextContents();
  check(label + ': where the trail went: the centre words drawn as a path', R.trail.length < 2 ? /The game stayed at/.test(await sec('trail'))
    : stops === R.trail.length && JSON.stringify(words) === JSON.stringify(R.trail.map(x => x.word)) && (await page.locator(where + ' .trail-path').count()) === 1, words.join(' → '));
  await all.click();
  rows = await state();
  check(label + ': Close all folds them again', rows.every(r => !r.open) && (await all.textContent()) === 'Open all');
  if (rows.some(r => r.key === 'votes' && r.box)) await page.locator(where + ' .look-sec[data-reading="votes"] > summary').click();   // as it was found
}

// How the words on the screen now showing can be read (asked for by Matthew, 10 November 2026:
// darker and larger on a phone): the smallest text, and the faintest against the paper. Text in a
// disabled button, or on a seat out of the hand, is dimmed on purpose and counted apart.
async function typeAt(page) {
  return page.evaluate(() => {
    const on = ['lobby', 'invited', 'waiting', 'table', 'end', 'trailview', 'look'].find(id => !document.getElementById(id).hidden);
    if (!on) return null;
    const lin = c => { c /= 255; return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); };
    const lum = c => 0.2126 * lin(c[0]) + 0.7152 * lin(c[1]) + 0.0722 * lin(c[2]);
    const PAPER = [250, 245, 234];
    let small = { px: 99, text: '' }, faint = { ratio: 99, text: '' }, dim = { ratio: 99, text: '' };
    [document.getElementById(on), document.getElementById('foot'), document.querySelector('footer.foot')].forEach(root => {
      const walk = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      for (let n = walk.nextNode(); n; n = walk.nextNode()) {
        const text = n.nodeValue.trim(), el = n.parentElement;
        if (!text || !el.getClientRects().length || !el.checkVisibility() || el.closest('.visually-hidden, .inked')) continue;   // folded or hidden: not on the screen
        const cs = getComputedStyle(el), svg = el.closest('svg');
        if (cs.visibility === 'hidden') continue;
        let px = parseFloat(cs.fontSize);
        if (svg && svg.viewBox.baseVal.width) px *= svg.getBoundingClientRect().width / svg.viewBox.baseVal.width;
        if (px < small.px) small = { px: Math.round(px * 10) / 10, text: text.slice(0, 40) };
        const m = ((svg ? cs.fill : cs.color).match(/[\d.]+/g) || []).map(Number);
        let a = m.length > 3 ? m[3] : 1;
        for (let e = el; e && e !== document.body; e = e.parentElement) a *= parseFloat(getComputedStyle(e).opacity);
        const mix = m.slice(0, 3).map((c, k) => c * a + PAPER[k] * (1 - a));
        const l1 = lum(PAPER), l2 = lum(mix), ratio = Math.round(100 * (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05)) / 100;
        if (el.closest('button:disabled, .seat.out')) { if (ratio < dim.ratio) dim = { ratio, text: text.slice(0, 40) }; }
        else if (ratio < faint.ratio) faint = { ratio, text: text.slice(0, 40) };
      }
    });
    const body = getComputedStyle(document.body);
    return { screen: on, body: parseFloat(body.fontSize), weight: body.fontWeight, small, faint, dim };
  }).catch(() => null);
}
const typeOk = t => !!t && t.small.px >= 12 && t.faint.ratio >= 4.5 && t.dim.ratio >= 2.5;
const typeSay = t => t ? `smallest ${t.small.px}px "${t.small.text}", faintest ${t.faint.ratio} "${t.faint.text}", dimmed ${t.dim.ratio} "${t.dim.text}"` : 'no screen';

async function endChecks(label, beach, page, people) {
  const code = (await page.evaluate(() => JSON.parse(localStorage.getItem('zero.table') || '{}').code));
  const t = await tableIn(beach, code);
  await watchWords({ page });
  check(label + ': no screen said ring, holds or line', !seenBanned.length, seenBanned.slice(0, 3).join(' / '));
  check(label + ': four hands played to the end', t.over && t.hands.length === 4, `hands ${t.hands.length}, phase ${t.phase}`);
  const kept = await page.evaluate(() => JSON.parse(localStorage.getItem('zero.table') || '{}'));
  hostSeats.push(seatOf(t, t.open.host));
  check(label + ': the seats were drawn at the deal, each person in a seat of their own, and this phone plays in the seat the deal gave its name', people.every(n => seatOf(t, n) >= 1 && seatOf(t, n) <= 9) &&
    new Set(people.map(n => seatOf(t, n))).size === people.length && kept.seat === seatOf(t, kept.name) && people.includes(kept.name), JSON.stringify({ kept: kept.seat, roster: t.roster }));
  const chips = Object.values(t.chips).reduce((a, b) => a + b, 0), seats = Object.keys(t.roster).length;
  const book = Z.chipsBook(t), paid = Object.values(book).reduce((a, b) => a + b.words, 0), threads = Object.values(book).reduce((a, b) => a + b.thread, 0);
  check(label + ': chips add up: 10 a seat, the word chips the bank paid, and its chips for the thread (' + (10 * seats + paid + threads) + ')', chips === 10 * seats + paid + threads && paid > 0 &&
    Object.values(book).every(b => b.total === 10 + b.words + b.sentences), 'total ' + chips + ', words ' + paid + ', thread ' + threads);
  check(label + ': the thread is paid only from hand two on, 1 chip a sentence, only where the sentence carries a word of the poem before it', t.open.thread && !Object.keys(t.hands[0].thread).length &&
    t.hands.every(h => Object.keys(h.thread).every(k => h.lines[k] && Z.picksUp(h.lines[k].line, Z.threadWords(t, h)) === h.thread[k])), JSON.stringify(t.hands.map(h => h.thread)));
  check(label + ': only words still standing after the flop and the eye were paid, each 1 or 2, and the chosen word 2 more', t.hands.every(h =>
    Object.keys(h.wordChips).every(s => h.ring.includes(Number(s)) && [1, 2].includes(h.wordChips[s])) && (!h.ring.length || h.noRing || h.banked) &&
    (h.pick ? h.chosenChips === 2 : h.chosenChips === 0)));
  const rows = await page.locator('#e-poem .book tbody tr').evaluateAll(trs => trs.map(r => Array.from(r.children).map(c => c.textContent)));
  const want = Object.keys(t.roster).map(Number).sort((a, b) => a - b).map(s => [Z.nameOf(t, s), String(book[s].words), book[s].sentences < 0 ? '−' + (-book[s].sentences) : String(book[s].sentences), String(book[s].total)]);
  check(label + ': the end card lists each player\'s chips from words beside their chips from sentences, a line each, under words, sentences and chips', JSON.stringify(rows) === JSON.stringify(want) &&
    JSON.stringify(await page.locator('#e-poem .book thead th').allTextContents()) === JSON.stringify(['', 'words', 'sentences', 'chips']), JSON.stringify(rows.slice(0, 2)));
  if (process.env.DEBUG) console.log('   hands', JSON.stringify(t.hands.map(h => ({ zero: h.zero, words: h.words, out: h.out, eyeOut: h.eyeOut, chips: h.wordChips, lines: Object.keys(h.lines).map(k => k + ':' + h.lines[k].stake), winners: h.winners, noRing: h.noRing, thread: h.thread }))), JSON.stringify(t.roster));
  const titles = await page.locator('#e-poem .titles li').evaluateAll(lis => lis.map(li => Array.from(li.children).map(c => c.textContent)));
  const wantTitles = Z.titles(t).map(x => [x.title, x.names.length <= 1 ? x.names.join('') : x.names.slice(0, -1).join(', ') + ' and ' + x.names[x.names.length - 1], x.note]);
  check(label + ': the end card carries the titles earned (of Boldest, Most original, Kept the thread), each from the record; a title nobody stands out for is left out', JSON.stringify(titles) === JSON.stringify(wantTitles) && wantTitles.length >= 1 &&
    wantTitles.every(x => ['Boldest', 'Most original', 'Kept the thread'].includes(x[0])), JSON.stringify(titles));
  const marked = await page.locator('#e-poem .pline em.thread').allTextContents();
  check(label + ': in the poem, a winning sentence\'s word picked up from the poem before it is marked', JSON.stringify(marked) === JSON.stringify(Z.poem(t).flatMap(pl => pl.lines.map(l => l.thread).filter(Boolean))), marked.join(', ') || 'none');
  await page.waitForSelector('#e-shows .look-shows');
  const place = await page.evaluate(() => {
    const poem = document.getElementById('e-poem').getBoundingClientRect(), sh = document.getElementById('e-shows').getBoundingClientRect(), btn = document.querySelector('#end .three').getBoundingClientRect();
    const box = document.querySelector('#e-shows .look-shows');
    return { below: sh.top >= poem.bottom - 1, above: sh.bottom <= btn.top + 1, open: !box.hidden && document.querySelector('#e-shows .look-open').getAttribute('aria-expanded') === 'true',
      heads: Array.from(document.querySelectorAll('#e-shows .look-h')).map(h => h.textContent) };
  });
  check(label + ': at the end, What this game shows sits beneath the poem card and above its buttons, open by default', place.below && place.above && place.open, JSON.stringify(place));
  const HEADS = ['Who voted for whom', 'Where two players thought the same', 'Words new to the tree', 'Words the table sent out', 'Chips from words and from sentences',
    'People or computer', 'Who listens to whom', 'Bold or careful', 'The table’s eye', 'Short wins', 'Words that travelled', 'The thread', 'Where the trail went'];
  check(label + ': with every reading of 4.91 in order: the web, the words alike, words new to the tree, sent out, chips, and the seven new ones', JSON.stringify(place.heads) === JSON.stringify(HEADS), place.heads.join(' | '));
  const g = L.tableGame(t);
  const pairs = new Set(g.votes.map(v => v.from + '>' + v.to)).size;
  check(label + ': the web draws every voter\'s choice, and the words alike and sent out match the record', (await page.locator('#e-shows svg.web path.edge').count()) === pairs &&
    (g.same.length ? (await page.locator('#e-shows .look-list.same li').count()) === g.same.length : /Nobody thought the same/.test(await page.textContent('#e-shows'))) &&
    (g.sentOut.length ? (await page.locator('#e-shows .look-list.sent li').count()) === g.sentOut.length : /The table sent no word out/.test(await page.textContent('#e-shows'))), pairs + ' pairs, ' + g.same.length + ' alike, ' + g.sentOut.length + ' sent out');
  const chipRows = await page.locator('#e-shows .look-table.chips tbody tr').evaluateAll(trs => trs.map(r => Array.from(r.children).map(c => c.textContent)));
  check(label + ': and each player\'s chips there, in a small table, match the book', JSON.stringify(chipRows) === JSON.stringify(g.book.map(b => [b.name, String(b.words), b.sentences < 0 ? '−' + (-b.sentences) : String(b.sentences), String(b.total)])), JSON.stringify(chipRows.slice(0, 2)));
  await webChecks(label, page, '#e-shows', g);
  // words new to the tree: the page reads the tree and the room once, then fills it in
  await page.waitForFunction(() => { const s = document.querySelector('#e-shows .look-sec[data-reading="fresh"]'); return s && !/Reading the tree/.test(s.textContent); }, null, { timeout: 30000 });
  const everything = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr);
  const full = (await L.games(beach.blocks.zero, everything)).find(x => x.kind === 'table' && Z.codeKey(x.code) === Z.codeKey(t.code));
  await readingChecks(label, page, '#e-shows', full);
  const foot = await footAt(page);
  check(label + ': the end card has the foot: who is at this phone, Back to the lobby, the credits (no Close the game, the game is over)', foot && foot.screen === 'end' && foot.ok, foot && foot.why);
  const tree = beach.blocks.zero;
  const voiced = t.hands.filter(h => h.winners.length);
  const allVoiced = voiced.every(h => { const n = Z.nodeAt(tree, h.place); return n && Z.readPlace(n).voice && Z.textOf(n) === Z.placeAfter(h, s => Z.nameOf(t, s))._; });
  check(label + ': every played place carries its voice in the tree', voiced.length && allVoiced, voiced.map(h => h.place).join(','));
  // A picked seat is the next hand's place, so it carries that place's voice now.
  const seatsOk = voiced.every(h => h.ring.every(s => s === h.pick ? Z.readPlace(Z.nodeAt(tree, h.place + s)).word === h.words[s] : Z.textOf(Z.nodeAt(tree, h.place + s)) === h.words[s] + ' · ' + Z.nameOf(t, s)) &&
    Object.keys(h.out).every(s => Z.nodeAt(tree, h.place + s) == null));
  check(label + ': surviving words sit in their seats, knocked-out seats stay empty', seatsOk);
  check(label + ': the trail goes one level deeper each hand', t.hands.every((h, i) => !i || h.place.length === t.hands[i - 1].place.length + (t.hands[i - 1].noRing ? 0 : 1)));
  const poemLines = await page.locator('#e-poem .pline').count();
  check(label + ': the poem card shows the winning lines', poemLines === voiced.reduce((a, h) => a + h.winners.length, 0), poemLines + ' lines');
  // everyone who sat: the chips list at the foot (a table with word chips), else the line of names
  const sat = (await page.locator('#e-poem .book').count()) ? (await page.locator('#e-poem .book .bn').allTextContents()).join(' · ') : await page.locator('#e-poem .sat').textContent();
  check(label + ': everyone who sat is at the foot of the card', people.every(n => sat.includes(n)), sat);
  check(label + ': the table closed after the game', t.closed);
  const mine = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).filter(e => Z.codeKey(e.code) === Z.codeKey(code));
  const twice = {};
  mine.forEach(e => {
    if (e.kind === 'deal' || e.kind === 'pick' || e.kind === 'close') twice[e.kind + e.hand] = (twice[e.kind + e.hand] || 0) + 1;
    if (e.kind === 'seal' || e.kind === 'show') Object.keys(e.data).filter(k => /\d/.test(k)).forEach(k => { const x = e.kind + e.hand + e.data._ + k; twice[x] = (twice[x] || 0) + 1; });
  });
  const dup = Object.keys(twice).filter(k => twice[k] > 1);
  check(label + ': no move, deal or pick was written twice', !dup.length, dup.join(','));
  check(label + ': every entry carries the beach\'s own arrival stamp', mine.every(e => /^\d{4}-\d\d-\d\dT/.test(e.stamp)));
  // no entry carries a time of the page's own at 3 that differs from the beach's: the beach stamped them
  return t;
}

async function keepAndNote(label, page, beach) {
  const dl = page.waitForEvent('download', { timeout: 15000 });
  await page.click('#e-keep');
  const d = await dl;
  check(label + ': Keep the card downloads a picture', /^zero-.*\.png$/.test(d.suggestedFilename()), d.suggestedFilename());
  await page.fill('#note-text', 'A good table.');
  await page.click('#note-go');
  await page.waitForFunction(() => document.querySelector('#e-notes').textContent.includes('A good table.'), null, { timeout: 15000 });
  check(label + ': a word about the game is left and shown', true);
  const href = await page.getAttribute('#e-trail', 'href');
  const v = await page.context().newPage();
  await v.goto(href);
  await v.waitForSelector('#v-poem .pline', { timeout: 15000 });
  check(label + ': the trail link reads the trail from the tree', (await v.locator('#v-poem .pline').count()) >= 1, href);
  await v.close();
}

// ---- the tables --------------------------------------------------------------------------
// The host opens a table: through the door, a place, Open the table, the waiting room.
async function hostOpens(p, name, place, first, kind) {
  const { page } = p;
  await page.click('#door-host');
  await signUp(page, name);
  await page.waitForSelector('#places button');
  if (place !== 'A new first word' && !(await visible(page.locator('#places button', { hasText: place }))) && await page.locator('#places-more').isVisible()) await page.click('#places-more');
  await page.locator('#places button', { hasText: place }).click();
  if (first) await page.fill('#first-word', first);
  await page.click('#kind-' + (kind || 'line'));      // the join game is the one already chosen: the other game is asked for
  await page.click('#open-go');
  await page.waitForSelector('#waiting:not([hidden])');
  return { code: await page.textContent('#w-code'), link: await page.inputValue('#w-link') };
}
async function addKey(page, key) {
  await page.fill('#w-key', key);
  await page.click('#w-key-go');
}
// Someone opens the invite link on a phone with no name yet: the door opens by
// itself, and once they are named they are seated, with no code typed.
async function arrives(browser, link, name) {
  const p = await phone(browser, link);
  p.door = await signUp(p.page, name, true);
  await p.page.waitForSelector('#waiting:not([hidden]), #table:not([hidden])');
  return p;
}
async function atTable(page) {
  return (await page.locator('#w-roster li').allTextContents()).map(s => s.replace(/\s+/g, ' ').trim());
}

// In one step of every hand: did the computer players' seal reach the beach before any person's?
async function computersFirstAt(beach, code, step) {
  const t = await tableIn(beach, code);
  return t.hands.every(h => {
    const st = h.steps[step];
    if (!st) return true;
    const comp = Object.keys(st.seals).filter(s => Z.isComputer(t, Number(s))).map(s => st.seals[s].addr).sort();
    const people = Object.keys(st.seals).filter(s => !Z.isComputer(t, Number(s))).map(s => st.seals[s].addr).sort();
    return !comp.length || !people.length || Z.byAddr({ addr: comp[comp.length - 1] }, { addr: people[0] }) < 0;
  });
}
async function computersFirst(beach, code) {
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr).filter(e => Z.codeKey(e.code) === Z.codeKey(code));
  const t = await Z.derive(all, code);
  const host = t.open.host;
  let ok = true;
  t.hands.forEach(h => ['word', 'line', 'vote'].forEach(step => {
    const st = h.steps[step];
    if (!st) return;
    const comp = Object.keys(st.seals).filter(s => Z.isComputer(t, Number(s))).map(s => st.seals[s].addr);
    const people = Object.keys(st.seals).filter(s => !Z.isComputer(t, Number(s))).map(s => st.seals[s].addr);
    if (comp.length && people.length && Z.byAddr({ addr: comp.sort()[comp.length - 1] }, { addr: people.sort()[0] }) > 0) ok = false;
  }));
  return ok;
}

async function tableA(browser, base, beach) {
  console.log('A. one host with eight computer seats');
  const host = await phone(browser, base, true);
  const { page } = host;
  await shot(page, 'a-lobby');
  check('A: the lobby has no computer-player count now (4.25)', (await page.locator('#cp-count').count()) === 0);
  check('A: the lobby says how it plays', /Write a word nobody else will think of/.test(await page.textContent('#lobby')));
  await page.click('#door-host');
  check('A: before a name, the lobby offers the door: I’m new · I’ve been here', /I’m new · I’ve been here/.test(await page.textContent('#f-who')));
  const door = await signUp(page, 'Matthew');
  check('A: the door offers three words, and a card showing the name and the words', door.words.length === 3 && door.card.includes('Matthew') && door.words.every(w => door.card.includes(w)), JSON.stringify(door));
  check('A: the name is a real name on the beach (passport:Matthew)', !!beach.blocks['passport:Matthew']);
  await page.waitForSelector('#places button');
  const rows = await page.locator('#places button').allTextContents();
  check('A: the lobby offers a new first word and the open words', rows[0] === 'A new first word' && rows.some(r => r.includes('beneath torch')) && !rows.some(r => /candle|vigil|Light/.test(r)), rows.join(' | '));
  await shot(page, 'a-lobby-host');
  await page.locator('#places button', { hasText: 'beneath torch' }).click();
  await page.click('#kind-line');
  await page.click('#open-go');
  await page.waitForSelector('#waiting:not([hidden])');
  const code = await page.textContent('#w-code'), link = await page.inputValue('#w-link');
  check('A: a table of the other game, a sentence every hand, says nothing about joining in its waiting room', await page.locator('#w-kind').isHidden());
  check('A: the waiting room shows the code large, a word and a number', /^[A-Z]+ [1-9]$/.test(code), code);
  check('A: the invite link is zero.html?table=<code>', new URL(link).pathname.endsWith('/zero.html') && new URL(link).searchParams.get('table') === code.replace(' ', ''), link);
  check('A: the page\'s own address is the invite link, so a reload comes back', page.url() === link, page.url());
  await page.click('#w-copy');
  const copied = await page.evaluate(() => navigator.clipboard.readText()).catch(() => '');
  check('A: Copy the link copies it', copied === link, copied);
  check('A: the share button shows only where the phone can share', (await page.locator('#w-share').isHidden()) === !(await page.evaluate(() => !!navigator.share)));
  check('A: At the table lists the host, marked', (await atTable(page)).join('|') === 'Matthewhost', (await atTable(page)).join('|'));
  check('A: alone and without a key, Deal waits (three people, or a key)', await page.locator('#deal-go').isDisabled() && /three people or more/.test(await page.textContent('#w-say')));
  await shot(page, 'a-waiting-nokey');
  await addKey(page, 'sk-ant-test');
  check('A: with a key, the empty seats say the computer fills them', /^8 seats empty · computer fills them$/.test(await page.textContent('#w-empty')), await page.textContent('#w-empty'));
  check('A: and the host is told to keep the page open', /Keep this page open while you play. The computer players live on your phone./.test(await page.textContent('#w-keep')));
  check('A: the key stays in this browser and never reaches the beach', !JSON.stringify(beach.blocks).includes('sk-ant-test'));
  await shot(page, 'a-waiting');
  const saysBefore = calls.say;
  await page.click('#deal-go');
  await page.waitForSelector('#table:not([hidden])');
  await play(host, h => ['flicker', 'spreadsheet', 'match', 'wick'][h - 1], { shots: SHOTS ? 'a' : '', voteIndex: 1 });
  await shot(page, 'a-end');
  const t = await endChecks('A', beach, page, ['Matthew']);
  check('A: the turn says "Write a short sentence that brings all these words together."', host.saw.turn);
  check('A: the vote says "Vote for the sentence that brings the words together best. Not your own."', host.saw.vote);
  const voteSeen = Object.keys(host.saw.voteOrder || {}).map(Number);
  check('A: at the vote every sentence is unsigned and no stake is shown, until every vote is in', host.saw.unsigned === true && voteSeen.length >= 3);
  check('A: and they stand in the order of their seals, which no seat can be read from', voteSeen.every(n => {
    const h = t.hands[n - 1], st = h.steps.line;
    const order = Object.keys(h.lines).map(Number).sort((a, b) => st.seals[a].hash < st.seals[b].hash ? -1 : st.seals[a].hash > st.seals[b].hash ? 1 : a - b);
    return JSON.stringify(host.saw.voteOrder[n]) === JSON.stringify(order.map(s => h.lines[s].line));
  }), JSON.stringify(host.saw.voteOrder[voteSeen[0]]));
  check('A: computer players are given the sentences unsigned and numbered, with no name or seat anywhere', !calls.signed && calls.voteOptions.length >= 8 && calls.voteOptions.every(n => n >= 1));
  const nm = s => Z.nameOf(t, s), me = seatOf(t, 'Matthew');
  const rowsOk = n => {
    const h = t.hands[n - 1], got = host.saw.results[n];
    const want = Object.keys(h.lines).map(Number).sort((a, b) => (h.tally[b] - h.tally[a]) || (a - b)).map(s => {
      const voters = Object.keys(h.votes).map(Number).filter(v => h.votes[v] === s).sort((a, b) => a - b);
      return { seat: s, l: h.lines[s].line, by: nm(s) + ' · staked ' + h.lines[s].stake + ' · ' + h.tally[s] + (h.tally[s] === 1 ? ' vote' : ' votes') + (h.thread[s] ? ' · +1 the thread' : ''),
        whys: voters.map(v => nm(v) + (h.whys[v] ? ': ' + h.whys[v] : ' voted for it.')).concat(h.thread[s] ? ['Picked up “' + h.thread[s] + '” from the poem so far: 1 chip from the bank.'] : []),
        box: voters.length > 0 || !!h.thread[s], open: (voters.length > 0 || !!h.thread[s]) && (h.winners.includes(s) || s === me), won: h.winners.includes(s) };
    });
    return JSON.stringify(got) === JSON.stringify(want);
  };
  const resSeen = Object.keys(host.saw.results || {}).map(Number);
  check('A: once every vote is in, each sentence is signed, with its stake, its votes, who voted for it and why; the winner\'s row stands open', resSeen.length >= 3 && resSeen.every(rowsOk),
    JSON.stringify((host.saw.results[resSeen.find(n => !rowsOk(n))] || []).slice(0, 2)).slice(0, 400));
  const said = resSeen.flatMap(n => host.saw.results[n].flatMap(r => r.whys));
  check('A: a computer player\'s reason is shown in the page\'s plain words (a sentence, the words; never the old jargon)', said.includes('Poet: this sentence keeps the words best') && said.some(x => /^Chef: it made the words belong, to a chef$/.test(x)), said.filter(x => /^Poet/.test(x))[0]);
  const soSeen = Object.keys(host.saw.sofar || {}).map(Number);
  check('A: from hand two, the turn shows the poem so far and says the thread earns 1 more chip; hand one has neither', soSeen.length >= 1 && !soSeen.includes(1) &&
    soSeen.every(n => host.saw.sofar[n].hint && JSON.stringify(host.saw.sofar[n].lines) === JSON.stringify(t.hands.slice(0, n - 1).flatMap(h => h.winners.map(w => h.lines[w].line)))), JSON.stringify(host.saw.sofar));
  check('A: the computer players are shown the poem so far too, and told of the thread', calls.sawPoem >= 8, String(calls.sawPoem));
  check('A: the thread was paid: some sentence after hand one picked up a word', t.hands.slice(1).some(h => Object.keys(h.thread).length > 0), JSON.stringify(t.hands.map(h => h.thread)));
  // the fault found live on 10 November 2026: computer players' sentences over the page's limit, and the table waiting for ever
  const lineOf = (h, name) => h.lines[seatOf(t, name)] ? h.lines[seatOf(t, name)].line : null;
  check('A: the computer players are told the page\'s limit; one that runs over is told by how much and asked again', calls.limitTold >= 8 && calls.tooLong >= 4 && calls.tooLongTold.length >= 2 && calls.tooLongTold.every(n => n > 160), JSON.stringify({ told: calls.limitTold, long: calls.tooLong, back: calls.tooLongTold.slice(0, 4) }));
  check('A: so the Engineer, told once, writes one that fits; and no hand waits: every computer player still in has its sentence', t.hands.every(h => h.ring.filter(s => Z.isComputer(t, s)).every(s => h.lines[s] && h.lines[s].line.length <= 160)) &&
    t.hands.every(h => !h.ring.includes(seatOf(t, 'Engineer')) || /, as a engineer sees it\.$/.test(lineOf(h, 'Engineer'))), JSON.stringify(t.hands.map(h => lineOf(h, 'Engineer'))));
  check('A: a sentence still too long on the third try is cut to fit at a clause, closed with a full stop', t.hands.every(h => { const l = lineOf(h, 'Sailor'); return !h.ring.includes(seatOf(t, 'Sailor')) || (l.length <= 160 && l.length > 80 && /as a sailor sees it, and then it goes on about .*[a-z]\.$/.test(l) && !/at length/.test(l)); }),
    JSON.stringify(t.hands.map(h => lineOf(h, 'Sailor'))));
  check('A: the table\'s eye asks "Does any word not belong under …? Tap one, or tap Skip."', host.saw.eye);
  const label = (h, s) => h.wordChips[s] === 2 ? '+2 · new' : h.wordChips[s] === 1 ? '+1' : '';
  const seen = Object.keys(host.earn || {}).map(Number);
  check('A: at the showdown every card shows its word chips: +1, or +2 · new, and nothing for a word out', seen.length >= 3 &&
    seen.every(n => { const h = t.hands[n - 1]; return Object.keys(t.roster).every(s => host.earn[n][Z.nameOf(t, Number(s))] === label(h, Number(s))); }), JSON.stringify(host.earn && host.earn[seen[0]]));
  const chosenSeen = Object.keys(host.chosen || {}).map(Number);
  check('A: the card of the word chosen as the next zero shows +2 · chosen', chosenSeen.length >= 1 &&
    chosenSeen.every(n => { const h = t.hands[n - 1]; return host.chosen[n][Z.nameOf(t, h.pick)] === '+2 · chosen'; }), JSON.stringify(host.chosen));
  const h1 = t.hands[0], first = JSON.parse(fs.readFileSync(new URL('./zero-fixtures.json', import.meta.url), 'utf8')).zero;
  check('A: hand one paid 2 exactly to the words never played anywhere in the tree as it stood (case and singular ignored)', h1.ring.every(s => h1.wordChips[s] === (Z.playedBefore(first, h1.words[s]) ? 1 : 2)) && h1.ring.some(s => h1.wordChips[s] === 1) && h1.ring.some(s => h1.wordChips[s] === 2), JSON.stringify(h1.ring.map(s => h1.words[s] + ':' + h1.wordChips[s])));
  const stakes = Object.keys(host.stakeMax || {}).map(Number);
  check('A: the turn lets a seat stake its word chips too', stakes.length >= 1 && stakes.every(n => host.stakeMax[n] === Z.stakeable(t.hands[n - 1], me)), JSON.stringify(host.stakeMax));
  const screens = ['seats', 'the flop', 'the eye', 'the turn', 'the showdown', 'the voice'];
  check('A: every game screen has the foot of 4.24: who is at this phone, Back to the lobby, Close the game, the credits', screens.every(x => host.footAt[x] === true), JSON.stringify(host.footAt));
  check('A: every game screen can be read on a phone: no text under 12px, and quiet text at 4.5 to 1 or better', screens.every(x => typeOk(host.typeAt[x])), screens.filter(x => !typeOk(host.typeAt[x])).map(x => x + ': ' + typeSay(host.typeAt[x])).join(' | '));
  check('A: round the table every word and name sits on one line, fitted to its card', host.saw.fits === true);
  check('A: sentences that cannot be chosen are never faded: they are still there to be read', host.saw.slip === 1, String(host.saw.slip));
  check('A: the turn says once what the labels on the cards mean: +1 for a word still standing, +2 if it is new to the tree', host.saw.chipsNote === true);
  const h2 = t.hands[1];
  check('A: the computer players sent out the word that did not belong (spreadsheet), by more than half the seats', h2.eyeOut[me] === true && h2.marked[me] > 4.5, JSON.stringify({ words: h2.words, marked: h2.marked }));
  check('A: and marked honestly otherwise: no other word was marked in any hand', t.hands.every(h => Object.keys(h.marked).every(k => h.words[k] === 'spreadsheet')));
  check('A: the host, sent out, wrote no sentence but still voted', !h2.lines[me] && h2.votes[me] != null);
  check('A: the seat sent out stays empty in the tree', Z.nodeAt(beach.blocks.zero, h2.place + me) == null);
  check('A: the computer players\' instructions never say ring, holds or line', !calls.badWords.length && calls.eye > 0, calls.badWords.slice(0, 3).join(','));
  check('A: computer players took all eight empty seats at the deal', Object.values(t.roster).filter(r => r.kind === 'computer').length === 8);
  const owed = t.hands.reduce((a, h) => a + h.active.filter(s => Z.isComputer(t, s)).length, 0);
  check('A: the computer seats moved through Claude with the browser headers, on claude-haiku-5-5', calls.word >= owed && calls.headersOk && calls.models.has('claude-haiku-5-5') && calls.models.size === 1, JSON.stringify({ ...calls, models: [...calls.models] }));
  check('A: the computers sealed before the host could write, every step', await computersFirst(beach, code));
  check('A: the key is still nowhere on the beach', !JSON.stringify(beach.blocks).includes('sk-ant-test'));
  // the pace changes of 1 December 2026: the flip, the clock, the computer players speaking
  for (const n of [1, 2]) await flipChecks('A', page, t, n);
  sayChecks('A', t, host, ['Matthew'], calls.say - saysBefore);
  const clocks = host.saw.clocks || [];
  check('A: a person\'s own move shows the time left, by the beach\'s clock: "You have 0:0n." (four seconds in this test; two minutes on the page)', clocks.some(c => c[0] === 'mine' && /^You have 0:0[1-4]\.$/.test(c[1])), JSON.stringify(clocks.slice(0, 6)));
  await keepAndNote('A', page, beach);
  await page.click('#f-back');
  check('A: from the end card, Back to the lobby goes straight there: the game is over, so nothing is asked', await page.locator('#lobby').isVisible() && await page.locator('#f-ask').isHidden() &&
    (await page.evaluate(() => localStorage.getItem('zero.table'))) === null);
  check('A: no page errors', !host.errors.length, host.errors.join(' / '));
  await host.ctx.close();
}

async function tableB(browser, base, beach) {
  console.log('B. the host and two phones by the invite link; computer players fill the rest');
  const host = await phone(browser, base);
  const { code, link } = await hostOpens(host, 'Mira', 'A new first word', 'Harbour');
  await addKey(host.page, 'sk-ant-test');
  // Ann opens the link with no name: the door opens by itself, then she is seated
  const ann = await arrives(browser, link, 'Ann');
  check('B: the link takes a newcomer through the door and straight to a seat, no code typed', await ann.page.locator('#waiting').isVisible() && (await ann.page.inputValue('#w-link')) === link);
  check('B: a seated person sees the waiting line', /You’re seated. The game starts when the host deals./.test(await ann.page.textContent('#w-say')));
  // Ben already has a name on this phone: the link seats him at once
  const ben = await phone(browser, base);
  await ben.page.click('#door-join');
  await signUp(ben.page, 'Ben');
  await ben.page.goto(link);
  await ben.page.waitForSelector('#waiting:not([hidden])');
  check('B: a phone that already has a name goes straight to the seat', true);
  await shot(ann.page, 'b-seated');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 3, null, { timeout: 15000 });
  check('B: At the table lists who has arrived, the host marked', (await atTable(host.page)).join('|') === 'Mirahost|Ann|Ben', (await atTable(host.page)).join('|'));
  check('B: one invited… two invited plus the host: six seats empty, computer fills them', /^6 seats empty · computer fills them$/.test(await host.page.textContent('#w-empty')), await host.page.textContent('#w-empty'));
  check('B: the others are told the table pauses if the host leaves', /pauses until they come back/.test(await ann.page.textContent('#w-keep')));
  await shot(host.page, 'b-waiting-host');
  const saysBefore = calls.say;
  await host.page.click('#deal-go');
  await host.page.waitForSelector('#table:not([hidden])');
  check('B: the new first word is written at a free top seat', Object.keys(beach.blocks.zero).some(k => /^\d$/.test(k) && /^Harbour · Mira/.test(Z.textOf(beach.blocks.zero[k]))));
  // someone arriving after the deal is turned away
  const late = await phone(browser, link);
  await signUp(late.page, 'Cat', true);
  await late.page.waitForFunction(() => document.querySelector('#i-error').textContent.length > 0, null, { timeout: 15000 });
  check('B: a person arriving by the link after the deal is told the table has started', /already started/.test(await late.page.textContent('#i-error')), await late.page.textContent('#i-error'));
  await late.ctx.close();
  await Promise.all([
    play(host, h => ['mooring', 'gull', 'keel', 'lantern'][h - 1], { voteIndex: 0 }),
    play(ann, h => ['jetty', 'bollard', 'net', 'buoy'][h - 1], { voteIndex: 1, shots: SHOTS ? 'b-ann' : '' }),
    play(ben, h => ['Jetties', 'crane', 'anchor', 'chart'][h - 1], { voteIndex: 2 })
  ]);
  const t = await endChecks('B', beach, host.page, ['Mira', 'Ann', 'Ben']);
  check('B: computer players took the six empty seats at the deal', Object.values(t.roster).filter(r => r.kind === 'computer').length === 6);
  const sAnn = seatOf(t, 'Ann'), sBen = seatOf(t, 'Ben');
  check('B: jetty and Jetties match at the flop and knock each other out', t.hands[0].out[sAnn] && t.hands[0].out[sBen], JSON.stringify(t.hands[0].words));
  check('B: knocked-out seats still voted', t.hands[0].votes[sAnn] != null && t.hands[0].votes[sBen] != null);
  for (const [who, p] of [['the host', host], ['Ann', ann], ['Ben', ben]]) {
    await flipChecks('B, ' + who, p.page, t, 1, { steps: 2 });
    const kept = await p.page.evaluate(() => JSON.parse(localStorage.getItem('zero.table') || '{}'));
    check('B, ' + who + ': this phone plays in the seat the deal gave its name', kept.seat === seatOf(t, kept.name), kept.name + ' in ' + kept.seat);
  }
  sayChecks('B', t, host, ['Mira', 'Ann', 'Ben'], calls.say - saysBefore);
  check('B: the others at the table see the remarks too, read from the room', [ann, ben].every(p => (p.saw.says || []).length >= 1), [ann, ben].map(p => (p.saw.says || []).length).join(','));
  for (const p of [host, ann, ben]) check('B: no page errors', !p.errors.length, p.errors.join(' / '));
  await Promise.all([host, ann, ben].map(p => p.ctx.close()));
}

async function tableC(browser, base, beach) {
  console.log('C. a full table of nine people by the link, no key');
  const names = ['Hugo', 'Iris', 'Jack', 'Kate', 'Liam', 'Mona', 'Nell', 'Owen', 'Pia'];
  const host = await phone(browser, base);
  const { code, link } = await hostOpens(host, 'Hugo', 'beneath lighthouse');
  const ps = [host];
  for (let i = 1; i < 9; i++) ps.push(await arrives(browser, link, names[i]));
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 9, null, { timeout: 20000 });
  check('C: every seat is taken', /Every seat is taken/.test(await host.page.textContent('#w-empty')));
  const saysBefore = calls.say;
  await host.page.click('#deal-go');
  // After hand one every word carries a tail of its own, so that with the seats drawn afresh nobody's
  // word can be the centre word itself, whichever word the winner chose (the page refuses that, rightly).
  const pool = ['beam', 'keeper', 'rocks', 'storm', 'gull', 'lens', 'spiral', 'foghorn', 'island', 'stairs', 'wick', 'mist'];
  await Promise.all(ps.map((p, i) => play(p, h => (h === 1 && (i === 4 || i === 5)) ? 'Lamp' : pool[(i + h * 3) % pool.length] + (h > 1 ? 'x'.repeat(i + 1) : ''), { voteIndex: i % 3, timeout: 300000, line: h => `${names[i]} keeps the light for hand ${h}.`, stake: 1 + (i % 3), eye: h => h === 1 ? 'mist' : null })));
  const t = await endChecks('C', beach, host.page, names);
  check('C: nine people, no computer seat', Object.keys(t.roster).length === 9 && Object.values(t.roster).every(r => r.kind === 'person'));
  check('C: Liam and Mona matched on Lamp and were knocked out', t.hands[0].out[seatOf(t, 'Liam')] && t.hands[0].out[seatOf(t, 'Mona')], JSON.stringify(t.hands[0].words));
  const sPia = seatOf(t, 'Pia');
  check('C: eight people marked mist and the table sent it out; Pia could not mark her own', t.hands[0].eyeOut[sPia] === true && t.hands[0].marked[sPia] === 8 && t.hands[0].marks[sPia] == null, JSON.stringify(t.hands[0].marked));
  check('C: with no computer player at the table nothing is said for them, and Claude is never asked', calls.say === saysBefore && t.hands.every(h => !h.says.flop && !h.says.vote) && ps.every(p => !(p.saw.says || []).length));
  check('C: nine people were dealt the nine seats, in an order drawn at the deal', JSON.stringify(Object.keys(t.roster)) === JSON.stringify(['1', '2', '3', '4', '5', '6', '7', '8', '9']) && new Set(names.map(n => seatOf(t, n))).size === 9);
  for (const p of ps) check('C: no page errors', !p.errors.length, p.errors.join(' / '));
  await Promise.all(ps.map(p => p.ctx.close()));
}

async function tableG(browser, base, beach) {
  console.log('G. three people and no key: the table plays with who is there');
  const host = await phone(browser, base);
  const { code, link } = await hostOpens(host, 'Quinn', 'beneath photon');
  const rae = await arrives(browser, link, 'Rae');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 2, null, { timeout: 15000 });
  check('G: with two and no key, Deal waits for a third', await host.page.locator('#deal-go').isDisabled());
  const sol = await arrives(browser, link, 'Sol');
  await host.page.waitForFunction(() => !document.querySelector('#deal-go').disabled, null, { timeout: 15000 });
  check('G: with three, Deal is ready, and says the table plays with the three', /plays with the 3 of you/.test(await host.page.textContent('#w-say')), await host.page.textContent('#w-say'));
  await host.page.click('#deal-go');
  await Promise.all([
    play(host, h => ['proton', 'quark', 'lepton', 'boson'][h - 1], { voteIndex: 0, eye: h => h === 1 ? 'sun' : null, eyeByCard: true }),
    play(rae, h => ['ray', 'glow', 'flash', 'gleam'][h - 1], { voteIndex: 0, eye: h => h === 1 ? 'sun' : null }),
    play(sol, h => ['sun', 'heat', 'spark', 'blaze'][h - 1], { voteIndex: 0 })
  ]);
  const t = await endChecks('G', beach, host.page, ['Quinn', 'Rae', 'Sol']);
  const sSol = seatOf(t, 'Sol');
  check('G: two of three is more than half: the table sent out sun', t.hands[0].eyeOut[sSol] === true && t.hands[0].marked[sSol] === 2);
  check('G: a word can be marked on the table itself: a tap on its card chooses it, as its tile does, and it is sealed the same way', host.saw.cardMark === true && t.hands[0].marks[seatOf(t, 'Quinn')] === sSol);
  check('G: three seats only, no computer, the other six left empty', Object.keys(t.roster).length === 3 && Object.values(t.roster).every(r => r.kind === 'person'), Object.keys(t.roster).join(','));
  for (const p of [host, rae, sol]) check('G: no page errors', !p.errors.length, p.errors.join(' / '));
  await Promise.all([host, rae, sol].map(p => p.ctx.close()));
}

async function tableD(browser, base, beach) {
  console.log('D. someone leaves mid-game and comes back by the same link');
  const host = await phone(browser, base);
  const { code, link } = await hostOpens(host, 'Dora', 'A new first word', 'Orchard');
  await addKey(host.page, 'sk-ant-test');
  const abe = await phone(browser, link);
  const abeDoor = await signUp(abe.page, 'Abe', true);
  await abe.page.waitForSelector('#waiting:not([hidden])');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 2, null, { timeout: 15000 });
  await host.page.click('#deal-go');
  await abe.ctx.close();                       // Abe goes, before writing a word
  let wentOn = 0, back = null;
  const deadline = Date.now() + 300000;
  const loop = (async () => {
    while (Date.now() < deadline && !(await host.page.locator('#end').isVisible())) {
      const b = host.page.locator('#m-goon');
      if (await visible(b)) { await b.click().catch(() => {}); wentOn++; }
      // in hand two Abe opens the same link on a fresh phone and says who he is
      if (!back && /Hand two/.test((await host.page.textContent('#t-phase').catch(() => '')) || '')) {
        back = await phone(browser, link);
        await back.page.getByRole('button', { name: 'I’ve been here before' }).click();
        await back.page.fill('#door-name2', 'Abe');
        await back.page.fill('#door-key', abeDoor.words.join('-'));
        await back.page.getByRole('button', { name: 'Come in' }).click();
        await back.page.waitForSelector('#table:not([hidden])', { timeout: 20000 });
        back.playing = play(back, h => ['pip', 'core', 'stalk', 'seed'][h - 1], { voteIndex: 0 });
      }
      await host.page.waitForTimeout(400);
    }
  })();
  await Promise.all([loop, play(host, h => ['blossom', 'ladder', 'cider', 'wasp'][h - 1], { voteIndex: 0 })]);
  if (back) await back.playing;
  check('D: the host was offered "Go on without Abe", and the table went on', wentOn >= 1, 'went on ' + wentOn + ' times');
  const t = await tableIn(beach, code);
  check('D: the game reached its end', t.over && t.hands.length === 4, 'hands ' + t.hands.length);
  const sAbe = seatOf(t, 'Abe');
  check('D: Abe wrote no word in hand one and sat it out, but kept his seat', t.hands[0].out[sAbe] === true && sAbe >= 1);
  check('D: Abe came back by the same link with his name and words, to his own seat', !!back && JSON.parse(await back.page.evaluate(() => localStorage.getItem('zero.table'))).seat === sAbe);
  check('D: and played on from there', t.hands.slice(1).some(h => ['word', 'line', 'vote'].some(st => h.steps[st] && h.steps[st].seals[sAbe])));
  check('D: no page errors', !host.errors.length && (!back || !back.errors.length), host.errors.concat(back ? back.errors : []).join(' / '));
  await host.ctx.close();
  if (back) await back.ctx.close();
}

async function tableE(browser, base, beach) {
  console.log('E. the room is locked: the page says so');
  beach.locked.add('pool:zero');
  const host = await phone(browser, base);
  await host.page.click('#door-host');
  await signUp(host.page, 'Edith');
  await host.page.waitForSelector('#places button');
  await host.page.locator('#places button', { hasText: 'A new first word' }).click();
  await host.page.fill('#first-word', 'Quarry');
  await host.page.click('#open-go');
  await host.page.waitForFunction(() => document.querySelector('#lobby-error').textContent.length > 0, null, { timeout: 15000 });
  const said = await host.page.textContent('#lobby-error');
  check('E: a refused write is said plainly, and the page stays in the lobby', /refused that move: the room is locked/.test(said) && await host.page.locator('#lobby').isVisible(), said);
  beach.locked.delete('pool:zero');
  await host.ctx.close();
}

async function tableF(browser, base, beach) {
  console.log('F. Claude refuses the key: the host is asked for another');
  const ctx = await browser.newContext({ ...PHONE });
  let refuse = true;
  await ctx.route('https://api.anthropic.com/**', route => {
    if (refuse && route.request().method() === 'POST') return route.fulfill({ status: 401, headers: { 'access-control-allow-origin': '*' }, contentType: 'application/json', body: JSON.stringify({ type: 'error', error: { type: 'authentication_error', message: 'invalid x-api-key' } }) });
    return claudeRoute(route);
  });
  const page = await ctx.newPage();
  await page.goto(base);
  await hostOpens({ page }, 'Fred', 'A new first word', 'Meadow');
  await addKey(page, 'sk-ant-wrong');
  await page.click('#deal-go');
  await page.waitForSelector('#m-key', { timeout: 20000 });
  const said = await page.textContent('#t-error');
  check('F: a refused key is said plainly, with a box for another', /didn’t accept this key/.test(said), said);
  refuse = false;
  await page.fill('#m-key', 'sk-ant-right');
  await page.click('#t-error button[type=submit]');
  await page.waitForSelector('#m-word', { timeout: 20000 });
  check('F: with a good key the computer players write, and the host\'s word opens', true);
  check('F: neither key reached the beach', !/sk-ant-(wrong|right)/.test(JSON.stringify(beach.blocks)));
  await ctx.close();
}

async function tableH(browser, base, beach) {
  console.log('H. Look around: the tree, every game, what each game shows');
  const p = await phone(browser, base);
  const { page } = p;
  const writesBefore = beach.log.length;
  check('H: the lobby has a third door, Look around', await page.locator('#door-look').isVisible() && (await page.textContent('#door-look')) === 'Look around');
  await page.click('#door-look');
  await page.waitForSelector('#look li.tp', { timeout: 20000 });
  await page.waitForSelector('#look .look-card', { timeout: 20000 });
  await shot(page, 'h-look');
  const tree = beach.blocks.zero;
  const voiced = L.voicedPlaces(tree);
  const points = await page.locator('#look li.tp.played').count();
  check('H: every played place in the tree is a crimson point', points === voiced.length, points + ' of ' + voiced.length);
  await page.locator('#look li[data-place="2"] > .tp-row .tp-word').click();
  const said = await page.locator('#look li[data-place="2"] > .tp-detail .tp-sentence').first().textContent();
  check('H: tapping a place shows its winning sentence', said === L.voiceParts(Z.readPlace(tree['2']).voice)[0].line, said);
  const seats = [1, 2, 3, 4, 5, 6, 7, 8, 9].filter(i => tree['2'][i] != null).length;
  const filled = await page.locator('#look li[data-place="2"] > .tp-row .dot:not(.open)').count();
  const hollow = await page.locator('#look li[data-place="2"] > .tp-row .dot.open').count();
  check('H: its seats are small dots, open seats hollow', filled === seats && hollow === 9 - seats, filled + ' filled, ' + hollow + ' hollow');
  await page.locator('#look li[data-place="2"] > .tp-row .dot').nth(1).click();
  check('H: tapping a seat shows its word and who wrote it', (await page.locator('#look li[data-place="2"] > .tp-detail .tp-seat').textContent()) === Z.textOf(tree['2']['2']));
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr);
  const gs = await L.games(tree, all);
  const cards = await page.locator('#look .look-card').count();
  check('H: every game played has its poem card', cards === gs.length && gs.length >= 2, cards + ' cards, ' + gs.length + ' games');
  check('H: newest first', (await page.locator('#look .look-card').first().getAttribute('data-game')) === (gs[0].code || gs[0].hands[0]));
  const folded = await page.evaluate(() => Array.from(document.querySelectorAll('#look .look-card')).map(c => ({ open: c.open, head: c.querySelector('summary').innerText.replace(/\s+/g, ' ').trim(), body: !!c.querySelector('.card-body') })));
  check('H: the newest game stands open; the others are folded to their heads (date, trail, who sat), drawn only when opened', folded[0].open && folded[0].body && folded.slice(1).every(c => !c.open && !c.body) &&
    folded.every((c, k) => c.head.startsWith('a game of Zero') && c.head.includes(gs[k].places.map(x => x.word.charAt(0).toUpperCase() + x.word.slice(1)).filter((w, n, a) => a.indexOf(w) === n).join(' · ')) && c.head.includes(gs[k].people.length + ' at the table')), JSON.stringify(folded).slice(0, 300));
  const tall = await page.evaluate(() => ({ screens: document.documentElement.scrollHeight / window.innerHeight,
    heads: Array.from(document.querySelectorAll('#look .look-card:not([open])')).map(c => c.getBoundingClientRect().height / window.innerHeight) }));
  check('H: folded, each older game takes under a quarter of a screen, so a long list of games is a short scroll', tall.heads.length === cards - 1 && tall.heads.every(h => h > 0 && h < 0.25),
    cards + ' games in ' + tall.screens.toFixed(1) + ' screens; a folded game ' + Math.max(...tall.heads).toFixed(2) + ' of a screen at most');
  const type = await typeAt(page);
  check('H: Look around can be read on a phone: no text under 12px, quiet text at 4.5 to 1 or better', typeOk(type), typeSay(type));
  while (await page.locator('#look .look-card:not([open])').count()) await page.locator('#look .look-card:not([open]) > summary').first().click();
  check('H: a tap on a folded game opens it', (await page.locator('#look .look-card[open] .card-body').count()) === cards);
  const kite = page.locator('#look .look-card[data-game="KITE 1"]');
  check('H: KITE 1 shows its date and who sat down', /a game of Zero · 8 November 2026/.test(await kite.locator('.top').textContent()) && /Phenomemental · Engineer/.test(await kite.locator('.sat').textContent()));
  check('H: What this game shows is open by default on every card, once the card is open', (await page.locator('#look .look-card .look-shows:not([hidden])').count()) === cards &&
    (await page.locator('#look .look-card .look-open[aria-expanded="true"]').count()) === cards);
  const kg = gs.find(g => g.code === 'KITE 1');
  const pairs = new Set(kg.votes.map(v => v.from + '>' + v.to)).size;
  check('H: who voted for whom is drawn as a web, an arrow for each voter and choice', (await kite.locator('svg.web path.edge').count()) === pairs, pairs + ' pairs');
  const sum = t => (/Votes received: ([^.]*)/.exec(t)[1].match(/\d+/g) || []).reduce((a, b) => a + Number(b), 0);
  check('H: and every vote is counted (36 in KITE 1)', sum(await kite.locator('.votes-said').textContent()) === 36);
  const same = await kite.locator('.look-list.same').textContent();
  check('H: where two players thought the same, with both names', /Team · Phenomemental and Child/.test(same) && /moon/.test(same), same.slice(0, 120));
  check('H: "Words only one person saw" is gone, and "Words new to the tree" stands in its place', !(await page.locator('#look .look-list.alone').count()) &&
    !/Words only one person saw/.test(await page.textContent('#look')) && (await page.locator('#look .look-sec[data-reading="fresh"]').count()) === cards);
  // the second version, on every real game (spine:zero 4.91)
  for (const g of gs) {
    const key = g.code || g.hands[0];
    const where = `#look .look-card[data-game="${key}"]`;
    const heads = await page.locator(where + ' .look-h').allTextContents();
    const want = ['Who voted for whom'].concat(g.bonded ? ['Who joined whom'] : [], ['Where two players thought the same', 'Words new to the tree'], g.kind === 'table' ? ['Words the table sent out', g.bonded ? 'Chips from words, joins and sentences' : 'Chips from words and from sentences'] : [],
      ['People or computer', 'Who listens to whom', 'Bold or careful', 'The table’s eye', 'Short wins', 'Words that travelled'], g.threaded ? ['The thread'] : [], ['Where the trail went']);
    check('H: ' + key + ' shows every reading, in order', JSON.stringify(heads) === JSON.stringify(want), heads.join(' | '));
    if (g.votes.length) await webChecks('H: ' + key, page, where, g);
    await readingChecks('H: ' + key, page, where, g);
  }
  // and what the real games say, read by hand from their records
  const reads = async (key, k) => page.textContent(`#look .look-card[data-game="${key}"] .look-sec[data-reading="${k}"]`);
  check('H: Organisation: Phenomemental, the only person, gave 4 votes to computer players and got none of their 32 back',
    /Phenomemental, the only person at the table, gave 4 votes to computer players\. Computer players gave Phenomemental 0 of their 32 votes\./.test(await reads('KITE 1', 'pc')));
  check('H: Organisation: kitchen travelled, from Organisation back at compost and at worms', /kitchen \(Grandmother and Chef\) from Organisation: back at compost in 5 sentences; at worms as a word and in 5 sentences\./.test(await reads('KITE 1', 'travelled')));
  check('H: Organisation played before the eye; the first game, in chat', /This table played before the table’s eye\./.test(await reads('KITE 1', 'eye')) && /Played in chat, before the table’s eye\./.test(await reads('1', 'eye')));
  check('H: Gift: Torque and infirmary marked out by six seats each; four marked most', /Torque \(Engineer, 6 marks, sent out\)/.test(await reads('RAIN 6', 'eye')) && /infirmary \(Night nurse, 6 marks, sent out\)/.test(await reads('RAIN 6', 'eye')) &&
    /Phenomemental, Sailor, Chef and Poet marked most, 3 words each\./.test(await reads('RAIN 6', 'eye')));
  check('H: Happening: Davido marked most, once a hand; Phenomemental and Davido voted for each other', /Davido marked most: 4 words in 4 hands\./.test(await reads('TIDE 3', 'eye')) && /Phenomemental and Davido/.test(await reads('TIDE 3', 'listens')));
  check('H: Happening: ward, Vigil and Monitor are not new to the tree (the first game had them); Kettle and Oscilloscope are', !(await page.locator('#look .look-card[data-game="TIDE 3"] .look-list.fresh .lw').allTextContents()).some(w => /^(ward|Vigil|Monitor)$/.test(w)) &&
    /Kettle/.test(await reads('TIDE 3', 'fresh')) && /Oscilloscope/.test(await reads('TIDE 3', 'fresh')));
  check('H: the first game\'s stakes, read from its prose: Phenomemental staked 5, 5 and 13, and won 1 of 3', (await page.locator('#look .look-card[data-game="1"] .look-table.bold tbody tr').evaluateAll(trs => trs.map(r => Array.from(r.children).map(c => c.textContent).join(' | ')))).includes('Phenomemental | 5, 5, 13 | 1, 2, 1 | 1 of 3'));
  check('H: the first game\'s trail: Light, candle, vigil, silence', JSON.stringify(await page.locator('#look .look-card[data-game="1"] .trail-map text').allTextContents()) === JSON.stringify(['Light', 'candle', 'vigil', 'silence']));
  await shot(page, 'h-kite');
  const first = page.locator('#look .look-card[data-game="1"]');
  for (const [code, out] of [['RAIN 6', ['Torque', 'infirmary']], ['TIDE 3', ['stubble']]]) {
    const c = page.locator(`#look .look-card[data-game="${code}"]`);
    check('H: ' + code + ' (played on the page tonight) shows its web, its words alike, and the words the table sent out', (await c.locator('svg.web path.edge').count()) > 0 &&
      JSON.stringify(await c.locator('.look-list.sent .lw').allTextContents()) === JSON.stringify(out) && (await c.locator('.look-table.chips tbody tr').count()) === 9, code);
  }
  check('H: the first game, played in chat, keeps no chips or marks, so shows neither', (await first.locator('.look-table.chips').count()) === 0);
  check('H: the first game, played in chat, has its votes read from its record (27)', sum(await first.locator('.votes-said').textContent()) === 27);
  check('H: and its matches: birthday, watch, snow', /birthday · Child and Phenomemental/.test(await first.locator('.look-list.same').textContent()) && /snow · Grandmother and Farmer/.test(await first.locator('.look-list.same').textContent()));
  const rows = L.across(tree, gs);
  check('H: Across all games shows once a first word has two games, and not before', (await page.locator('#look .look-across').count() > 0) === (rows.length > 0), rows.length + ' rows');
  await watchWords(p);
  check('H: no screen said ring, holds or line', !seenBanned.length, seenBanned.slice(0, 2).join(' / '));
  check('H: Look around wrote nothing to the beach', beach.log.length === writesBefore);
  check('H: the look has its own address (?look=1), and Back returns to the lobby', /[?&]look=1/.test(page.url()));
  await page.click('#f-back');
  check('H: …back to the lobby', await page.locator('#lobby').isVisible() && !/look=1/.test(page.url()));
  check('H: no page errors', !p.errors.length, p.errors.join(' / '));
  await p.ctx.close();
}

async function tableJ(browser, base, beach) {
  console.log('J. The foot of every screen: who is at this phone, Back to the lobby, Close the game, the credits');
  const foot = async (p, label, screen, extra) => {
    const f = await recordFoot(p);
    check('J: ' + label, f && f.screen === screen && f.ok && (!extra || extra(f)), f ? f.screen + ' ' + f.why : 'no screen');
    return f;
  };
  const p = await phone(browser, base);
  const { page } = p;
  await foot(p, 'the lobby, before a name: the door (I’m new · I’ve been here), no way back from where you are, the credits', 'lobby', f => f.text === 'I’m new · I’ve been here');
  await page.click('#door-host');
  await foot(p, 'hosting: Back to the lobby appears', 'lobby, hosting');
  await page.click('#f-back');
  check('J: …and takes you back to the three doors', await page.locator('#lobby-form').isHidden() && await page.locator('#f-back-part').isHidden() && await page.locator('#door-host').isVisible());
  await page.click('#door-join');
  await foot(p, 'joining: the same foot', 'lobby, joining');
  await page.click('#f-back');
  // a name, a table, the waiting room
  const { code, link } = await hostOpens(p, 'Jude', 'A new first word', 'Harbourside');
  await foot(p, 'the waiting room: You are Jude on this phone · not you?, Back to the lobby, the credits', 'waiting', f => f.text === 'You are Jude on this phone · not you?');
  check('J: before anyone sits down, one plain line: Everything you write here is public and kept.', /Everything you write here is public and kept\./.test(await page.textContent('#waiting')));
  // the invite link, before a name
  const v = await phone(browser, link);
  await v.page.locator('.door-sheet').waitFor();
  await v.page.click('.door-shut');
  await v.page.waitForSelector('#invited:not([hidden])');
  await foot(v, 'arriving by the invite link: the door in the foot, Back to the lobby, the credits', 'invited', f => f.text === 'I’m new · I’ve been here');
  check('J: and the invited screen says too: Everything you write here is public and kept.', /Everything you write here is public and kept\./.test(await v.page.textContent('#invited')));
  await v.ctx.close();
  // a guest in the waiting room: asked first, Stay keeps the seat, Leave frees it
  const kai = await arrives(browser, link, 'Kai');
  await kai.page.waitForSelector('#waiting:not([hidden])');
  await kai.page.click('#f-back');
  check('J: in the waiting room, Back to the lobby asks first: Leave this game? Your seat will be freed.', await kai.page.locator('#f-ask').isVisible() && (await kai.page.textContent('#f-ask-say')) === 'Leave this game? Your seat will be freed.' && await kai.page.locator('#f-back').isHidden());
  await kai.page.click('#f-ask-no');
  check('J: Stay keeps the seat', await kai.page.locator('#waiting').isVisible() && await kai.page.locator('#f-ask').isHidden() && await kai.page.locator('#f-back').isVisible());
  await page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 2, null, { timeout: 15000 });
  await kai.page.click('#f-back');
  await kai.page.click('#f-ask-yes');
  await kai.page.waitForSelector('#lobby:not([hidden])');
  check('J: Leave the game frees the seat and says so', /You left the table. Your seat is free./.test(await kai.page.textContent('#lobby-note')));
  await page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 1, null, { timeout: 15000 });
  check('J: and the host sees the seat free again', (await atTable(page)).length === 1);
  await foot(kai, 'back in the lobby, still named: You are Kai on this phone · not you?', 'lobby', f => f.text === 'You are Kai on this phone · not you?');
  await kai.ctx.close();
  // the game: the foot on every screen it passes, then asked before leaving
  await addKey(page, 'sk-ant-test');
  await page.click('#deal-go');
  await page.waitForSelector('#table:not([hidden])');
  await play(p, h => ['quay', 'bollard', 'gull', 'rope'][h - 1], { until: async () => visible(page.locator('#m-line')) });
  const seen = Object.keys(p.footAt).filter(k => ['seats', 'the flop', 'the eye', 'the turn'].includes(k));
  check('J: every game screen on the way (seats, the flop, the eye, the turn) has the foot, Close the game beneath Back to the lobby', seen.length >= 3 && seen.every(k => p.footAt[k] === true), JSON.stringify(p.footAt));
  await page.click('#f-back');
  check('J: in a game, Back to the lobby asks first; the host is told the game ends for everyone', await page.locator('#f-ask').isVisible() && (await page.textContent('#f-ask-say')) === 'Leave this game? You host it, so it ends for everyone at the table.');
  await page.click('#t-close-go');
  check('J: Close the game and the question never stand open together', await page.locator('#t-close-ask').isVisible() && await page.locator('#f-ask').isHidden() && await page.locator('#f-back').isVisible());
  await page.click('#t-close-no');
  await page.locator('#f-notyou').click();
  check('J: not you?, in a game, asks the same first', await page.locator('#f-ask').isVisible() && await page.locator('#table').isVisible());
  await page.click('#f-ask-no');
  check('J: Stay: still at the table, still Jude', await page.locator('#table').isVisible() && /You are Jude on this phone/.test(await page.textContent('#f-who')));
  await page.locator('#f-notyou').click();
  await page.click('#f-ask-yes');
  await page.locator('.door-sheet').waitFor({ timeout: 15000 });
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).filter(e => Z.codeKey(e.code) === Z.codeKey(code));
  check('J: not you? then Leave the game: the table is closed (the host was leaving), Jude is signed out, and the door opens', all.some(e => e.kind === 'close') &&
    await page.locator('#lobby').isVisible() && /You closed the game/.test(await page.textContent('#lobby-note')) && (await page.evaluate(() => localStorage.getItem('zero.table'))) === null);
  await page.click('.door-shut');
  await page.locator('.door-sheet').waitFor({ state: 'detached' });
  await foot(p, 'signed out, the foot offers the door again', 'lobby', f => f.text === 'I’m new · I’ve been here');
  // Look around and a trail read on its own
  await signUp(page, 'Juno');
  await page.click('#door-look');
  await page.waitForSelector('#look .look-card', { timeout: 30000 });
  await foot(p, 'Look around: You are Juno on this phone · not you?, Back to the lobby, the credits', 'look', f => f.text === 'You are Juno on this phone · not you?');
  await page.locator('#f-notyou').click();
  await page.locator('.door-sheet').waitFor();
  check('J: not you? outside a game asks nothing: it signs out, and the door opens over Look around', await page.locator('#look').isVisible() && await page.locator('#f-ask').isHidden());
  await page.click('.door-shut');
  await page.locator('.door-sheet').waitFor({ state: 'detached' });
  check('J: …and the foot offers the door', (await page.textContent('#f-who')) === 'I’m new · I’ve been here');
  await page.click('#f-back');
  check('J: Back to the lobby from Look around', await page.locator('#lobby').isVisible() && await page.locator('#f-ask').isHidden());
  await page.goto(base + '&trail=1583');
  await page.waitForSelector('#trailview:not([hidden]) .poem .place');
  await foot(p, 'a trail read on its own: the same foot', 'trailview');
  await page.click('#f-back');
  check('J: Back to the lobby from a trail', await page.locator('#lobby').isVisible() && !/trail=/.test(page.url()));
  const typed = Object.keys(p.typeAt || {});
  check('J: every screen walked can be read on a phone: no text under 12px, quiet text at 4.5 to 1 or better', typed.length >= 8 && typed.every(k => typeOk(p.typeAt[k])), typed.filter(k => !typeOk(p.typeAt[k])).map(k => k + ': ' + typeSay(p.typeAt[k])).join(' | ') || typed.join(', '));
  const body = p.typeAt[typed[0]];
  check('J: on a phone the words are set larger and a weight heavier than before (20px or more, medium; they were 18.4px, regular)', body && body.body >= 20 && body.weight === '500', body && body.body + 'px, ' + body.weight);
  check('J: no page errors', !p.errors.length, p.errors.join(' / '));
  await p.ctx.close();
}

// Vote again (zero.html?revote=1): the computer players vote again on games already played, by the law as it stands.
async function tableK(browser, base, beach) {
  console.log('K. Vote again: a check on the computer players\' judgement, never a game');
  const p = await phone(browser, base + '&revote=1');
  const { page } = p;
  await page.waitForSelector('#revote:not([hidden])');
  const writesBefore = beach.log.length, votesBefore = calls.vote;
  check('K: the check has its own address, says what it is, and shows the craft it will judge by', /A check, not a game\./.test(await page.textContent('#revote')) && /Nothing is written to the beach\./.test(await page.textContent('#revote')));
  await page.waitForFunction(() => /^The craft:/.test(document.getElementById('rv-law').textContent), null, { timeout: 15000 });
  check('K: the craft is read from the law on the beach', (await page.textContent('#rv-law')) === Z.textOf(beach.blocks['function:zero']['8']), await page.textContent('#rv-law'));
  check('K: with no key on this phone, it asks for one, kept in this browser only', await page.locator('#rv-key-part').isVisible() && /Kept in this browser only, never written to the beach\./.test(await page.textContent('#rv-key-part')));
  await page.fill('#rv-key', 'sk-ant-test');
  await page.click('#rv-go');
  await page.waitForSelector('#rv-out .rv-total', { timeout: 120000 });
  // what the record says: every computer vote in a hand where a person had a sentence on the table
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr);
  const tables = await L.tables(all);
  let jobs = 0, then = 0;
  tables.forEach(t => t.hands.forEach(h => {
    if (!h.winners.length || !Object.keys(h.lines).some(s => !Z.isComputer(t, Number(s)))) return;
    Object.keys(h.votes).map(Number).filter(s => Z.isComputer(t, s)).forEach(s => { jobs++; if (!Z.isComputer(t, h.votes[s])) then++; });
  }));
  const total = await page.textContent('#rv-out .rv-total');
  const m = /^Computer players gave people (\d+) of (\d+) votes when these games were played, and (\d+) of (\d+) voting again now\.$/.exec(total) || [];
  check('K: it counts the computer players\' votes for people then, from the record, and now (' + jobs + ' votes in hands where a person had a sentence)', Number(m[1]) === then && Number(m[2]) === jobs && Number(m[4]) === jobs && Number(m[3]) >= 0 && Number(m[3]) <= jobs && jobs >= 60, total);
  check('K: every one of those votes was asked again, unsigned', calls.vote - votesBefore === jobs && !calls.signed, (calls.vote - votesBefore) + ' asked');
  const games = await page.locator('#rv-out .rv-games li').allTextContents();
  check('K: game by game, then and now', games.length >= 3 && games.every(x => /^\S.* · \d+ of \d+ then · \d+ of \d+ now$/.test(x)) && games.some(x => /^Gift · 0 of 32 then/.test(x)), games.join(' / '));
  const rows = await page.locator('#rv-out .results .result').evaluateAll(rs => rs.map(r => ({ by: r.querySelector('.by').textContent, why: r.querySelector('.whys li').textContent })));
  const people = new Set(tables.flatMap(t => Object.keys(t.roster).map(Number).filter(s => !Z.isComputer(t, s)).map(s => Z.nameOf(t, s))));
  check('K: each vote that now goes to a person is listed with whose sentence it was and the reason given', rows.length === Number(m[3]) && rows.every(r => people.has(r.by.split(' · ')[0]) && /: \S/.test(r.why)), rows.length + ' rows');
  check('K: nothing was written to the beach, and the key is nowhere on it', beach.log.length === writesBefore && !JSON.stringify(beach.blocks).includes('sk-ant-test'));
  await watchWords(p);
  check('K: no screen said ring, holds or line', !seenBanned.length, seenBanned.slice(0, 2).join(' / '));
  await page.click('#f-back');
  check('K: Back to the lobby', await page.locator('#lobby').isVisible() && !/revote=/.test(page.url()));
  check('K: no page errors', !p.errors.length, p.errors.join(' / '));
  await p.ctx.close();
}

async function tableI(browser, base, beach) {
  console.log('I. Close the game: a guest frees their seat; the host ends the table for everyone');
  const host = await phone(browser, base);
  const { code, link } = await hostOpens(host, 'Ines', 'A new first word', 'Lantern');
  await addKey(host.page, 'sk-ant-test');
  // before the deal: Joe arrives and leaves, and his seat is free for the next
  const joe = await arrives(browser, link, 'Joe');
  await joe.page.click('#w-leave');
  await joe.page.waitForSelector('#lobby:not([hidden])');
  check('I: a guest leaving the waiting room is told plainly, where it can be seen', await joe.page.locator('#lobby-note').isVisible() && /You left the table. Your seat is free./.test(await joe.page.textContent('#lobby-note')));
  await joe.ctx.close();
  const kim = await arrives(browser, link, 'Kim');
  const lou = await arrives(browser, link, 'Lou');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 3, null, { timeout: 15000 });
  check('I: Joe\'s seat was freed: Kim took seat two', (await atTable(host.page)).join('|') === 'Ineshost|Kim|Lou', (await atTable(host.page)).join('|'));
  await host.page.click('#deal-go');
  await kim.page.waitForSelector('#table:not([hidden])');
  // Kim closes the game at the first move, before writing her word
  await kim.page.waitForSelector('#t-close-go');
  check('I: "Close the game" can be found at once', await kim.page.locator('#t-close-go').isVisible());
  await kim.page.click('#t-close-go');
  check('I: it asks first, in plain words, for a guest', /This frees your seat. The table plays on without you./.test(await kim.page.textContent('#t-close-say')) && (await kim.page.textContent('#t-close-yes')) === 'Leave the table');
  await kim.page.click('#t-close-yes');
  await kim.page.waitForSelector('#lobby:not([hidden])');
  check('I: Kim is back in the lobby, told her seat is free', /You left the table. Your seat is free./.test(await kim.page.textContent('#lobby-note')));
  // the table goes on without her: the host and Lou play on, nobody waits on Kim
  const louDone = play(lou, h => ['wick', 'oil', 'glass', 'hook'][h - 1], { voteIndex: 0, until: async () => lou.page.locator('#lobby').isVisible() });
  await play(host, h => ['beacon', 'shade', 'flame', 'bulb'][h - 1], { voteIndex: 0, until: async (hand) => hand >= 2 });
  let t = await tableIn(beach, code);
  const sKim = seatOf(t, 'Kim');
  check('I: the table plays on without Kim, never waiting on her', t.gone[sKim] === true && t.hands[0].steps.word.skipSeal[sKim] === true && t.hands.length >= 2 &&
    !Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).some(e => Z.codeKey(e.code) === Z.codeKey(code) && e.kind === 'go'), JSON.stringify(t.gone));
  check('I: her seat shows she has left', /Kim · left/.test(await host.page.textContent('#t-ring')));
  // now the host closes the game for everyone
  await host.page.click('#t-close-go');
  check('I: it asks the host first, in plain words', /This ends the game for everyone at the table./.test(await host.page.textContent('#t-close-say')));
  await host.page.click('#t-close-yes');
  await host.page.waitForSelector('#lobby:not([hidden])');
  check('I: the host is back in the lobby: "You closed the game."', /You closed the game. Everyone at the table has been told./.test(await host.page.textContent('#lobby-note')));
  await louDone;
  check('I: Lou is told plainly: "The host closed the game."', await lou.page.locator('#lobby').isVisible() && /The host closed the game./.test(await lou.page.textContent('#lobby-note')));
  t = await tableIn(beach, code);
  check('I: the table is closed, before its end', t.closed && !t.over);
  // Kim opens the link again, as herself: her seat went when she left
  const back = await phone(browser, link);
  await back.page.getByRole('button', { name: 'I’ve been here before' }).click();
  await back.page.fill('#door-name2', 'Kim');
  await back.page.fill('#door-key', kim.door.words.join('-'));
  await back.page.getByRole('button', { name: 'Come in' }).click();
  await back.page.waitForFunction(() => document.querySelector('#i-error').textContent.length > 0, null, { timeout: 15000 });
  check('I: coming back by the link after leaving, Kim is told her seat has gone', /You left this game, so your seat has gone./.test(await back.page.textContent('#i-error')), await back.page.textContent('#i-error'));
  check('I: no page errors', ![host, kim, lou].some(p => p.errors.length), [host, kim, lou].map(p => p.errors.join(' / ')).join(' | '));
  await Promise.all([host, kim, lou, back].map(p => p.ctx.close()));
}

// The flip and the clock, watched closely: three people and no key, with the cards turned slowly enough to act on
// (half a second a card, after a pause longer than a phone's wait between reads, so every phone has the words in time),
// eight seconds for a move in place of the test's four, and eight more before the table goes on by itself.
async function tableL(browser, base, beach) {
  console.log('L. The flip and the clock: cards turned one at a time on every phone together; the time left for a move');
  const slow = base + '&flip=500,1600&wait=8000&grace=8000';
  const host = await phone(browser, slow);
  const { code, link } = await hostOpens(host, 'Lena', 'beneath illumination');
  const max = await arrives(browser, link, 'Max'), noa = await arrives(browser, link, 'Noa');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 3, null, { timeout: 15000 });
  const mineAt = async p => p.page.evaluate(() => { const c = document.querySelector('#t-moves .clock[data-clock="mine"]'); return c ? c.textContent : null; });
  const noteAt = async p => p.page.evaluate(() => { const c = document.querySelector('#t-moves .clock[data-clock="wait"]'); return c ? c.parentElement.textContent : null; });
  await host.page.click('#deal-go');
  await noa.page.waitForSelector('#m-word', { timeout: 20000 });
  const first = await mineAt(noa);
  check('L: before sealing, a person sees the time left for their own move: "You have 0:0n."', /^You have 0:0[1-8]\.$/.test(first || ''), String(first));
  const ps = [host, max, noa], names = ['Lena', 'Max', 'Noa'];
  for (const p of ps) { await p.page.waitForSelector('#m-word', { timeout: 20000 }); await watchFlip(p.page); }
  let t = await tableIn(beach, code);
  const seats = names.map(n => seatOf(t, n));
  const kept = await Promise.all(ps.map(p => p.page.evaluate(() => JSON.parse(localStorage.getItem('zero.table')).seat)));
  check('L: at the deal each phone finds its own seat by its name, wherever the draw put it', JSON.stringify(kept) === JSON.stringify(seats) && new Set(seats).size === 3, 'dealt ' + seats.join(',') + ', kept ' + kept.join(','));
  check('L: and its own name is in crimson at that seat', (await Promise.all(ps.map(p => p.page.locator('#t-ring .seat.me .who').textContent()))).join(',') === names.join(','));
  // the word: two seal at once; Noa takes her time
  // Lena's word is sent in twice in the same breath, as a second tap on a panel drawn again would send it
  await host.page.fill('#m-word', 'wrack');
  await host.page.evaluate(() => { const f = document.getElementById('m-word').form; f.requestSubmit(); f.requestSubmit(); });
  await max.page.fill('#m-word', 'Wracks');
  await max.page.click('#t-moves button[type=submit]');
  await host.page.waitForFunction(() => /Waiting for Noa/.test(document.getElementById('t-moves').textContent), null, { timeout: 15000 });
  const sealsOf = seat => Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).filter(e => Z.codeKey(e.code) === Z.codeKey(code) && e.kind === 'seal' && e.hand === 1 && e.data._ === 'word' && e.data[String(seat)]).length;
  check('L: a move is sealed once from a phone, however often it is sent in: a second seal would carry a new secret and make the first, the one the beach keeps, void', sealsOf(seats[0]) === 1 && sealsOf(seats[1]) === 1, sealsOf(seats[0]) + ' seals from Lena');
  const waits = [];
  let together = 0, apart = 0;
  for (let k = 0; k < 80 && !/time is up/.test(waits[waits.length - 1] || ''); k++) {
    const [a, b] = await Promise.all([noteAt(host), noteAt(max)]);
    if (a && a !== waits[waits.length - 1]) waits.push(a);
    if (a && b && /\d$/.test(a) && /\d$/.test(b)) { if (Math.abs(Number(a.slice(-1)) - Number(b.slice(-1))) <= 1) together++; else apart++; }
    await host.page.waitForTimeout(150);
  }
  check('L: those who have sealed see who the table waits for and the time left, counting down: "Sealed. Waiting for Noa · 0:0n", then "· time is up"', waits.length >= 3 && waits.every(w => /^Sealed\. Waiting for Noa · (0:0[0-8]|time is up)$/.test(w)) && / · time is up$/.test(waits[waits.length - 1]) &&
    waits.filter(w => /\d$/.test(w)).every((w, k, a) => !k || Number(w.slice(-1)) < Number(a[k - 1].slice(-1))), JSON.stringify(waits));
  check('L: two phones show the same time, to the second or the one beside it: it is counted by the beach\'s clock, not each phone\'s own', together >= 3 && !apart, together + ' together, ' + apart + ' apart');
  await host.page.waitForSelector('#m-goon', { timeout: 6000 });
  const goes = () => Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).filter(e => Z.codeKey(e.code) === Z.codeKey(code) && e.kind === 'go');
  check('L: the moment the time is up the host is offered "Go on without Noa"; the table itself waits a little longer', (await host.page.textContent('#m-goon')) === 'Go on without Noa' && (await tableIn(beach, code)).phase === 'word' && !goes().length);
  await noa.page.waitForFunction(() => { const c = document.querySelector('#t-moves .clock[data-clock="mine"]'); return c && /^Time is up/.test(c.textContent); }, null, { timeout: 5000 }).catch(() => {});
  check('L: and Noa is told plainly: "Time is up. The table goes on without you in a moment."', (await mineAt(noa)) === 'Time is up. The table goes on without you in a moment.', String(await mineAt(noa)));
  check('L: a guest is never offered the way on', !(await max.page.locator('#m-goon').count()));
  // the host waits; Noa seals after all
  await noa.page.fill('#m-word', 'kelp');
  await noa.page.click('#t-moves button[type=submit]');
  // the flip: Noa taps the first word she can as it turns (wrack or Wracks, before its match has turned)
  const tap = await (await noa.page.waitForFunction(() => {
    const c = document.querySelector('#t-ring .seat.markable .card');
    if (!c) return false;
    const word = c.querySelector('.w').textContent, said = document.getElementById('t-moves').textContent;
    c.click();
    const m = document.querySelector('#t-ring .seat.marked .w');
    return { word, marked: m ? m.textContent : '', said, own: !!document.querySelector('#t-ring .seat.me.markable') };
  }, null, { timeout: 20000 })).jsonValue();
  check('L: while the cards turn, the page says a word can be tapped, and a tap on a word face up marks it for the table\'s eye (never one\'s own)', /^(wrack|Wracks)$/.test(tap.word) && tap.marked === tap.word && !tap.own &&
    /The cards are turning, one at a time\.If a word does not belong under illumination, tap it as it turns\. You can change your mind before you seal\./.test(tap.said), JSON.stringify(tap));
  for (const p of ps) await p.page.waitForSelector('.picks.eye', { timeout: 20000 });
  t = await tableIn(beach, code);
  const runs = [];
  for (const [k, p] of ps.entries()) runs.push(await flipChecks('L, ' + names[k], p.page, t, 1, { steps: 3 }));
  const starts = runs.map(r => r.first);
  check('L: every phone turns the first card at the same moment, by the beach\'s clock (within a second on these three)', starts.every(Boolean) && Math.max(...starts) - Math.min(...starts) < 1000, 'spread ' + (Math.max(...starts) - Math.min(...starts)) + ' ms');
  const h = t.hands[0], [sL, sM, sN] = seats;
  check('L: wrack and Wracks match and are struck; kelp stands', h.out[sL] && h.out[sM] && !h.out[sN] && JSON.stringify(h.survivors) === JSON.stringify([sN]));
  check('L: and Lena\'s word, sent in twice, was shown true: wrack, not void', h.words[sL] === 'wrack' && !h.voidSeats[sL] && h.steps.word.shows[sL].ok === true);
  check('L: a move sealed after the time is up, before the table has gone on, still counts: Noa was not passed over', h.words[sN] === 'kelp' && !goes().length);
  // after the flip: the eye asks as before
  const pressed = await noa.page.evaluate(() => { const b = document.querySelector('.picks.eye button[aria-pressed="true"]'); return b ? b.textContent : ''; });
  check('L: after the flip the table\'s eye asks as before; the word Noa tapped was matched since, so it is let go and nothing stands chosen', /Does any word not belong under illumination\? Tap one, or tap Skip\./.test(await noa.page.textContent('#t-moves')) &&
    pressed === '' && !(await noa.page.locator('#t-ring .seat.marked').count()), JSON.stringify({ tapped: tap.word, pressed }));
  check('L: nobody can mark their own word, on the table or beneath it', !(await noa.page.locator('#t-ring .seat.me.markable').count()) && await noa.page.locator('.picks.eye button', { hasText: 'kelp' }).isDisabled());
  // Lena marks kelp on the table; Max by its tile
  await host.page.locator('#t-ring .seat.markable .card').first().click();
  check('L: the host taps kelp on the table, and its tile beneath is chosen', (await host.page.locator('.picks.eye button[aria-pressed="true"]').textContent()) === 'kelp' && (await host.page.locator('#t-ring .seat.marked .w').textContent()) === 'kelp');
  await host.page.locator('#t-ring .seat.marked .card').click();
  check('L: a second tap lets it go', !(await host.page.locator('#t-ring .seat.marked').count()) && !(await host.page.locator('.picks.eye button[aria-pressed="true"]').count()));
  await host.page.locator('#t-ring .seat.markable .card').first().click();
  await host.page.locator('#t-moves .picks:not(.eye) button', { hasText: 'Seal it' }).click();
  await max.page.locator('.picks.eye button:not([disabled])', { hasText: 'kelp' }).click();
  await max.page.locator('#t-moves .picks:not(.eye) button', { hasText: 'Seal it' }).click();
  await max.page.waitForFunction(() => /Waiting for Noa/.test(document.getElementById('t-moves').textContent), null, { timeout: 15000 });
  // a page opened again after its mark does not turn the cards twice
  await max.page.reload();
  await max.page.waitForSelector('#t-ring .card .w', { timeout: 20000 });
  await watchFlip(max.page);
  await max.page.waitForTimeout(1200);
  const again = await max.page.evaluate(() => ({ turned: (window.__flip || []).some(x => x.turning), up: document.querySelectorAll('#t-ring .card .w').length, ph: document.getElementById('t-phase').textContent }));
  check('L: a phone opened again once its mark is made shows the cards as they lie, and does not turn them a second time', !again.turned && again.up === 3 && /the flop/.test(again.ph), JSON.stringify(again));
  await noa.page.locator('#t-moves button', { hasText: 'Skip' }).click();
  await host.page.waitForFunction(() => /Every word went out/.test(document.getElementById('t-moves').textContent), null, { timeout: 20000 });
  t = await tableIn(beach, code);
  check('L: two of three marked kelp, so the table sent it out: a mark made on the table counts as one made beneath it', t.hands[0].eyeOut[sN] === true && t.hands[0].marked[sN] === 2 && t.hands[0].marks[sL] === sN && t.hands[0].noRing);
  // hand two, dealt again at the same word: three words that stand, three sentences, and a winner who does not choose
  const w2 = ['dulse', 'limpet', 'spume'];
  for (const [k, p] of ps.entries()) {
    await p.page.waitForFunction(() => /Hand two/.test(document.getElementById('t-phase').textContent) && !!document.getElementById('m-word'), null, { timeout: 30000 });
    await p.page.fill('#m-word', w2[k]);
    await p.page.click('#t-moves button[type=submit]');
  }
  for (const p of ps) { await p.page.waitForSelector('.picks.eye', { timeout: 30000 }); await p.page.locator('#t-moves button', { hasText: 'Skip' }).click(); }
  for (const [k, p] of ps.entries()) {
    await p.page.waitForSelector('#m-line', { timeout: 30000 });
    await p.page.fill('#m-line', names[k] + ' writes of the shore.');
    await p.page.locator('#t-moves form button[type=submit]').click();
  }
  // Lena and Max vote for Noa's sentence; Noa for Lena's: Noa wins
  for (const [k, p] of ps.entries()) {
    await p.page.waitForSelector('.slip:not([disabled])', { timeout: 30000 });
    await p.page.locator('.slip:not([disabled])', { hasText: (k === 2 ? 'Lena' : 'Noa') + ' writes of the shore.' }).click();
    await p.page.getByRole('button', { name: 'Seal vote', exact: true }).click();
  }
  await noa.page.waitForFunction(() => /Your sentence won\. Choose the next word/.test(document.getElementById('t-moves').textContent), null, { timeout: 30000 });
  const pickAt = async (p, kind) => p.page.evaluate(k => { const c = document.querySelector('#t-moves .clock[data-clock="' + k + '"]'); return c ? c.parentElement.textContent : null; }, kind);
  await host.page.waitForFunction(() => /Noa is choosing the next zero/.test(document.getElementById('t-moves').textContent), null, { timeout: 15000 });
  const hers = await pickAt(noa, 'pickmine'), theirs = await pickAt(host, 'pick');
  check('L: the winner has two minutes to choose the next word, shown to her ("You have 0:0n.") and to the table ("Noa is choosing the next zero… · 0:0n")', /^You have 0:0[1-8]\.$/.test(hers || '') && /^Noa is choosing the next zero… · 0:0[0-8]$/.test(theirs || ''), JSON.stringify({ hers, theirs }));
  check('L: until her time is up, the host is not offered the choice', !(await host.page.locator('#t-moves .picks button.quiet').count()));
  await host.page.waitForSelector('#t-moves .picks button.quiet', { timeout: 15000 });
  await noa.page.waitForFunction(() => { const c = document.querySelector('#t-moves .clock[data-clock="pickmine"]'); return c && /^Time is up/.test(c.textContent); }, null, { timeout: 5000 }).catch(() => {});
  check('L: when it is up, the host is offered "Choose for Noa:" with the words still standing, and she is told so; nothing is chosen by itself', /Choose for Noa:/.test(await host.page.textContent('#t-moves')) && (await host.page.locator('#t-moves .picks button.quiet').count()) === 3 &&
    (await pickAt(noa, 'pickmine')) === 'Time is up. The host can choose for you.' && /time is up$/.test(await pickAt(host, 'pick')) && !(await tableIn(beach, code)).hands[1].pick, await host.page.textContent('#t-moves'));
  check('L: a guest is not offered it', !(await max.page.locator('#t-moves .picks button.quiet').count()));
  await host.page.locator('#t-moves .picks button.quiet').first().click();
  await host.page.waitForFunction(() => /Hand three/.test(document.getElementById('t-phase').textContent), null, { timeout: 30000 });
  t = await tableIn(beach, code);
  check('L: the host chooses for her, and the table goes one level deeper', t.hands[1].pick >= 1 && t.hands[1].picker === sN && t.hands.length === 3 && t.hands[2].place.length === t.hands[1].place.length + 1, JSON.stringify({ pick: t.hands[1].pick, picker: t.hands[1].picker }));
  // hand three: the host is never passed over, however long she takes
  const w3 = ['frond', 'stipe', 'bladder'];
  for (const k of [1, 2]) {
    await ps[k].page.waitForFunction(() => /Hand three/.test(document.getElementById('t-phase').textContent) && !!document.getElementById('m-word'), null, { timeout: 30000 });
    await ps[k].page.fill('#m-word', w3[k]);
    await ps[k].page.click('#t-moves button[type=submit]');
  }
  await host.page.waitForFunction(() => { const c = document.querySelector('#t-moves .clock[data-clock="mine"]'); return c && /^Time is up/.test(c.textContent); }, null, { timeout: 20000 });
  const hostTold = await mineAt(host);
  await host.page.waitForTimeout(11000);          // the eight seconds after which a guest would be passed over, and three more
  t = await tableIn(beach, code);
  check('L: the host is never passed over: long after her time is up the table still waits for her, and says so to her and to the others', hostTold === 'Time is up. The table waits for you.' && t.phase === 'word' && t.hands.length === 3 && !goes().length &&
    /^Sealed\. Waiting for Lena · time is up$/.test(await noteAt(max)) && !(await max.page.locator('#m-goon').count()), JSON.stringify({ hostTold, phase: t.phase, goes: goes().length, max: await noteAt(max) }));
  await host.page.fill('#m-word', w3[0]);
  await host.page.click('#t-moves button[type=submit]');
  // the table's eye: Lena and Max skip at once; Noa does nothing, and nobody taps anything
  for (const p of [host, max]) { await p.page.waitForSelector('.picks.eye', { timeout: 30000 }); await p.page.locator('#t-moves button', { hasText: 'Skip' }).click(); }
  await noa.page.waitForSelector('.picks.eye', { timeout: 30000 });
  await host.page.waitForSelector('#m-goon', { timeout: 20000 });
  await noa.page.waitForFunction(() => { const c = document.querySelector('#t-moves .clock[data-clock="mine"]'); return c && /^Time is up/.test(c.textContent); }, null, { timeout: 5000 }).catch(() => {});
  check('L: when a guest\'s time is up the host is offered the way on at once, the guest is told the table goes on in a moment, and for that moment nothing is written', (await host.page.textContent('#m-goon')) === 'Go on without Noa' &&
    (await mineAt(noa)) === 'Time is up. The table goes on without you in a moment.' && !goes().length, String(await mineAt(noa)));
  for (let k = 0; k < 100 && !goes().length; k++) await host.page.waitForTimeout(200);
  await noa.page.waitForSelector('#m-line', { timeout: 20000 });
  t = await tableIn(beach, code);
  const went = goes();
  check('L: a little after, the table goes on without her by itself: written once by the host\'s page, naming her seat and the move, with no tap from anyone', went.length === 1 && went[0].who === 'Lena' && went[0].hand === 3 && went[0].data._ === 'eye' && went[0].data['1'] === 'seal' && went[0].data['2'] === String(sN) &&
    t.hands[2].steps.eye.skipSeal[sN] === true && !t.hands[2].steps.eye.seals[sN], JSON.stringify(went.map(e => [e.who, e.hand, e.data])));
  check('L: she sits out that move only: her word still stands, and she writes her sentence with the others', t.phase === 'line' && t.hands[2].ring.includes(sN) && t.hands[2].steps.line.need.includes(sN) && await noa.page.locator('#m-line').isVisible());
  await host.page.click('#t-close-go');
  await host.page.click('#t-close-yes');
  await host.page.waitForSelector('#lobby:not([hidden])');
  for (const p of ps) check('L: no page errors', !p.errors.length, p.errors.join(' / '));
  await Promise.all(ps.map(p => p.ctx.close()));
}

// A bond table (decided by Matthew, 2 December 2026): the host chooses it when opening; three hands of joining
// words, with no sentence, stake, vote or choosing, then one hand with a sentence. A host, two people and six
// computer players.
async function tableM(browser, base, beach) {
  console.log('M. A bond table: join words for three hands, then one sentence');
  const host = await phone(browser, base);
  await host.page.click('#door-host');
  await signUp(host.page, 'Orla');
  await host.page.waitForSelector('#places button');
  const kinds = await host.page.evaluate(() => ({ head: document.getElementById('kind-head').textContent, rows: Array.from(document.querySelectorAll('#kinds button')).map(b => [b.textContent, b.getAttribute('aria-pressed')]),
    note: document.getElementById('kind-note').checkVisibility() ? document.getElementById('kind-note').textContent : '',
    first: document.getElementById('kind-head').getBoundingClientRect().bottom <= document.getElementById('where-head').getBoundingClientRect().top + 1,
    seen: document.getElementById('kinds').getBoundingClientRect().bottom <= window.innerHeight + window.scrollY && document.getElementById('kinds').getBoundingClientRect().top >= 0 }));
  check('M: opening a table, the host is asked how to play first, above where to play, where it cannot be missed', kinds.head === 'How to play' && kinds.first, JSON.stringify(kinds));
  check('M: the join game is the one already chosen, and says what it is; the game as it was, a sentence every hand, is one tap away', JSON.stringify(kinds.rows) === JSON.stringify([['Join words for three hands, then one sentence', 'true'], ['A sentence every hand', 'false']]) &&
    kinds.note === 'Quicker. Each hand you join your word to one other word on the table, and the word joined most goes deeper. The last hand is written as a sentence.', JSON.stringify(kinds));
  await host.page.click('#kind-line');
  check('M: a tap chooses the other game, and the note about joining goes', (await host.page.getAttribute('#kind-line', 'aria-pressed')) === 'true' && (await host.page.getAttribute('#kind-bond', 'aria-pressed')) === 'false' && await host.page.locator('#kind-note').isHidden());
  await host.page.click('#kind-bond');
  check('M: and a tap chooses the join game again', (await host.page.getAttribute('#kind-bond', 'aria-pressed')) === 'true' && await host.page.locator('#kind-note').isVisible());
  if (!(await visible(host.page.locator('#places button', { hasText: 'beneath flame' })))) await host.page.click('#places-more');
  await host.page.locator('#places button', { hasText: 'beneath flame' }).click();
  await host.page.click('#open-go');
  await host.page.waitForSelector('#waiting:not([hidden])');
  const code = await host.page.textContent('#w-code'), link = await host.page.inputValue('#w-link');
  await addKey(host.page, 'sk-ant-test');
  const tess = await arrives(browser, link, 'Tess'), ugo = await arrives(browser, link, 'Ugo');
  await host.page.waitForFunction(() => document.querySelectorAll('#w-roster li').length === 3, null, { timeout: 15000 });
  check('M: the waiting room tells everyone how this table plays', (await Promise.all([host, tess, ugo].map(p => p.page.locator('#w-kind').isVisible()))).every(Boolean) &&
    (await tess.page.textContent('#w-kind')) === 'At this table you join words for three hands, then write one sentence.');
  const saysBefore = calls.say, bondsBefore = calls.bond, linesBefore = calls.line, votesBefore = calls.vote, picksBefore = calls.pick;
  await host.page.click('#deal-go');
  // hand one: Tess and Ugo match and are out, and still name a word; hand two: Orla and Tess join their words to each other
  await Promise.all([
    play(host, h => ['hearth', 'grate', 'soot', 'poker'][h - 1], { join: h => h === 2 ? 'bellows' : null, joinByCard: true, lineFromPoem: true, voteIndex: 0 }),
    play(tess, h => ['jetty', 'bellows', 'tongs', 'fender'][h - 1], { join: h => h === 2 ? 'grate' : null, voteIndex: 1 }),
    play(ugo, h => ['Jetties', 'kindling', 'ash', 'flue'][h - 1], { voteIndex: 2 })
  ]);
  const t = await tableIn(beach, code);
  const nm = s => Z.nameOf(t, s), [sO, sT, sU] = ['Orla', 'Tess', 'Ugo'].map(n => seatOf(t, n));
  const mine = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr).filter(e => Z.codeKey(e.code) === Z.codeKey(code));
  const bonds = t.hands.slice(0, 3), last = t.hands[3];
  check('M: the table says it is a bond table, and plays four hands to the end: three of joining, then one with a sentence', t.open.bond === true && t.over && t.hands.length === 4 && bonds.every(h => h.bond && h.voice && h.stage === 'done') && !last.bond && last.winners.length >= 1 && Object.keys(last.lines).length >= 1,
    JSON.stringify(t.hands.map(h => [h.bond, h.stage, h.winners])));
  check('M: in the three joining hands nobody writes a sentence, stakes, votes or chooses the next word: the record has no such move', !mine.some(e => e.hand <= 3 && (e.kind === 'pick' || ((e.kind === 'seal' || e.kind === 'show') && (e.data._ === 'line' || e.data._ === 'vote')))) &&
    bonds.every(h => !Object.keys(h.lines).length && !Object.keys(h.votes).length && h.pot === 0) && calls.line - linesBefore <= 6 * 3 && calls.pick === picksBefore, JSON.stringify({ lines: calls.line - linesBefore, picks: calls.pick - picksBefore }));
  check('M: each joining hand is three sealed moves a seat: a word, the table\'s eye, a join', bonds.every(h => ['word', 'eye', 'bond'].every(k => h.steps[k] && h.steps[k].shown) && !h.steps.line && !h.steps.vote));
  check('M: every seat joins, the seats whose words are out too: nine joins a hand, never one\'s own word, always a word still standing', bonds.every(h => Object.keys(h.bonds).length === 9 && h.joins === 9 &&
    Object.keys(h.bonds).every(k => h.bonds[k] !== Number(k) && h.ring.includes(h.bonds[k]))), JSON.stringify(bonds.map(h => h.bonds)));
  const h1 = bonds[0], h2 = bonds[1];
  check('M: jetty and Jetties match in hand one and are out; Tess and Ugo are told so, and each still names one standing word, which counts', h1.out[sT] && h1.out[sU] && h1.bonds[sT] && h1.bonds[sU] &&
    [tess, ugo].every(p => p.saw.joinAsk[1] === 'Your word is out this hand. Choose one word still standing: it counts as a join.'), JSON.stringify([tess.saw.joinAsk, ugo.saw.joinAsk]));
  check('M: a seat whose word stands is asked to join it: "Join your word, hearth, to one other word.", and the page says once how the joins pay', host.saw.joinAsk[1] === 'Join your word, hearth, to one other word.' && host.saw.joinNote && tess.saw.joinNote, JSON.stringify(host.saw.joinAsk));
  check('M: nobody can join their own word, by its tile or on the table', [host, tess, ugo].every(p => p.saw.joinOwn === true));
  check('M: a word can be joined on the table itself: a tap on its card chooses it, as its tile does', host.saw.cardJoin === true);
  // the pair in hand two
  const pairOT = h2.pairs.find(pr => pr.includes(sO) && pr.includes(sT));
  check('M: in hand two Orla joins grate to bellows and Tess joins bellows to grate: a pair, each paid 2 more than her joins', !!pairOT && h2.bonds[sO] === sT && h2.bonds[sT] === sO && h2.bondChips[sO] === (h2.joined[sO] || 0) + 2 && h2.bondChips[sT] === (h2.joined[sT] || 0) + 2, JSON.stringify({ pairs: h2.pairs, bonds: h2.bonds, chips: h2.bondChips }));
  // settling, against the law's own rules, worked out again here
  check('M: each joining hand is settled by the joins alone: 1 chip a join received, 2 more to each of a pair; the word joined most wins (a pair first on a tie, then the card turned first) and is the next zero with no choosing', bonds.every((h, k) => {
    const order = Z.flipOrder(h), paired = new Set(h.pairs.flat());
    const top = h.ring.slice().sort((a, b) => ((h.joined[b] || 0) - (h.joined[a] || 0)) || ((paired.has(b) ? 1 : 0) - (paired.has(a) ? 1 : 0)) || (order.indexOf(a) - order.indexOf(b)))[0];
    return h.winners.length === 1 && h.winners[0] === top && h.pick === top && h.chosenChips === 2 && t.hands[k + 1].place === h.place + top && t.hands[k + 1].zero === h.words[top] &&
      h.ring.every(s => (h.bondChips[s] || 0) === (h.joined[s] || 0) + (paired.has(s) ? 2 : 0)) && h.voice.seat === top && h.voice.other === (h.bonds[top] || 0) && h.voice.text === h.words[top] + ' with ' + h.words[h.bonds[top]];
  }), JSON.stringify(bonds.map(h => [h.winners, h.joined, h.pairs, h.voice])));
  const book = Z.chipsBook(t), seats = Object.keys(t.roster).map(Number).sort((a, b) => a - b);
  const sum = k => seats.reduce((a, s) => a + book[s][k], 0);
  check('M: chips add up: 10 a seat, the word chips, the joins and the thread, all from the bank; the last hand\'s pot only changes hands', seats.every(s => book[s].total === 10 + book[s].words + book[s].bonds + book[s].sentences) &&
    seats.reduce((a, s) => a + t.chips[s], 0) === 90 + sum('words') + sum('bonds') + sum('thread') && sum('bonds') === bonds.reduce((a, h) => a + h.joins + 2 * 2 * h.pairs.length, 0), JSON.stringify({ words: sum('words'), bonds: sum('bonds'), thread: sum('thread') }));
  // the tree
  const tree = beach.blocks.zero;
  check('M: each joined place carries its voice in the tree: the word joined most with its other half, signed by both writers ("grate with bellows (Orla and Tess, joined by 3 of 9)")', bonds.every(h => {
    const n = Z.nodeAt(tree, h.place), v = Z.readPlace(n).voice;
    return Z.textOf(n) === Z.placeAfter(h, nm)._ && v === h.voice.text + ' (' + h.voice.by.map(nm).join(' and ') + ', joined by ' + h.voice.n + ' of 9)' && / with /.test(h.voice.text);
  }), bonds.map(h => Z.textOf(Z.nodeAt(tree, h.place))).join(' | '));
  check('M: and the last place carries its winning sentence, as in the other game; surviving words sit in their seats, knocked-out seats stay empty', Z.textOf(Z.nodeAt(tree, last.place)) === Z.placeAfter(last, nm)._ && / votes? (each )?of /.test(Z.textOf(Z.nodeAt(tree, last.place))) &&
    t.hands.every(h => h.ring.every(s => s === h.pick ? Z.readPlace(Z.nodeAt(tree, h.place + s)).word === h.words[s] : Z.textOf(Z.nodeAt(tree, h.place + s)) === h.words[s] + ' · ' + nm(s)) && Object.keys(h.out).every(s => Z.nodeAt(tree, h.place + s) == null)),
    JSON.stringify({ last: Z.textOf(Z.nodeAt(tree, last.place)), want: Z.placeAfter(last, nm)._, bad: t.hands.map(h => [h.place, h.ring.filter(s => !(s === h.pick ? Z.readPlace(Z.nodeAt(tree, h.place + s)).word === h.words[s] : Z.textOf(Z.nodeAt(tree, h.place + s)) === h.words[s] + ' · ' + nm(s))), Object.keys(h.out).filter(s => Z.nodeAt(tree, h.place + s) != null)]) }));
  // what the table showed when each joining hand was settled
  const seen = [1, 2, 3].map(n => host.saw.joined && host.saw.joined[n]);
  const rowsWant = h => h.ring.slice().sort((a, b) => ((h.joined[b] || 0) - (h.joined[a] || 0)) || (a - b)).map(s => {
    const from = Object.keys(h.bonds).map(Number).filter(x => h.bonds[x] === s).sort((a, b) => a - b);
    return { seat: s, l: h.words[s], by: nm(s) + ' · joined by ' + (h.joined[s] || 0) + (h.bonds[s] ? ' · joined to ' + h.words[h.bonds[s]] : '') + (h.bondChips[s] ? ' · +' + h.bondChips[s] : ''),
      whys: from.map(x => nm(x) + (h.ring.includes(x) ? ', with ' + h.words[x] : '') + (h.whys[x] ? ': ' + (nm(x) === 'Poet' ? 'this sentence keeps the words together' : h.whys[x]) : '')), won: s === h.voice.seat };
  });
  const cap = w => w.charAt(0).toUpperCase() + w.slice(1);
  const names = list => list.length <= 1 ? list.join('') : list.slice(0, -1).join(', ') + ' and ' + list[list.length - 1];
  // the headline, and on a tie how it was settled: a word in a pair first, then the card turned first
  const headWant = h => {
    const v = h.voice, top = cap(h.words[v.seat]), paired = x => h.pairs.some(pr => pr.includes(x));
    const level = h.ring.filter(x => x !== v.seat && (h.joined[x] || 0) === v.n);
    return !level.length ? top + ' was joined most, by ' + v.n + ' of 9. It goes one level deeper.'
      : cap(names([h.words[v.seat]].concat(level.map(x => h.words[x])))) + ' were each joined by ' + v.n + ' of 9. ' + top + (paired(v.seat) && !level.some(paired) ? ' is one of a pair' : ' was the card turned first') + ', so it goes one level deeper.';
  };
  check('M: when a joining hand is settled the table says which word was joined most and that it goes deeper (and on a tie, how it was settled), with no button to press: the next hand is dealt by itself', seen.every((x, k) => x && x.head === headWant(bonds[k]) &&
    x.dealing && !x.buttons.length && /the voice$/.test(x.phase) && x.centre === bonds[k].voice.text && x.pot === cap(bonds[k].words[bonds[k].voice.seat]) + ' goes deeper'), JSON.stringify(seen.map(x => x && [x.head, x.buttons, x.centre, x.pot])));
  check('M: and lists every standing word, the most joined first, with its writer, its joins, what it was joined to, its chips, and who joined it and why', seen.every((x, k) => x && JSON.stringify(x.rows) === JSON.stringify(rowsWant(bonds[k]))),
    JSON.stringify((seen.find((x, k) => !x || JSON.stringify(x.rows) !== JSON.stringify(rowsWant(bonds[k]))) || {}).rows || '').slice(0, 500));
  check('M: a pair is said plainly ("Grate and bellows chose each other: Orla and Tess, 2 more chips each.") and shown on both cards', seen.every((x, k) => x && JSON.stringify(x.pairs) === JSON.stringify(bonds[k].pairs.map(pr => cap(bonds[k].words[pr[0]]) + ' and ' + bonds[k].words[pr[1]] + ' chose each other: ' + nm(pr[0]) + ' and ' + nm(pr[1]) + ', 2 more chips each.')) &&
    x.cards.every(c => { const s = seatOf(t, c.who), h = bonds[k], pr = h.pairs.find(q => q.includes(s)); return !h.ring.includes(s) ? !c.earn.length && !c.paired
      : JSON.stringify(c.earn) === JSON.stringify([].concat(h.joined[s] ? ['joined by ' + h.joined[s]] : [], pr ? ['with ' + h.words[pr[0] === s ? pr[1] : pr[0]]] : [])) && c.paired === !!pr && c.win === (s === h.voice.seat); })) && seen[1].pairs.length >= 1,
    JSON.stringify(seen[1] && [seen[1].pairs, seen[1].cards]).slice(0, 500));
  // the computer players
  check('M: the computer players join through Claude, before any person can: asked once a seat a hand, by seat and word only, with no name anywhere', calls.bond - bondsBefore === 18 && await computersFirstAt(beach, code, 'bond') &&
    calls.bondPrompts.slice(-18).every(u => !['Orla', 'Tess', 'Ugo'].some(n => u.includes(n))) && !calls.badWords.length, (calls.bond - bondsBefore) + ' asked; ' + calls.badWords.slice(0, 3).join(','));
  check('M: a computer player\'s reason for its join is kept beside it and shown in the page\'s plain words', bonds.every(h => seats.filter(s => Z.isComputer(t, s)).every(s => h.whys[s])) && seen.some(x => x.rows.some(r => r.whys.some(w => /: they belong together, to a /.test(w)))) &&
    (!seats.some(s => nm(s) === 'Poet') || seen.some(x => x.rows.some(r => r.whys.some(w => /^Poet(, with \S+)?: this sentence keeps the words together$/.test(w))))));
  sayChecks('M', t, host, ['Orla', 'Tess', 'Ugo'], calls.say - saysBefore);
  // the last hand, and the end
  const sofar = host.saw.sofar && host.saw.sofar[4];
  check('M: the last hand is a sentence: the turn shows the poem so far, the three pairs, and the thread; Orla picks up a word of a pair and is paid for it', !!sofar && sofar.hint && JSON.stringify(sofar.lines) === JSON.stringify(bonds.map(h => h.voice.text)) &&
    (!host.saw.picked || (!!last.thread[sO] && Z.same(last.thread[sO], host.saw.picked) && bonds.some(h => h.voice.text.split(' with ').some(w => Z.same(w, last.thread[sO]))))) && Object.keys(last.votes).length === 9, JSON.stringify({ sofar, picked: host.saw.picked, thread: last.thread }));
  check('M: the last hand\'s computer players write sentences and vote as in the other game', calls.line - linesBefore >= last.ring.filter(s => Z.isComputer(t, s)).length && calls.vote - votesBefore === 6);
  await host.page.waitForSelector('#e-poem .pline');
  const card = await host.page.evaluate(() => ({ words: Array.from(document.querySelectorAll('#e-poem .pword')).map(x => x.textContent), lines: Array.from(document.querySelectorAll('#e-poem .pline')).map(x => x.textContent), by: Array.from(document.querySelectorAll('#e-poem .pby')).map(x => x.textContent),
    heads: Array.from(document.querySelectorAll('#e-poem .book thead th')).map(x => x.textContent), rows: Array.from(document.querySelectorAll('#e-poem .book tbody tr')).map(r => Array.from(r.children).map(c => c.textContent)),
    titles: Array.from(document.querySelectorAll('#e-poem .titles li')).map(li => Array.from(li.children).map(c => c.textContent)) }));
  const poem = Z.poem(t);
  check('M: the poem card reads as three pairs and one sentence, each pair signed by both writers', JSON.stringify(card.lines) === JSON.stringify(poem.flatMap(p => p.lines.map(l => l.line))) && JSON.stringify(card.by) === JSON.stringify(poem.flatMap(p => p.lines.map(l => l.name))) &&
    card.lines.slice(0, 3).every(l => / with /.test(l)) && card.by.slice(0, 3).every(b => / and /.test(b)) && JSON.stringify(card.words) === JSON.stringify(t.hands.map(h => h.zero)), JSON.stringify(card.lines));
  const signedN = n => n < 0 ? '−' + (-n) : String(n);
  check('M: the end card lists each player\'s chips from words, from joins and from sentences', JSON.stringify(card.heads) === JSON.stringify(['', 'words', 'joins', 'sentences', 'chips']) &&
    JSON.stringify(card.rows) === JSON.stringify(seats.map(s => [nm(s), String(book[s].words), String(book[s].bonds), signedN(book[s].sentences), String(book[s].total)])), JSON.stringify(card.rows.slice(0, 2)));
  const wantTitles = Z.titles(t).map(x => [x.title, x.names.length <= 1 ? x.names.join('') : x.names.slice(0, -1).join(', ') + ' and ' + x.names[x.names.length - 1], x.note]);
  check('M: and the titles earned, with Most joined among those a bond table can earn', JSON.stringify(card.titles) === JSON.stringify(wantTitles) && wantTitles.every(x => ['Boldest', 'Most original', 'Most joined', 'Kept the thread'].includes(x[0])), JSON.stringify(card.titles));
  // What this game shows, at the end
  await host.page.waitForSelector('#e-shows .look-shows');
  const g = L.tableGame(t);
  const shows = await host.page.evaluate(() => ({ heads: Array.from(document.querySelectorAll('#e-shows .look-h')).map(x => x.textContent), take: (document.querySelector('#e-shows .look-sec[data-reading="joins"] .look-take') || {}).textContent,
    said: Array.from(document.querySelectorAll('#e-shows .joins-said')).map(x => x.textContent), items: Array.from(document.querySelectorAll('#e-shows .look-list.joins')).map(ul => Array.from(ul.children).map(li => li.textContent)),
    chips: Array.from(document.querySelectorAll('#e-shows .look-table.chips tbody tr')).map(r => Array.from(r.children).map(c => c.textContent)), chipHeads: Array.from(document.querySelectorAll('#e-shows .look-table.chips thead th')).map(x => x.textContent) }));
  check('M: What this game shows has a reading of its own for a bond table, Who joined whom, after the voting web; and its chips are from words, joins and sentences', JSON.stringify(shows.heads.slice(0, 2)) === JSON.stringify(['Who voted for whom', 'Who joined whom']) && shows.heads.includes('Chips from words, joins and sentences') &&
    shows.take === L.takes(g).joins.text && /over 3 hands of joining\.$/.test(shows.take) && JSON.stringify(shows.chipHeads) === JSON.stringify(['', 'words', 'joins', 'sentences', 'chips']) &&
    JSON.stringify(shows.chips) === JSON.stringify(g.book.map(b => [b.name, String(b.words), String(b.bonds), signedN(b.sentences), String(b.total)])), JSON.stringify([shows.heads.slice(0, 3), shows.take]));
  check('M: it gives each hand of joining: the word joined most, every standing word with who joined it, and the pairs', JSON.stringify(shows.said) === JSON.stringify(g.joins.map(j => 'Under ' + j.place + ': ' + j.voice + ' (' + names(j.by) + '), joined by ' + j.n + ' of ' + j.m + '.')) &&
    JSON.stringify(shows.items) === JSON.stringify(g.joins.map(j => j.rows.map(r => r.word + ' (' + r.name + ')' + (r.from.length ? ': joined by ' + names(r.from.map(f => f.name + (f.word ? ', with ' + f.word : ''))) : ': joined by nobody'))
      .concat(j.pairs.map(pr => pr.words.join(' and ') + ' chose each other (' + names(pr.names) + ')')))), JSON.stringify(shows.items[1]).slice(0, 400));
  check('M: no screen said ring, holds or line', !seenBanned.length, seenBanned.slice(0, 3).join(' / '));
  for (const [who, p] of [['the host', host], ['Tess', tess], ['Ugo', ugo]]) {
    await flipChecks('M, ' + who, p.page, t, 1, { steps: 2 });
    check('M, ' + who + ': no page errors', !p.errors.length, p.errors.join(' / '));
  }
  check('M: the table closed after the game', t.closed);
  await Promise.all([host, tess, ugo].map(p => p.ctx.close()));
}

// ---- run ----------------------------------------------------------------------------------
const { server, beach, port } = await serve(0);
const base = `http://localhost:${port}/zero.html?beach=http://localhost:${port}&fast=1`;
const browser = await chromium.launch();
try {
  if (which.includes('A')) await tableA(browser, base, beach);
  if (which.includes('B')) await tableB(browser, base, beach);
  if (which.includes('C')) await tableC(browser, base, beach);
  if (which.includes('D')) await tableD(browser, base, beach);
  if (which.includes('E')) await tableE(browser, base, beach);
  if (which.includes('F')) await tableF(browser, base, beach);
  if (which.includes('G')) await tableG(browser, base, beach);
  if (which.includes('I')) await tableI(browser, base, beach);
  if (which.includes('J')) await tableJ(browser, base, beach);
  if (which.includes('L')) await tableL(browser, base, beach);
  if (which.includes('M')) await tableM(browser, base, beach);
  if (which.includes('H')) await tableH(browser, base, beach);
  if (which.includes('K')) await tableK(browser, base, beach);
} catch (e) {
  check('the run finished', false, e.stack || String(e));
  // what every phone still open was showing when it stopped
  for (const ctx of browser.contexts()) for (const pg of ctx.pages()) {
    console.log('    phone:', JSON.stringify(await pg.evaluate(() => ({
      at: location.search, screen: ['lobby', 'invited', 'waiting', 'table', 'end', 'trailview', 'look', 'revote'].filter(id => !document.getElementById(id).hidden).join(','),
      note: document.getElementById('lobby-note').textContent, invited: document.getElementById('i-error').textContent, error: document.getElementById('t-error').textContent,
      who: document.getElementById('f-who').textContent, door: (document.querySelector('.door-sheet') || { innerText: '' }).innerText.replace(/\s+/g, ' ').slice(0, 300), kept: localStorage.getItem('zero.table')
    })).catch(() => 'gone')));
  }
  // what the room held when it stopped
  const all = Z.entriesIn(beach.blocks['pool:zero'], '', floorOf(beach.blocks['pool:zero'])).sort(Z.byAddr);
  all.slice(-25).forEach(x => console.log('   ', x.addr, x.kind, x.hand, x.who, JSON.stringify(x.data).slice(0, 160)));
} finally {
  await browser.close();
  server.close();
}
if (hostSeats.length >= 4) check('across the tables of this run, the host was not always dealt the same seat (seats ' + hostSeats.join(', ') + ')', new Set(hostSeats).size > 1);
const failed = results.filter(r => !r.ok);
console.log(`\n${results.length - failed.length} of ${results.length} checks pass.`);
process.exit(failed.length ? 1 : 0);
