// node checker/family-checks.test.mjs — the checker against a beach held in memory, shaped as the
// real one answers (GET ?block=&spindle= gives the raw node; a missing block is null).
import assert from 'node:assert/strict';
import { fetcher, run, parseChecks, heartOf, dayAddr } from './family-checks.mjs';

const stamp = (iso) => iso;
const beach = {
  'now:plover': { 2: { _: { 2: { 6: { 4: { 3: { 1: { 6: {
    _: 'Seated myself, emptied his inbox. Open: nothing. Heart: the shore is clear. CHECKS who=plover · read=yes · wrote=2 · readback=2/2 · at: pool:tidewright 23; thread:plover 174.3',
    '3': stamp('2026-12-07T09:50:00Z'),
  } } } } } } } } },
  'now:Ada': { 2: { _: { 2: { 6: { 4: { 3: { 1: { 6: {
    _: 'Did a thing. Open: nothing. CHECKS who=plover · read=no · wrote=1 · readback=0/1 · at: pool:Ada 9',
  } } } } } } } } },
  'pool:tidewright': { 2: { 3: { _: 'plover to tidewright: 42 threads filed', 3: '2026-12-07T09:49:00Z' } } },
  'thread:plover': { 1: { 7: { 4: { 3: 'Inbox emptied · waits on Phenomemental' } } } },
  'shell:Phenomemental': { 5: { 3: {
    _: 'RUNG — from 6 December 2026. Lines appended beneath.',
    7: { _: 'CLOSED 18:31 — an older line, before the checks', 3: '2026-12-06T18:19:15Z' },
    8: { _: 'CLOSED 18:48 — this thread. CHECKS who=Phenomemental · read=yes · wrote=1 · readback=1/1 · at: family:Phenomemental 2.6', 3: '2026-12-06T18:34:58Z' },
    9: { _: 'CLOSED 19:10 — a later thread that forgot its checks', 3: '2026-12-06T19:10:00Z' },
  },
  4: {
    _: 'RUNG — from 6 December 2026, evening (5.3\'s nine taken). Lines appended beneath.',
    1: { _: 'CLOSED 20:48 — a thread on the next rung. CHECKS who=Phenomemental · read=yes · wrote=1 · readback=1/1 · at: family:Phenomemental 2.6', 3: '2026-12-06T20:40:00Z' },
    2: { _: 'OPEN 21:00 — still working', 3: '2026-12-06T21:00:00Z' },
    3: { _: 'OPEN 09:00 — left open after its work was done', 3: '2026-12-05T09:00:00Z' },
    4: 'CLOSED 21:30 — written by hand with no stamp, and no checks',
    5: 'OPEN 22:00 — written by hand with no stamp',
  } } },
  'family:Phenomemental': { 2: { _: 'THE LOOP', 6: { _: 'THE CHECKS' } } },
};
function walk(node, addr) {
  if (!addr) return node;
  const [int, frac = ''] = addr.split('.');
  // a floor-1 block reads '2.6' as 2 then 6; '174.3' as 1, 7, 4, 3 (digits in order, dot dropped)
  let n = node;
  for (const d of (int + frac)) { if (!n || typeof n !== 'object') return null; n = n[d]; }
  return n ?? null;
}
const written = [];
fetcher.get = async (block, spindle) => { const b = beach[block]; if (b == null) return null; return spindle ? walk(b, spindle) : b; };
fetcher.post = async (body) => { written.push(body); return '{"ok":true}'; };

assert.deepEqual(parseChecks('x CHECKS who=a · read=yes · wrote=1 · readback=1/1 · at: b:c 1.2'), { who: 'a', read: true, wrote: 1, k: 1, n: 1, at: [{ block: 'b:c', addr: '1.2' }] });
assert.equal(parseChecks('no tail'), null);
assert.equal(heartOf('Did. Heart: steady. CHECKS who=a'), 'steady.');
assert.equal(dayAddr(Date.parse('2026-12-06T12:00:00Z')), '2026431600');

process.env.WAKES_PAUSED = 'true';
const out = await run(Date.parse('2026-12-07T12:00:00Z'));
assert.ok(out.some((l) => l.startsWith('plover@2026431600 · score 5/5')), 'a good run scores 5');
const ada = out.find((l) => l.startsWith('Ada@'));
assert.ok(/score 0\/5/.test(ada) && /who: says plover/.test(ada) && /no heart line/.test(ada) && /pool:Ada 9, nothing stands there/.test(ada), 'a bad run names every failure');
assert.ok(out.some((l) => l.startsWith('desk@5.38 · score 5/5')), 'a desk line with its checks is scored');
assert.ok(out.some((l) => l.startsWith('desk@5.39 · score 0/5 · failed: closed without its checks')), 'a desk line closed without checks fails');
assert.ok(!out.some((l) => l.startsWith('desk@5.37')), 'lines from before the checks are left alone');
assert.ok(out.some((l) => l.startsWith('desk@5.41 · score 5/5')), 'the next rung of the desk is read too');
assert.ok(!out.some((l) => l.startsWith('desk@5.42')), 'an open desk line is not scored');
assert.ok(!out.some((l) => l.startsWith('desk-open@5.42')), 'a line open less than a day is not flagged');
assert.ok(out.some((l) => l.startsWith('desk-open@5.43 · score 0/5 · failed: still OPEN 51 hours')), 'a line open more than a day is flagged');
assert.ok(/desk lines open past a day: 1/.test(out.at(-1)), 'the run line counts open lines');
assert.ok(out.some((l) => l.startsWith('desk@5.44 · score 0/5 · failed: closed without its checks (and it carries no stamp)')), 'an unstamped closed line without checks fails');
assert.ok(out.some((l) => l.startsWith('desk-unstamped@5.45 · no stamp · first seen OPEN 2026-12-07T12:00:00.000Z')), 'an unstamped open line is noted when first seen');
assert.ok(!out.some((l) => l.startsWith('desk-open@5.45')), 'an unstamped open line is not flagged on first sight');
assert.ok(/^RAN /.test(out.at(-1)), 'every run says it ran');

// a second run scores nothing twice
// the checker's own block as the beach grows it: nine entries to a node, so more than nine nest a rung deeper
const pack = (ls) => Object.fromEntries(Array.from({ length: Math.ceil(ls.length / 9) }, (_, g) =>
  [String(g + 1), Object.fromEntries(ls.slice(g * 9, g * 9 + 9).map((l, i) => [String(i + 1), l]))]));
beach['family-checks'] = pack(out);
const again = await run(Date.parse('2026-12-07T12:30:00Z'));
assert.equal(again.length, 1, 'nothing scored twice: ' + again.join(' | '));

// a day after it was first seen, the unstamped line still OPEN is flagged, once
const later = await run(Date.parse('2026-12-08T13:00:00Z'));
assert.ok(later.some((l) => l.startsWith('desk-open@5.45 · score 0/5 · failed: still OPEN 25 hours')), 'an unstamped open line is flagged a day after first seen: ' + later.join(' | '));
beach['family-checks'] = pack([...out, ...later]);
const after = await run(Date.parse('2026-12-08T14:00:00Z'));
assert.ok(!after.some((l) => l.startsWith('desk-open@5.45')), 'flagged once only');

// with the wakes running (at night), a wake day past 04:00 UTC with no check-in today is a missed wake
process.env.WAKES_PAUSED = '';
const early = await run(Date.parse('2026-12-07T03:00:00Z'));
assert.ok(!early.some((l) => /missed/.test(l) && !l.startsWith('RAN')), 'no wake is missed before 04:00 UTC');
const live = await run(Date.parse('2026-12-07T04:30:00Z'));
assert.ok(live.some((l) => l.startsWith('Dorylus@2026431700 · score 0/5 · missed')), 'a missed wake is counted');
process.env.WAKES_PAUSED = 'true';
console.log('\nall checker tests passed');
