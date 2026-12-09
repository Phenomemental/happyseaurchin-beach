#!/usr/bin/env node
// family-checks.mjs — the checker for Matthew's family of birds, run on a timer by
// .github/workflows/family-checks.yml, or by hand: node checker/family-checks.mjs
//
// Asked for by Matthew, 6 December 2026 ("count the mistakes ... a program that runs"), after a day
// of mistakes no one caught in time. It is the program half of the five checks in the family law,
// family:Phenomemental 2.6: every bird ends its check-in in now:<bird> with a CHECKS tail,
//   CHECKS who=<handle> · read=yes · wrote=<n> · readback=<k>/<n> · at: <block> <address>; ...
// and every session working as Matthew ends its CLOSED line on his desk (shell:Phenomemental 5.3x)
// the same way (shell:Phenomemental 5.95). The checker does not take those lines' word for it: it
// reads every address a line names and scores the run out of 5:
//   who    the tail names the bird whose now it stands in (Phenomemental for a desk line)
//   read   read=yes
//   back   readback k of n, with k equal to n
//   beach  as many addresses listed as writes claimed, and something stands at every one
//   heart  the check-in carries its heart line (desk lines are not asked for one, and pass)
// A desk line still OPEN more than a day after it was appended is flagged once, as desk-open@<address>.
// A desk line with no stamp (the beach stamps an append; a line written by hand may carry none) is not
// passed over: closed without checks it fails, since nothing shows it predates them; still OPEN, the
// checker notes when it first saw it (desk-unstamped@<address>) and counts its day from then.
// It is a report, never a gate (as index-check is in pscale-beach): it reads the beach only, changes
// nothing a bird or a session wrote, and runs no wake. It writes one line per run it has not scored
// before, and one line saying it ran, to its own block, family-checks, latched with its own key
// (CHECKER_KEY), which opens nothing else. Without CHECKER_KEY it only prints what it would write.
//
// Env: BEACH (default https://beach.happyseaurchin.com), CHECKER_KEY, WAKES_PAUSED ('true' skips the
// missed-wake check), DRY ('1' never writes). Exit 0 when it ran, whatever it found; 1 when the beach
// could not be read or a write was refused, so the job shows red and a silent checker cannot happen.

const BEACH = (process.env.BEACH || 'https://beach.happyseaurchin.com').replace(/\/+$/, '');
const OUT = 'family-checks';
const BIRDS = ['Ada', 'Dorylus', 'sandpiper', 'tidewright', 'dunlin', 'plover', 'curlew', 'redshank'];
const WAKE_DAYS = [1, 3, 5]; // Monday, Wednesday, Friday (bird-wakes in the Phenomemental Project)
const CHECKS_FROM = Date.parse('2026-12-06T18:45:00Z'); // desk lines closed after this owe their checks
// the wakes run at night (Matthew, 6 Dec: Ada 1:00 to dunlin 2:45 UK); a wake day with no check-in
// by this hour (UTC) is a missed wake, and the timer runs just after it
const MISSED_AFTER_UTC = 4;
const DESK_RUNGS = ['5.3', '5.4', '5.5', '5.6', '5.7', '5.8']; // the desk's rungs from 6 Dec, each read in turn
// a desk line still OPEN this long after it was appended is flagged (Matthew, 7 Dec: desk 5.39 was left
// OPEN overnight after its work was done, mistakes:Phenomemental 15)
const OPEN_TOO_LONG_MS = 24 * 60 * 60 * 1000;

export const fetcher = { get: null, post: null };

async function httpGet(block, spindle) {
  const q = new URLSearchParams({ block });
  if (spindle) q.set('spindle', spindle);
  const r = await fetch(`${BEACH}/.well-known/pscale-beach?${q}`);
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(`read ${block}${spindle ? ' ' + spindle : ''}: HTTP ${r.status}`);
  return r.json();
}
async function httpPost(body) {
  const r = await fetch(`${BEACH}/.well-known/pscale-beach?block=${encodeURIComponent(body.block)}`, {
    method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(body),
  });
  const text = await r.text();
  if (!r.ok) throw new Error(`write ${body.block}: HTTP ${r.status} ${text.slice(0, 200)}`);
  return text;
}
const get = (b, s) => (fetcher.get || httpGet)(b, s);
const post = (body) => (fetcher.post || httpPost)(body);

// every string in a block with the digits that reach it ('_' as 0), as the page reads them
export function lines(node, digits = '', out = []) {
  if (typeof node === 'string') { out.push({ d: digits, t: node }); return out; }
  if (!node || typeof node !== 'object') return out;
  const keys = Object.keys(node).filter((k) => /^[1-9]$/.test(k)).sort();
  if ('_' in node) {
    const v = node._;
    if (typeof v === 'string') out.push({ d: digits, t: v }); else lines(v, digits + '0', out);
  }
  for (const k of keys) lines(node[k], digits + k, out);
  return out;
}

export function parseChecks(line) {
  const m = /CHECKS\s+who=(\S+)\s*·\s*read=(\w+)\s*·\s*wrote=(\d+)\s*·\s*readback=(\d+)\s*\/\s*(\d+)(?:\s*·\s*at:\s*(.*))?/i.exec(line || '');
  if (!m) return null;
  const at = (m[6] || '').replace(/\s*·\s*\d{4}-\d\d-\d\dT.*$/, '').split(';').map((s) => s.trim().replace(/[.\s]+$/, '')).filter(Boolean)
    .map((s) => { const i = s.lastIndexOf(' '); return i > 0 ? { block: s.slice(0, i).trim(), addr: s.slice(i + 1).trim() } : { block: s, addr: '' }; });
  return { who: m[1].replace(/[·,;]+$/, ''), read: /^yes$/i.test(m[2]), wrote: +m[3], k: +m[4], n: +m[5], at };
}
export const heartOf = (line) => { const m = /\bHeart:\s*(.*?)(?=\s*CHECKS\b|$)/i.exec(line || ''); return m ? m[1].trim() : ''; };

// something stands at an address: a line of words there, or a node whose own line is words
function stands(node) {
  if (typeof node === 'string') return node.trim() !== '';
  if (node && typeof node === 'object') return stands(node._) || Object.keys(node).some((k) => /^[1-9]$/.test(k) && stands(node[k]));
  return false;
}
async function verify(at) {
  for (const x of at) {
    if (!x.addr || !/^[\w:.-]+$/.test(x.block) || !/^[\d.,]+$/.test(x.addr)) { x.ok = false; x.why = 'not an address'; continue; }
    try { x.ok = stands(await get(x.block, x.addr)); if (!x.ok) x.why = 'nothing stands there'; } catch (e) { x.ok = false; x.why = 'could not be read'; }
  }
}

export async function scoreRun(who, line, c, asksHeart = true) {
  await verify(c.at);
  const steps = {
    who: c.who === who, read: c.read, back: c.k === c.n,
    beach: c.at.length === c.wrote && c.at.every((x) => x.ok),
    heart: asksHeart ? !!heartOf(line) : true,
  };
  const failed = [];
  if (!steps.who) failed.push(`who: says ${c.who}`);
  if (!steps.read) failed.push('read: not read first');
  if (!steps.back) failed.push(`back: ${c.k} of ${c.n}`);
  if (c.at.length !== c.wrote) failed.push(`beach: claims ${c.wrote} writes, names ${c.at.length}`);
  for (const x of c.at) if (!x.ok) failed.push(`beach: ${x.block} ${x.addr}, ${x.why}`);
  if (!steps.heart) failed.push('heart: no heart line');
  return { steps, score: Object.values(steps).filter(Boolean).length, failed };
}

const mark = (ok) => (ok ? '✓' : '✗');
export const lineFor = (key, s) =>
  `${key} · score ${s.score}/5 · who ${mark(s.steps.who)} · read ${mark(s.steps.read)} · back ${mark(s.steps.back)} · beach ${mark(s.steps.beach)} · heart ${mark(s.steps.heart)}` +
  (s.failed.length ? ` · failed: ${s.failed.join('; ')}` : '');

const londonDay = (ms) => new Intl.DateTimeFormat('en-GB', { timeZone: 'Europe/London', year: 'numeric', month: '2-digit', day: '2-digit', weekday: 'short' }).format(new Date(ms));
// the sundial's day address (sundial: year, season, month in season, week, day in week), ten digits with beat 00
export function dayAddr(ms) {
  const w = new Date(ms), y = w.getUTCFullYear(), m = w.getUTCMonth(), dom = w.getUTCDate();
  return `${y}${Math.floor(m / 3) + 1}${(m % 3) + 1}${Math.floor((dom - 1) / 7) + 1}${((dom - 1) % 7) + 1}00`;
}

// the stamp the beach put on a desk line when it was appended (its 3), or 0 when it carries none
function stampOf(desk, rung, addr) {
  const node = desk && typeof desk === 'object' ? desk[addr.slice(rung.length)] : null;
  const t = node && typeof node === 'object' && typeof node['3'] === 'string' ? Date.parse(node['3']) : NaN;
  return Number.isFinite(t) ? t : 0;
}

export async function run(now = Date.now()) {
  const KEY = process.env.CHECKER_KEY || '', DRY = process.env.DRY === '1' || !KEY, PAUSED = process.env.WAKES_PAUSED === 'true';
  const out = [], seen = new Set(), said = new Map();
  const prior = await get(OUT);
  for (const l of lines(prior || {})) { const m = /^(\S+@[\d.]+)\s·/.exec(l.t); if (m) { seen.add(m[1]); said.set(m[1], l.t); } }

  let scored = 0, failures = 0, missed = 0, openTooLong = 0;
  for (const h of BIRDS) {
    const blk = await get(`now:${h}`);
    const runs = lines(blk || {}).filter((l) => l.d && /CHECKS\s+who=/i.test(l.t));
    for (const r of runs) {
      const addr = r.d.padEnd(10, '0').slice(0, 10), key = `${h}@${addr}`;
      if (seen.has(key)) continue;
      const c = parseChecks(r.t); if (!c) continue;
      const s = await scoreRun(h, r.t, c, true);
      out.push(lineFor(key, s)); scored++; failures += s.failed.length;
    }
    // a wake day past MISSED_AFTER_UTC with no check-in at today: missed (only while the wakes run)
    const t = new Date(now), wd = t.getUTCDay();
    if (!PAUSED && WAKE_DAYS.includes(wd) && t.getUTCHours() >= MISSED_AFTER_UTC) {
      const today = dayAddr(now).slice(0, 8);
      const any = lines(blk || {}).some((l) => l.d && l.d.padEnd(10, '0').slice(0, 8) === today && l.t.trim());
      const key = `${h}@${today}00`;
      if (!any && !seen.has(key)) { out.push(`${key} · score 0/5 · missed: no check-in at today (${londonDay(now)})`); missed++; }
    }
  }

  // sessions working as Matthew: CLOSED lines on every rung of his desk from 6 Dec (5.3, then 5.4 ...)
  for (const rung of DESK_RUNGS) {
    const desk = await get('shell:Phenomemental', rung);
    if (!desk) continue;
    const at = new RegExp(`^${rung.replace('.', '\\.')}\\d$`);
    for (const l of lines(desk, rung)) {
      if (at.test(l.d) && /^OPEN\b/.test(l.t) && typeof desk === 'object') {
        // a line still OPEN a day after it was appended: its work is done or stalled, and nobody says which
        const key = `desk-open@${l.d}`, firstKey = `desk-unstamped@${l.d}`;
        let stamp = stampOf(desk, rung, l.d);
        if (!stamp) {
          // no stamp: its day runs from when the checker first saw it OPEN
          const m = /first seen OPEN (\S+)/.exec(said.get(firstKey) || '');
          if (m) stamp = Date.parse(m[1]) || 0;
          else if (!seen.has(firstKey)) { out.push(`${firstKey} · no stamp · first seen OPEN ${new Date(now).toISOString()}`); seen.add(firstKey); }
        }
        if (!seen.has(key) && stamp && now - stamp > OPEN_TOO_LONG_MS) {
          out.push(`${key} · score 0/5 · failed: still OPEN ${Math.floor((now - stamp) / 3600000)} hours after it was appended (close it, or say what it waits on)`);
          failures++; openTooLong++;
        }
        continue;
      }
      if (!at.test(l.d) || !/^CLOSED\b/.test(l.t)) continue;
      const key = `desk@${l.d}`;
      if (seen.has(key)) continue;
      const c = parseChecks(l.t);
      if (c) { const s = await scoreRun('Phenomemental', l.t, c, false); out.push(lineFor(key, s)); scored++; failures += s.failed.length; }
      else if (typeof desk === 'object') {
        // a line with no stamp cannot show it predates the checks, so it owes them like any other
        const stamp = stampOf(desk, rung, l.d);
        if (!stamp || stamp >= CHECKS_FROM) {
          out.push(`${key} · score 0/5 · failed: closed without its checks${stamp ? '' : ' (and it carries no stamp)'}`); failures++;
        }
      }
    }
  }

  out.push(`RAN ${new Date(now).toISOString()} · new runs scored: ${scored} · failures: ${failures}${PAUSED ? ' · wakes paused' : ` · missed check-ins: ${missed}`} · desk lines open past a day: ${openTooLong}`);
  for (const line of out) {
    console.log(line);
    if (!DRY) await post({ block: OUT, append: true, content: line, secret: KEY });
  }
  if (DRY) console.log(KEY ? '(dry run: nothing written)' : '(no CHECKER_KEY: nothing written)');
  return out;
}

if (import.meta.url === `file://${process.argv[1]}`) {
  run().catch((e) => { console.error('The checker could not finish:', e.message); process.exit(1); });
}
