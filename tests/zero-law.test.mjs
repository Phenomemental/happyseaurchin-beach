// The law of Zero, checked without a page: node --test tests/zero-law.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
const require = createRequire(import.meta.url);
const Z = require('../zero-law.js');

test('one word, no spaces', () => {
  assert.equal(Z.oneWord('torch').ok, true);
  assert.equal(Z.oneWord(' Candle. ').word, 'Candle');
  assert.equal(Z.oneWord('two words').why, 'One word, no spaces');
  assert.equal(Z.oneWord('').ok, false);
  assert.equal(Z.oneWord('...').ok, false);
  assert.equal(Z.oneWord("night-light").word, 'night-light');
});

test('the flop matches after lower case and a simple singular (function:zero 2)', () => {
  assert.equal(Z.same('house', 'Houses'), true);
  assert.equal(Z.same('box', 'boxes'), true);
  assert.equal(Z.same('berry', 'berries'), true);
  assert.equal(Z.same('watch', 'watching'), false);
  assert.equal(Z.same('Snow', 'snow'), true);
  const f = Z.flop({ 1: 'snow', 2: 'fog', 3: 'Snow', 4: 'library', 5: 'houses', 6: 'house', 7: 'watching', 8: 'watch' });
  assert.deepEqual(Object.keys(f.out).map(Number).sort(), [1, 3, 5, 6]);
  assert.deepEqual(f.ring, [2, 4, 7, 8]);
});

test('the tree: open places, free tops, voices (the first game\'s own tree)', () => {
  const tree = {
    _: 'The tree of Zero',
    1: {
      _: 'Light — Small lights kept on so someone isn\'t alone. (Night nurse, 3 votes of 7)',
      1: 'torch · Child', 2: 'lighthouse · Sailor',
      5: { _: 'candle — What you light when you\'re waiting for someone. (Grandmother, 4 votes of 7)', 2: 'lantern · Sailor',
        8: { _: 'vigil — tied …', 3: { _: 'silence — The hush. (Night nurse, 2 votes of 6)', 1: 'library · Child' } } }
    }
  };
  const open = Z.openPlaces(tree).map(p => p.digits);
  assert.deepEqual(open, ['11', '12', '152', '15831']);
  assert.equal(Z.openPlaces(tree)[0].parent, 'Light');
  assert.deepEqual(Z.freeTops(tree), ['2', '3', '4', '5', '6', '7', '8', '9']);
  assert.equal(Z.at('1583'), '1.583');
  assert.equal(Z.at('2'), '2');
  assert.deepEqual(Z.trail(tree, '1583').map(x => x.word), ['Light', 'candle', 'vigil', 'silence']);
  assert.equal(Z.readPlace('torch · Child').by, 'Child');
});

test('entries are read from every rung of a supernested room, oldest first', () => {
  const room = {
    _: { _: 'The room', 1: { _: 'a', 1: 'x', 3: 't' }, 2: { _: 'b', 1: 'x', 3: 't' } },
    1: { 1: { _: 'c', 1: 'x', 3: 't' }, 2: { _: 'd', 1: 'x', 3: 't', 9: { _: 'word', 1: 'f'.repeat(64) } } }
  };
  const list = Z.entriesIn(room, '', 2).sort(Z.byAddr);
  assert.deepEqual(list.map(e => e.text), ['a', 'b', 'c', 'd']);
  assert.deepEqual(list.map(e => e.addr), ['01', '02', '11', '12']);
  assert.equal(list[3].data._, 'word');
  const node = Z.entriesIn(room['1'], '1', 2);
  assert.deepEqual(node.map(e => e.addr), ['11', '12']);
});

// ---- a whole table, written as the page writes it ----------------------------------
const CODE = 'LAMP 4';
function room() {
  let n = 0;
  const list = [];
  const add = (who, kind, hand, data, at = '11') => {
    n++;
    list.push({ addr: String(n).padStart(3, '0'), who, at: Z.at(at), stamp: '', code: CODE, kind, hand, data, text: kind });
  };
  return { list, add };
}
async function play(r, hand, step, moves, writerOf) {
  // moves: {seat: move}, {seat: [line, stake]} or, for a vote with its reason, {seat: [move, undefined, why]}
  const secrets = {};
  const bySeal = {};
  for (const [seat, mv] of Object.entries(moves)) {
    const move = Array.isArray(mv) ? mv[0] : mv, stake = Array.isArray(mv) ? mv[1] : undefined;
    const s = Z.salt();
    secrets[seat] = { move, stake, s, why: Array.isArray(mv) ? mv[2] : '' };
    const w = writerOf(Number(seat));
    (bySeal[w] = bySeal[w] || { _: step })[seat] = await Z.seal(CODE, hand, step, seat, move, stake, s);
  }
  for (const [w, d] of Object.entries(bySeal)) r.add(w, 'seal', hand, d);
  const byShow = {};
  for (const [seat, x] of Object.entries(secrets)) {
    const w = writerOf(Number(seat));
    const m = { _: String(x.move), 1: x.s };
    if (x.stake != null) m['2'] = String(x.stake);
    if (x.why) m['3'] = x.why;
    (byShow[w] = byShow[w] || { _: step })[seat] = m;
  }
  for (const [w, d] of Object.entries(byShow)) r.add(w, 'show', hand, d);
}

test('a hand: seats, flop, turn, showdown, a tie split, the pick and the next deal', async () => {
  const r = room();
  const names = ['Matthew', 'Child', 'Sailor', 'Poet', 'Engineer', 'Grandmother', 'Chef', 'Farmer', 'Night nurse'];
  r.add('Matthew', 'open', 0, { _: 'torch', 1: 'Matthew', 2: 'curious kind quiet', 3: '8', 4: names.slice(1).join(', ') });
  const roster = { _: 'torch' };
  names.forEach((nm, i) => { roster[String(i + 1)] = { _: nm, 1: i ? 'computer' : 'person' }; });
  r.add('Matthew', 'deal', 1, roster);
  const writer = s => 'Matthew';
  let t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'word');
  assert.equal(t.current.active.length, 9);

  await play(r, 1, 'word', { 1: 'flame', 2: 'dark', 3: 'beam', 4: 'wick', 5: 'Flames', 6: 'cave', 7: 'oil', 8: 'bedside', 9: 'shadow' }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'eye');
  assert.deepEqual(Object.keys(t.current.out).map(Number).sort(), [1, 5]);
  assert.deepEqual(t.current.survivors, [2, 3, 4, 6, 7, 8, 9]);
  assert.equal(t.current.steps.eye.need.length, 9);          // every seat may mark, the knocked-out too
  await play(r, 1, 'eye', { 1: '0', 2: '0', 3: '0', 4: '0', 5: '0', 6: '0', 7: '0', 8: '0', 9: '0' }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'line');
  assert.deepEqual(t.current.ring, [2, 3, 4, 6, 7, 8, 9]);

  await play(r, 1, 'line', { 2: ['A', 2], 3: ['B', 3], 4: ['C', 1], 6: ['D', 3], 7: ['E', 0], 8: ['F', 1], 9: ['G', 5] }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'vote');
  assert.equal(t.current.pot, 15);
  assert.equal(t.current.steps.vote.need.length, 9);

  // 3 and 6 tie on two votes each, at equal stakes: the earlier seal takes the odd chip
  await play(r, 1, 'vote', { 1: 3, 2: 3, 3: 6, 4: 6, 5: 9, 6: 2, 7: 4, 8: 2, 9: 8 }, writer);
  t = await Z.derive(r.list, CODE);
  const h = t.current;
  assert.deepEqual(h.winners.sort(), [2, 3, 6]);
  assert.equal(h.tally[3], 2);
  // stakes: 3 → 3, 6 → 3, 2 → 2; pot 15 split three ways, 5 each
  assert.equal(h.shares[3] + h.shares[6] + h.shares[2], 15);
  assert.equal(h.picker, 3);           // higher stake, then the earlier seal (all in one seal: lower seat)
  assert.equal(t.chips[9], 5);
  assert.equal(t.chips[3], 10 - 3 + 5);
  assert.equal(t.phase, 'voice');
  assert.match(Z.voiceText('torch', h, s => names[s - 1]), /^torch — tied, 2 votes each of 9: /);

  r.add('Matthew', 'pick', 1, { _: '4' });
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.pick, 4);
  assert.equal(Z.nextPlace(t.current), '114');
  const after = Z.placeAfter(t.current, s => names[s - 1]);
  assert.equal(after['4'], 'wick · Poet');
  assert.equal(after['1'], undefined);
  r.add('Matthew', 'deal', 2, { _: 'wick' }, '114');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'word');
  assert.equal(t.current.n, 2);
  assert.equal(t.current.active.length, 9);
});

test('a forged reveal is void; a late seat is gone on without; no ring deals again at the same zero', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'stone', 1: 'Ann', 2: '', 3: '0', 4: '' }, '2');
  r.add('Ben', 'sit', 0, { _: 'a b c' });
  r.add('Ann', 'deal', 1, { _: 'stone', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 3: { _: 'Cat', 1: 'person' } }, '2');
  const writer = s => ['Ann', 'Ben', 'Cat'][s - 1];
  // Cat never seals: the host goes on without her
  const sA = Z.salt(), sB = Z.salt();
  r.add('Ann', 'seal', 1, { _: 'word', 1: await Z.seal(CODE, 1, 'word', 1, 'rock', undefined, sA) }, '2');
  r.add('Ben', 'seal', 1, { _: 'word', 2: await Z.seal(CODE, 1, 'word', 2, 'Rocks', undefined, sB) }, '2');
  let t = await Z.derive(r.list, CODE);
  assert.deepEqual(Z.waitingSeal(t.current.steps.word), [3]);
  r.add('Ann', 'go', 1, { _: 'word', 1: 'seal', 2: '3' }, '2');
  // Ben shows a different word than he sealed: void
  r.add('Ann', 'show', 1, { _: 'word', 1: { _: 'rock', 1: sA } }, '2');
  r.add('Ben', 'show', 1, { _: 'word', 2: { _: 'pebble', 1: sB } }, '2');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.steps.word.shows[2].ok, false);
  assert.deepEqual(t.current.survivors, [1]);
  // the table's eye: Ann and Ben skip; Cat has gone, and the host goes on without her
  await play(r, 1, 'eye', { 1: '0', 2: '0' }, writer);
  r.add('Ann', 'go', 1, { _: 'eye', 1: 'seal', 2: '3' }, '2');
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.ring, [1]);
  // the lone sentence: Ann can vote for nobody else, so only Ben and Cat vote
  await play(r, 1, 'line', { 1: ['A stone remembers.', 4] }, writer);
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.steps.vote.need, [2, 3]);
});

test('the table\'s eye: a word marked by more than half the seats goes out; never one\'s own', async () => {
  const r = room();
  const names = ['Ann', 'Ben', 'Cat', 'Dev', 'Eve', 'Fin', 'Gus', 'Hal', 'Ivy'];
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann' }, '3');
  const roster = { _: 'sea' };
  names.forEach((nm, i) => { roster[String(i + 1)] = { _: nm, 1: 'person' }; });
  r.add('Ann', 'deal', 1, roster, '3');
  const writer = s => names[s - 1];
  await play(r, 1, 'word', { 1: 'wave', 2: 'shell', 3: 'gull', 4: 'tide', 5: 'salt', 6: 'Waves', 7: 'spreadsheet', 8: 'invoice', 9: 'foam' }, writer);
  let t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'eye');
  assert.deepEqual(t.current.survivors, [2, 3, 4, 5, 7, 8, 9]);
  // five of nine mark spreadsheet (more than half: out); two mark invoice (not more than half: stays);
  // spreadsheet's own seat marks itself (ignored); one marks wave, already matched out (ignored)
  await play(r, 1, 'eye', { 1: '7', 2: '7', 3: '7', 4: '7', 5: '7', 6: '8', 7: '7', 8: '1', 9: '8' }, writer);
  t = await Z.derive(r.list, CODE);
  const h = t.current;
  assert.equal(h.marked[7], 5);
  assert.equal(h.marked[8], 2);
  assert.equal(h.marks[7], undefined);
  assert.equal(h.marks[8], undefined);
  assert.equal(h.eyeOut[7], true);
  assert.equal(h.eyeOut[8], undefined);
  assert.deepEqual(h.ring, [2, 3, 4, 5, 8, 9]);
  assert.equal(t.phase, 'line');
  assert.deepEqual(h.steps.line.need, [2, 3, 4, 5, 8, 9]);
  // the seat sent out writes no sentence, but still votes, and stays empty in the tree
  await play(r, 1, 'line', { 2: ['a', 1], 3: ['b', 1], 4: ['c', 1], 5: ['d', 1], 8: ['e', 1], 9: ['f', 1] }, writer);
  t = await Z.derive(r.list, CODE);
  assert.ok(t.current.steps.vote.need.includes(7));
  await play(r, 1, 'vote', { 1: 2, 2: 3, 3: 2, 4: 2, 5: 2, 6: 2, 7: 2, 8: 2, 9: 2 }, writer);
  t = await Z.derive(r.list, CODE);
  const place = Z.placeAfter(t.current, s => names[s - 1]);
  assert.equal(place['7'], undefined);
  assert.equal(place['8'], 'invoice · Hal');
});

test('the eye can send out every word left: the hand has no sentences and is dealt again', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 3: { _: 'Cat', 1: 'person' } }, '3');
  const writer = s => ['Ann', 'Ben', 'Cat'][s - 1];
  await play(r, 1, 'word', { 1: 'wave', 2: 'waves', 3: 'tax' }, writer);
  await play(r, 1, 'eye', { 1: '3', 2: '3', 3: '0' }, writer);
  const t = await Z.derive(r.list, CODE);
  assert.equal(t.current.eyeOut[3], true);
  assert.equal(t.current.noRing, true);
  assert.equal(Z.nextPlace(t.current), '3');
});

test('every word knocked out: the hand counts and the next is dealt at the same zero', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'sea', 3: '0', 1: 'Ann' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' } }, '3');
  await play(r, 1, 'word', { 1: 'wave', 2: 'waves' }, s => ['Ann', 'Ben'][s - 1]);
  const t = await Z.derive(r.list, CODE);
  assert.equal(t.current.noRing, true);
  assert.equal(t.phase, 'done');
  assert.equal(Z.nextPlace(t.current), '3');
});

test('seals only count from the seat\'s own writer', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'sea', 3: '0', 1: 'Ann' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' } }, '3');
  r.add('Mallory', 'seal', 1, { _: 'word', 2: 'a'.repeat(64) }, '3');
  const t = await Z.derive(r.list, CODE);
  assert.deepEqual(Z.waitingSeal(t.current.steps.word), [1, 2]);
});

test('leaving before the deal frees the seat for the next to arrive', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye' }, '3');
  r.add('Ben', 'sit', 0, {});
  r.add('Ben', 'leave', 0, {});
  r.add('Cat', 'sit', 0, {});
  const t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.sits.map(x => x.name), ['Cat']);
  assert.equal(t.seats[2].name, 'Cat');
});

test('leaving during play: the seat sits out every move left, and the table does not wait', async () => {
  const r = room();
  const names = ['Ann', 'Ben', 'Cat', 'Dev'];
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 3: { _: 'Cat', 1: 'person' }, 4: { _: 'Dev', 1: 'person' } }, '3');
  const writer = s => names[s - 1];
  // Ben leaves before writing his word; the others' words complete the step without him
  r.add('Ben', 'leave', 0, {});
  r.add('Mallory', 'leave', 0, {});          // nobody of that name: nothing happens
  r.add('Ann', 'leave', 0, {});              // the host closes instead: a leave from the host does nothing
  await play(r, 1, 'word', { 1: 'wave', 3: 'gull', 4: 'tide' }, writer);
  let t = await Z.derive(r.list, CODE);
  assert.equal(t.gone[2], true);
  assert.equal(t.gone[1], undefined);
  assert.equal(t.phase, 'eye');
  assert.deepEqual(t.current.steps.eye.need, [1, 3, 4]);
  await play(r, 1, 'eye', { 1: '0', 3: '0', 4: '0' }, writer);
  await play(r, 1, 'line', { 1: ['a', 1], 3: ['b', 1], 4: ['c', 1] }, writer);
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.steps.vote.need, [1, 3, 4]);
  await play(r, 1, 'vote', { 1: 3, 3: 1, 4: 1 }, writer);
  r.add('Ann', 'pick', 1, { _: '1' }, '3');
  r.add('Ann', 'deal', 2, { _: 'wave' }, '31');
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.active, [1, 3, 4]);
  // Dev leaves after sealing his word but before it is shown: the step goes on without it
  const s1 = Z.salt(), s3 = Z.salt(), s4 = Z.salt();
  r.add('Ann', 'seal', 2, { _: 'word', 1: await Z.seal(CODE, 2, 'word', 1, 'foam', undefined, s1) }, '31');
  r.add('Cat', 'seal', 2, { _: 'word', 3: await Z.seal(CODE, 2, 'word', 3, 'spray', undefined, s3) }, '31');
  r.add('Dev', 'seal', 2, { _: 'word', 4: await Z.seal(CODE, 2, 'word', 4, 'crest', undefined, s4) }, '31');
  r.add('Ann', 'show', 2, { _: 'word', 1: { _: 'foam', 1: s1 } }, '31');
  r.add('Cat', 'show', 2, { _: 'word', 3: { _: 'spray', 1: s3 } }, '31');
  r.add('Dev', 'leave', 0, {});
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'eye');
  assert.deepEqual(t.current.survivors, [1, 3]);
  assert.deepEqual(t.current.steps.eye.need, [1, 3]);
});

test('word chips (function:zero 2.1): from the bank, 1 for each word left after the eye, 2 if never played, 2 more when chosen', async () => {
  const r = room();
  const names = ['Ann', 'Ben', 'Cat', 'Dev'];
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye', 7: 'chips' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 3: { _: 'Cat', 1: 'person' }, 4: { _: 'Dev', 1: 'person' } }, '3');
  const writer = s => names[s - 1];
  await play(r, 1, 'word', { 1: 'wave', 2: 'Waves', 3: 'gull', 4: 'spreadsheet' }, writer);
  await play(r, 1, 'eye', { 1: '4', 2: '4', 3: '4', 4: '0' }, writer);
  let t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.ring, [3]);
  assert.equal(t.current.banked, false);
  r.add('Ben', 'bank', 1, { _: 'words', 3: '2' }, '3');              // not the host: ignored
  r.add('Ann', 'bank', 1, { _: 'words', 1: '2', 3: '2', 4: '1' }, '3'); // only the word left is paid
  r.add('Ann', 'bank', 1, { _: 'words', 3: '2' }, '3');              // once a hand
  t = await Z.derive(r.list, CODE);
  const h = t.current;
  assert.deepEqual(h.wordChips, { 3: 2 });
  assert.equal(t.chips[3], 12);
  assert.equal(t.chips[1], 10);
  assert.equal(Z.stakeable(h, 3), 12);
  // the word chips can be staked in the same turn
  await play(r, 1, 'line', { 3: ['Gulls over the sea.', 12] }, writer);
  await play(r, 1, 'vote', { 1: 3, 2: 3, 4: 3 }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.lines[3].stake, 12);
  assert.equal(t.chips[3], 12);                       // staked 12, won the pot of 12
  r.add('Ann', 'pick', 1, { _: '3' }, '3');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.chosenChips, 2);
  assert.equal(t.chips[3], 14);
  const book = Z.chipsBook(t);
  assert.deepEqual(book[3], { words: 4, bonds: 0, sentences: 0, thread: 0, total: 14 });
  assert.deepEqual(book[1], { words: 0, bonds: 0, sentences: 0, thread: 0, total: 10 });
  Object.keys(book).forEach(s => assert.equal(book[s].total, 10 + book[s].words + book[s].sentences));
});

test('a table from before word chips pays none, whatever its record says', async () => {
  const r = room();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' } }, '3');
  await play(r, 1, 'word', { 1: 'wave', 2: 'gull' }, s => ['Ann', 'Ben'][s - 1]);
  await play(r, 1, 'eye', { 1: '0', 2: '0' }, s => ['Ann', 'Ben'][s - 1]);
  r.add('Ann', 'bank', 1, { _: 'words', 1: '1', 2: '2' }, '3');
  const t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.chips, { 1: 10, 2: 10 });
});

test('played before: anywhere in the tree, case and singular form ignored', () => {
  const tree = { 1: { _: 'Light — Small lights. (Night nurse, 3 votes of 7)', 1: 'torch · Child', 5: { _: 'candle — x (Grandmother, 4 votes of 7)', 2: 'lantern · Sailor' } } };
  assert.equal(Z.playedBefore(tree, 'Candles'), true);
  assert.equal(Z.playedBefore(tree, 'TORCHES'), true);
  assert.equal(Z.playedBefore(tree, 'light'), true);
  assert.equal(Z.playedBefore(tree, 'spreadsheet'), false);
  assert.equal(Z.playedBefore(tree, 'lanterns'), true);
});

// ---- the thread, the reasons, the titles (decided by Matthew, 10 November 2026) --------------
// Two hands by four people: hand one at sea, won by Ann; hand two at tide, beneath it.
async function twoHands(marks) {
  const r = room();
  const names = ['Ann', 'Ben', 'Cat', 'Dev'], writer = s => names[s - 1];
  r.add('Ann', 'open', 0, Object.assign({ _: 'sea', 1: 'Ann' }, marks), '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 1: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 3: { _: 'Cat', 1: 'person' }, 4: { _: 'Dev', 1: 'person' } }, '3');
  await play(r, 1, 'word', { 1: 'wave', 2: 'gull', 3: 'salt', 4: 'tide' }, writer);
  await play(r, 1, 'eye', { 1: '0', 2: '0', 3: '0', 4: '0' }, writer);
  if (marks['7']) r.add('Ann', 'bank', 1, { _: 'words', 1: '2', 2: '1', 3: '1', 4: '2' }, '3');
  await play(r, 1, 'line', { 1: ['Salt on the gull’s wing, a wave against the harbour wall.', 2], 2: ['Wave, gull, salt and tide.', 1], 3: ['The tide salts the wave.', 1], 4: ['A gull rides the tide.', 5] }, writer);
  await play(r, 1, 'vote', { 1: [2, undefined, 'plain as a list'], 2: [1, undefined, 'the harbour wall: I did not see that coming'], 3: [1, undefined, '  it has   a place in it '], 4: 1 }, writer);
  r.add('Ann', 'pick', 1, { _: '4' }, '3');
  r.add('Ann', 'deal', 2, { _: 'tide' }, '34');
  await play(r, 2, 'word', { 1: 'moon', 2: 'pull', 3: 'shore', 4: 'ebb' }, writer);
  await play(r, 2, 'eye', { 1: '0', 2: '0', 3: '0', 4: '0' }, writer);
  if (marks['7']) r.add('Ann', 'bank', 2, { _: 'words', 1: '1', 2: '2', 3: '1', 4: '1' }, '34');
  await play(r, 2, 'line', {
    1: ['The moon leans on the walls of the tide.', 1],          // walls: the wall of hand one
    2: ['The moon pulls the shore past the Harbour.', 1],        // Harbour: the harbour of hand one
    3: ['Ebb and pull, moon on the shore.', 1],                   // nothing of the poem so far
    4: ['The tide and the ebb, on the wave of it.', 1]            // wave: a word of hand one, in its winning sentence
  }, writer);
  await play(r, 2, 'vote', { 1: 3, 2: 3, 3: 2, 4: 3 }, writer);
  return Z.derive(r.list, CODE);
}

test('the thread: 1 chip from the bank to every sentence that picks up a word from the poem so far', async () => {
  const t = await twoHands({ 6: 'eye', 7: 'chips', 8: 'thread' });
  const [h1, h2] = t.hands;
  assert.deepEqual(h1.thread, {});                              // hand one has no poem before it
  assert.deepEqual(h1.winners, [1]);
  // the loose words of the poem so far: what the winning sentence said, less small words and this hand's own words
  assert.deepEqual(Z.threadWords(t, h2), ['salt', 'gull', 'wing', 'wave', 'against', 'harbour', 'wall']);
  assert.deepEqual(h2.thread, { 1: 'walls', 2: 'Harbour', 4: 'wave' });   // as each was written; plural and case ignored
  assert.deepEqual(h2.winners, [3]);                            // the thread is paid whether or not the sentence wins
  // from the bank, never the pot: the pot is still the stakes, and the winner still takes all of it
  assert.equal(h2.pot, 4);
  assert.equal(h2.shares[3], 4);
  const book = Z.chipsBook(t);
  assert.deepEqual([book[1].thread, book[2].thread, book[3].thread, book[4].thread], [1, 1, 0, 1]);
  Object.keys(book).forEach(s => assert.equal(book[s].total, 10 + book[s].words + book[s].sentences, 'seat ' + s));
  assert.equal(book[2].sentences, -1 - 1 + 1);                  // lost a stake of 1 in each hand, and a chip for the thread
  // the poem carries the word that was picked up, for the card to show
  assert.deepEqual(Z.poem(t).map(p => p.lines.map(l => l.thread)), [[''], ['']]);
  // this hand's zero and the words turned at it are never the thread: every sentence holds them anyway
  assert.equal(Z.picksUp('The tide and the moon.', Z.threadWords(t, h2)), '');
});

test('a table from before the thread pays none; and small words carry no thread', async () => {
  const t = await twoHands({ 6: 'eye', 7: 'chips' });
  assert.deepEqual(t.hands[1].thread, {});
  assert.equal(Z.chipsBook(t)[1].thread, 0);
  const loose = Z.threadWords(t, t.hands[1]);                  // the words are the same; only the payment is missing
  assert.ok(!loose.some(w => ['on', 'the', 'a'].includes(w)) && loose.includes('harbour'));
  assert.equal(Z.picksUp('On the one that is over there.', loose), '');
  assert.equal(Z.picksUp('A wall’s shadow.', ['wall']), 'wall’s');
  assert.equal(Z.picksUp('Stone walls.', ['wall']), 'walls');
  assert.equal(Z.picksUp('Walled in.', ['wall']), '');          // watch and watching stay apart, as at the flop
});

test('a vote may carry its reason, kept beside the vote in the record', async () => {
  const t = await twoHands({ 6: 'eye', 7: 'chips', 8: 'thread' });
  assert.deepEqual(t.hands[0].whys, { 1: 'plain as a list', 2: 'the harbour wall: I did not see that coming', 3: 'it has a place in it' });
  assert.deepEqual(t.hands[0].votes, { 1: 2, 2: 1, 3: 1, 4: 1 });
  assert.deepEqual(t.hands[1].whys, {});
});

test('titles for the end card: Boldest, Most original, Kept the thread', async () => {
  const t = await twoHands({ 6: 'eye', 7: 'chips', 8: 'thread' });
  assert.deepEqual(Z.titles(t), [
    { title: 'Boldest', names: ['Dev'], note: 'staked 3 a sentence' },                       // 5 and 1
    { title: 'Most original', names: ['Ann', 'Ben', 'Dev'], note: '1 word new to the tree' },
    { title: 'Kept the thread', names: ['Ann', 'Ben', 'Dev'], note: '1 sentence picked it up' }
  ]);
  // a table that pays neither word chips nor the thread has only the boldest
  const old = await twoHands({ 6: 'eye' });
  assert.deepEqual(Z.titles(old).map(x => x.title), ['Boldest']);
});

// ---- a sentence that runs over the limit (found live on 10 November 2026: the table waited for ever) ----
test('a sentence over 160 characters is refused; cut to fit, it ends at a clause or a whole word', () => {
  const long = 'Fire scorches the stubble while combustion hums in the galley, a kettle sings over the campfire, and one last ember glows beneath the dressing on a burn that will not quite heal before morning comes.';
  assert.equal(long.length > Z.LINE_MAX, true);
  assert.equal(Z.oneLine(long).ok, false);
  const cut = Z.clipLine(long);
  assert.equal(cut, 'Fire scorches the stubble while combustion hums in the galley, a kettle sings over the campfire.');
  assert.equal(Z.oneLine(cut).ok, true);
  // no clause to cut at: the last whole word, with no dangling small word left at the end
  const run = 'Fire and scorch and combustion and dressing and kettle and campfire and ember and stubble and galley and fire and scorch and combustion and dressing and kettle and campfire and ember';
  const c2 = Z.clipLine(run);
  assert.ok(c2.length <= Z.LINE_MAX && /[a-z]\.$/.test(c2) && !/ and\.$/.test(c2) && run.startsWith(c2.slice(0, -1)), c2);
  // already within the limit: left exactly as written
  assert.equal(Z.clipLine('A short one.'), 'A short one.');
  assert.equal(Z.clipLine('x'.repeat(300)).length, Z.LINE_MAX);
  assert.equal(Z.oneLine(Z.clipLine('x'.repeat(300))).ok, true);
});

// ---- the pace changes of 1 December 2026: seats drawn at the deal, the clock, the flip, and the computer players speaking ----
// A table whose entries carry the beach's stamps, a second apart, as the beach gives them.
function stamped() {
  const r = room();
  const add = r.add;
  r.add = (...a) => { add(...a); r.list[r.list.length - 1].stamp = new Date(Date.UTC(2026, 11, 1, 10, 0, r.list.length)).toISOString(); };
  r.stampOf = k => r.list[k].stamp;
  return r;
}

test('the seats are drawn at the deal: the host may sit anywhere, and the law reads the seats as dealt', async () => {
  const r = stamped();
  // Ann hosts and is dealt seat 7; Ben, a person, seat 2; a computer player, seat 5; the other six seats stand empty
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye', 7: 'chips' }, '3');
  r.add('Ben', 'sit', 0, {}, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 7: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 5: { _: 'Poet', 1: 'computer' } }, '3');
  let t = await Z.derive(r.list, CODE);
  assert.deepEqual(Object.keys(t.roster).map(Number), [2, 5, 7]);
  assert.equal(Z.nameOf(t, 7), 'Ann');
  assert.equal(Z.writerOf(t, 5), 'Ann');                 // the host writes for the computer player, wherever each sits
  assert.equal(Z.writerOf(t, 2), 'Ben');
  const writer = s => Z.writerOf(t, s);
  await play(r, 1, 'word', { 2: 'wave', 5: 'salt', 7: 'gull' }, writer);
  // a seal for the host's old seat in the waiting room (1) belongs to nobody
  r.add('Ann', 'seal', 1, { _: 'eye', 1: 'f'.repeat(64) }, '3');
  await play(r, 1, 'eye', { 2: '0', 5: '0', 7: '0' }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'line');
  assert.deepEqual(t.current.ring, [2, 5, 7]);
  assert.deepEqual(Object.keys(t.current.steps.eye.seals).map(Number), [2, 5, 7]);
  assert.equal(Z.placeAfter({ ...t.current, winners: [7], lines: { 7: { line: 'x' } }, tally: { 7: 2 }, votesCast: 2 }, s => Z.nameOf(t, s))['7'], 'gull · Ann');
});

test('each step keeps the beach\'s stamps: when it opened, the computer players\' seals, its last seal and its reveal', async () => {
  const r = stamped();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye', 7: 'chips' }, '3');                                         // 0
  r.add('Ann', 'deal', 1, { _: 'sea', 4: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 9: { _: 'Chef', 1: 'computer' } }, '3');   // 1
  const sA = Z.salt(), sB = Z.salt(), sC = Z.salt();
  r.add('Ann', 'seal', 1, { _: 'word', 9: await Z.seal(CODE, 1, 'word', 9, 'salt', undefined, sC) }, '3');             // 2: the computer player, first
  r.add('Ann', 'seal', 1, { _: 'word', 4: await Z.seal(CODE, 1, 'word', 4, 'gull', undefined, sA) }, '3');             // 3
  let t = await Z.derive(r.list, CODE);
  let st = t.current.steps.word;
  assert.equal(st.opened, r.stampOf(1));                 // the deal opened it
  assert.equal(st.computersAt, r.stampOf(2));
  assert.equal(st.sealedAt, '');                         // Ben has not sealed
  r.add('Ben', 'seal', 1, { _: 'word', 2: await Z.seal(CODE, 1, 'word', 2, 'wave', undefined, sB) }, '3');             // 4
  r.add('Ann', 'show', 1, { _: 'word', 4: { _: 'gull', 1: sA }, 9: { _: 'salt', 1: sC } }, '3');                       // 5
  r.add('Ben', 'show', 1, { _: 'word', 2: { _: 'wave', 1: sB } }, '3');                                                // 6
  t = await Z.derive(r.list, CODE);
  st = t.current.steps.word;
  assert.equal(st.sealedAt, r.stampOf(4));
  assert.equal(st.shownAt, r.stampOf(6));                // the last reveal turns the cards
  assert.equal(t.current.steps.eye.opened, r.stampOf(6));
  // the cards turn in the order of their seals, which no seat can choose
  const order = Z.flipOrder(t.current);
  assert.deepEqual(order.slice().sort(), [2, 4, 9]);
  assert.deepEqual(order, [2, 4, 9].sort((a, b) => st.seals[a].hash < st.seals[b].hash ? -1 : 1));
  // a host going on without a seat stamps the step too; a seat with no seal has no card to turn
  const writer = s => Z.writerOf(t, s);
  await play(r, 1, 'eye', { 4: '0', 9: '0' }, writer);
  r.add('Ann', 'go', 1, { _: 'eye', 1: 'seal', 2: '2' }, '3');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.steps.eye.sealedAt, r.stampOf(r.list.length - 1));
  assert.equal(t.phase, 'line');
  r.add('Ann', 'bank', 1, { _: 'words', 2: '1', 4: '2', 9: '1' }, '3');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.bankedAt, r.stampOf(r.list.length - 1));
  // a table read with no stamps (an older reader's entries) still plays: the stamps are simply empty
  const bare = await Z.derive(r.list.map(e => ({ ...e, stamp: '' })), CODE);
  assert.equal(bare.phase, 'line');
  assert.equal(bare.current.steps.line.opened, '');
});

test('a computer player\'s remark: from the host, for a computer seat, once a hand; it moves nothing', async () => {
  const r = stamped();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', 6: 'eye', 7: 'chips' }, '3');
  r.add('Ann', 'deal', 1, { _: 'sea', 4: { _: 'Ann', 1: 'person' }, 2: { _: 'Ben', 1: 'person' }, 9: { _: 'Chef', 1: 'computer' } }, '3');
  const say = (who, seat, when, text, hand = 1) => r.add(who, 'say', hand, { _: 'say', 1: String(seat), 2: when, 3: text }, '3');
  say('Ann', 9, 'flop', 'Too soon.');                          // before the cards are turned: not yet
  let t = await Z.derive(r.list, CODE);
  const writer = s => Z.writerOf(t, s);
  await play(r, 1, 'word', { 2: 'wave', 4: 'gull', 9: 'salt' }, writer);
  say('Ben', 9, 'flop', 'Ben speaking for the Chef.');         // not the host
  say('Ann', 2, 'flop', 'The host speaking for Ben.');         // not a computer seat
  say('Ann', 9, 'flop', '   ');                                // nothing said
  say('Ann', 9, 'vote', 'Before any vote.');                   // nothing to speak of yet
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.says, {});
  say('Ann', 9, 'flop', '  Salt,  of   course.  ');
  say('Ann', 9, 'flop', 'A second thought.');                  // one a moment: the first stands
  t = await Z.derive(r.list, CODE);
  assert.deepEqual(t.current.says.flop, { seat: 9, text: 'Salt, of course.', stamp: r.stampOf(r.list.length - 2) });
  assert.equal(t.phase, 'eye');                                // and the hand is where it was
  const before = JSON.stringify(t.chips);
  await play(r, 1, 'eye', { 2: '0', 4: '0', 9: '0' }, writer);
  await play(r, 1, 'line', { 2: ['B', 1], 4: ['A', 2], 9: ['C', 0] }, writer);
  await play(r, 1, 'vote', { 2: 4, 4: 9, 9: 4 }, writer);
  say('Ann', 9, 'vote', 'x'.repeat(300));
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.says.vote.text.length, Z.SAY_MAX);
  assert.equal(t.current.says.vote.seat, 9);
  assert.deepEqual(t.current.winners, [4]);
  // the same table with every remark taken out comes to the same chips, votes and phase
  const quiet = await Z.derive(r.list.filter(e => e.kind !== 'say'), CODE);
  assert.equal(JSON.stringify(quiet.chips), JSON.stringify(t.chips));
  assert.notEqual(JSON.stringify(t.chips), before);
  assert.deepEqual(quiet.current.votes, t.current.votes);
  assert.equal(quiet.phase, t.phase);
  // a remark that lands after the table has closed is still read, for the last hand's voice
  const late = r.list.filter(e => e.kind !== 'say').map(e => ({ ...e }));
  const entry = (addr, kind, hand, data) => ({ addr, who: 'Ann', at: '3', stamp: '2026-12-01T10:09:00.000Z', code: CODE, kind, hand, data, text: kind });
  late.push(entry('900', 'close', 0, {}), entry('901', 'say', 1, { _: 'say', 1: '9', 2: 'vote', 3: 'Well played.' }));
  const closed = await Z.derive(late, CODE);
  assert.equal(closed.closed, true);
  assert.equal(closed.hands[0].says.vote.text, 'Well played.');
});

// ---- a bond table (decided by Matthew, 2 December 2026): three hands of joining, then one sentence ----
// Six at the table, dealt out of order: Dev 1, Ben 2, Ann (the host) 4, the Poet (a computer player) 5, Cat 7, Eve 9.
const BOND_SEATS = { 1: 'Dev', 2: 'Ben', 4: 'Ann', 5: 'Poet', 7: 'Cat', 9: 'Eve' };
async function bondTable(flags = { 6: 'eye', 7: 'chips', 8: 'thread', 9: 'bond' }) {
  const r = stamped();
  r.add('Ann', 'open', 0, { _: 'sea', 1: 'Ann', ...flags }, '3');
  const roster = { _: 'sea' };
  Object.entries(BOND_SEATS).forEach(([s, nm]) => { roster[s] = { _: nm, 1: nm === 'Poet' ? 'computer' : 'person' }; });
  r.add('Ann', 'deal', 1, roster, '3');
  const writer = s => BOND_SEATS[s] === 'Poet' ? 'Ann' : BOND_SEATS[s];
  const skip = { 1: '0', 2: '0', 4: '0', 5: '0', 7: '0', 9: '0' };
  return { r, writer, skip };
}

test('a bond hand: every seat names one standing word; a join pays 1, a pair 2 more each; the word joined most is the next zero', async () => {
  const { r, writer, skip } = await bondTable();
  // wave and Waves match and go out; shell, gull, tide and salt stand
  await play(r, 1, 'word', { 1: 'wave', 2: 'shell', 4: 'gull', 5: 'tide', 7: 'Waves', 9: 'salt' }, writer);
  await play(r, 1, 'eye', skip, writer);
  let t = await Z.derive(r.list, CODE);
  let h = t.current;
  assert.equal(t.open.bond, true);
  assert.equal(h.bond, true);
  assert.equal(t.phase, 'bond');                              // no sentence, no stake, no vote
  assert.deepEqual(h.ring, [2, 4, 5, 9]);
  assert.deepEqual(h.steps.bond.need, [1, 2, 4, 5, 7, 9]);    // every seat, the two whose words are out too
  assert.equal(h.steps.line, undefined);
  r.add('Ann', 'bank', 1, { _: 'words', 2: '1', 4: '2', 5: '1', 9: '1' }, '3');
  // Ben and Ann join their words to each other (a pair); the Poet joins tide to gull; Eve joins salt to tide;
  // Dev, whose word is out, names gull, and it counts; Cat names her own seat, which counts for nothing
  await play(r, 1, 'bond', { 2: [4, undefined, 'a shell for the gull'], 4: 2, 5: 4, 9: 5, 1: 4, 7: 7 }, writer);
  t = await Z.derive(r.list, CODE);
  h = t.current;
  assert.deepEqual(h.bonds, { 1: 4, 2: 4, 4: 2, 5: 4, 9: 5 });
  assert.deepEqual(h.joined, { 2: 1, 4: 3, 5: 1 });
  assert.equal(h.joins, 5);
  assert.deepEqual(h.pairs, [[2, 4]]);
  assert.deepEqual(h.bondChips, { 2: 3, 4: 5, 5: 1 });        // 1 a join, and 2 more to each of the pair
  assert.equal(h.whys[2], 'a shell for the gull');            // a reason may ride with a join, as with a vote
  assert.deepEqual(h.winners, [4]);                           // gull, joined by three
  assert.equal(h.pick, 4);                                    // and nobody has to choose: it is the next zero
  assert.equal(h.stage, 'done');
  assert.equal(Z.nextPlace(h), '34');
  assert.deepEqual(h.voice, { seat: 4, other: 2, by: [4, 2], n: 3, m: 5, text: 'gull with shell' });
  const nameOf = s => Z.nameOf(t, s);
  assert.equal(Z.voiceText('sea', h, nameOf), 'sea — gull with shell (Ann and Ben, joined by 3 of 5)');
  assert.deepEqual(Z.placeAfter(h, nameOf), { _: 'sea — gull with shell (Ann and Ben, joined by 3 of 5)', 2: 'shell · Ben', 4: 'gull · Ann', 5: 'tide · Poet', 9: 'salt · Eve' });
  assert.deepEqual(Z.readPlace(Z.placeAfter(h, nameOf)), { word: 'sea', voice: 'gull with shell (Ann and Ben, joined by 3 of 5)', by: '' });
  // chips: Ann 10, 2 for a new word, 5 for her joins and the pair, 2 for the word chosen; nothing staked, no pot
  assert.equal(t.chips[4], 19);
  assert.equal(t.chips[2], 14);
  assert.equal(t.chips[5], 12);
  assert.equal(t.chips[1], 10);
  assert.equal(h.pot, 0);
  assert.deepEqual(Z.chipsBook(t)[4], { words: 4, bonds: 5, sentences: 0, thread: 0, total: 19 });
  assert.deepEqual(Z.poem(t), [{ word: 'sea', digits: '3', bond: true, lines: [{ line: 'gull with shell', name: 'Ann and Ben', votes: 3, thread: '' }] }]);
  assert.deepEqual(Z.said(h), ['gull with shell']);
  // a remark may follow the joins, as it follows a vote
  r.add('Ann', 'say', 1, { _: 'say', 1: '5', 2: 'vote', 3: 'Gull it is.' }, '3');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.says.vote.text, 'Gull it is.');
  // the next hand is dealt beneath gull with no pick
  r.add('Ann', 'deal', 2, { _: 'gull' }, '34');
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'word');
  assert.equal(t.current.n, 2);
  assert.equal(t.current.bond, true);
});

test('a bond hand\'s ties: a word in a pair comes first, then the card turned first; a seat out of time joins nothing', async () => {
  const { r, writer, skip } = await bondTable();
  const words = { 1: 'wave', 2: 'shell', 4: 'gull', 5: 'tide', 7: 'foam', 9: 'salt' };
  await play(r, 1, 'word', words, writer);
  await play(r, 1, 'eye', skip, writer);
  // two pairs (1 and 2; 4 and 5), and one more join each for 1 and 4: a tie at two joins between two paired words
  await play(r, 1, 'bond', { 1: 2, 2: 1, 4: 5, 5: 4, 7: 1, 9: 4 }, writer);
  let t = await Z.derive(r.list, CODE);
  let h = t.current;
  assert.deepEqual(h.pairs, [[1, 2], [4, 5]]);
  assert.deepEqual(h.joined, { 1: 2, 2: 1, 4: 2, 5: 1 });
  const order = Z.flipOrder(h);
  assert.deepEqual(h.winners, [[1, 4].sort((a, b) => order.indexOf(a) - order.indexOf(b))[0]]);   // the card turned first
  assert.equal(h.voice.other, h.bonds[h.winners[0]]);
  assert.equal(h.voice.n, 2);
  // hand two: every word joined once; only 1 and 2 are a pair, so one of them wins, the one turned first
  r.add('Ann', 'deal', 2, { _: words[h.pick] }, '3' + h.pick);
  await play(r, 2, 'word', { 1: 'kelp', 2: 'crab', 4: 'rope', 5: 'net', 7: 'buoy', 9: 'oar' }, writer);
  await play(r, 2, 'eye', skip, writer);
  // Eve never seals; the host goes on without her, and she joins nothing
  const part = { 1: 2, 2: 1, 4: 5, 5: 7, 7: 9 };
  const salts = {};
  for (const [seat, to] of Object.entries(part)) {
    salts[seat] = Z.salt();
    r.add(writer(Number(seat)), 'seal', 2, { _: 'bond', [seat]: await Z.seal(CODE, 2, 'bond', seat, to, undefined, salts[seat]) }, '3' + h.pick);
  }
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'bond');
  assert.deepEqual(Z.waitingSeal(t.current.steps.bond), [9]);
  r.add('Ann', 'go', 2, { _: 'bond', 1: 'seal', 2: '9' }, '3' + h.pick);
  for (const [seat, to] of Object.entries(part)) r.add(writer(Number(seat)), 'show', 2, { _: 'bond', [seat]: { _: String(to), 1: salts[seat] } }, '3' + h.pick);
  t = await Z.derive(r.list, CODE);
  h = t.current;
  assert.deepEqual(h.joined, { 1: 1, 2: 1, 5: 1, 7: 1, 9: 1 });
  assert.equal(h.bonds[9], undefined);
  assert.deepEqual(h.pairs, [[1, 2]]);
  const order2 = Z.flipOrder(h);
  assert.deepEqual(h.winners, [[1, 2].sort((a, b) => order2.indexOf(a) - order2.indexOf(b))[0]]);
  assert.equal(h.voice.n, 1);
  assert.equal(h.voice.m, 5);
});

test('a bond hand with one word standing: it wins the place as it is; with none, the hand is dealt again', async () => {
  const { r, writer, skip } = await bondTable();
  // three matches leave nothing; the hand counts, and the next is dealt at the same zero
  await play(r, 1, 'word', { 1: 'wave', 2: 'Waves', 4: 'gull', 5: 'gulls', 7: 'foam', 9: 'Foam' }, writer);
  let t = await Z.derive(r.list, CODE);
  assert.equal(t.current.noRing, true);
  assert.equal(Z.nextPlace(t.current), '3');
  r.add('Ann', 'deal', 2, { _: 'sea' }, '3');
  // now one word alone stands: there is nothing to join it to, and no step is asked of anyone
  await play(r, 2, 'word', { 1: 'wave', 2: 'Waves', 4: 'gull', 5: 'gulls', 7: 'foam', 9: 'salt' }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.phase, 'eye');
  await play(r, 2, 'eye', { 1: '9', 2: '0', 4: '0', 5: '0', 7: '0', 9: '0' }, writer);       // one mark is not more than half
  t = await Z.derive(r.list, CODE);
  const h = t.current;
  assert.deepEqual(h.ring, [7, 9].filter(s => !h.out[s]));
  // foam (7) matched nothing this time, so two stand: play it again with only salt standing
  const r2 = (await bondTable()).r;
  await play(r2, 1, 'word', { 1: 'wave', 2: 'Waves', 4: 'gull', 5: 'gulls', 7: 'foam', 9: 'salt' }, writer);
  await play(r2, 1, 'eye', { 1: '7', 2: '7', 4: '7', 5: '7', 7: '0', 9: '7' }, writer);    // five of six send foam out
  const t2 = await Z.derive(r2.list, CODE);
  const h2 = t2.current;
  assert.deepEqual(h2.ring, [9]);
  assert.equal(h2.steps.bond, undefined);
  assert.equal(h2.stage, 'done');
  assert.deepEqual(h2.winners, [9]);
  assert.deepEqual(h2.voice, { seat: 9, other: 0, by: [9], n: 0, m: 0, text: 'salt' });
  assert.equal(Z.voiceText('sea', h2, s => Z.nameOf(t2, s)), 'sea — salt (Eve, joined by 0 of 0)');
  assert.equal(Z.nextPlace(h2), '39');
  assert.equal(t2.chips[9], 12);                              // the 2 of a chosen word, and nothing else
});

test('a bond table\'s last hand is a sentence, staked and voted on; the thread picks up the pairs; the titles', async () => {
  const { r, writer, skip } = await bondTable();
  const all = [1, 2, 4, 5, 7, 9];
  const sets = [['wave', 'shell', 'gull', 'tide', 'foam', 'salt'], ['kelp', 'crab', 'rope', 'net', 'buoy', 'oar'], ['mast', 'sail', 'keel', 'deck', 'helm', 'prow']];
  let place = '3', zero = 'sea', t;
  for (let n = 1; n <= 3; n++) {
    if (n > 1) r.add('Ann', 'deal', n, { _: zero }, place);
    const words = {};
    all.forEach((s, k) => { words[s] = sets[n - 1][k]; });
    await play(r, n, 'word', words, writer);
    await play(r, n, 'eye', skip, writer);
    // everyone names seat 4's word, and seat 4 names seat 2's: Ann's word wins every hand
    await play(r, n, 'bond', { 1: 4, 2: 4, 4: 2, 5: 4, 7: 4, 9: 4 }, writer);
    t = await Z.derive(r.list, CODE);
    assert.deepEqual(t.current.winners, [4]);
    assert.equal(t.current.voice.text, sets[n - 1][2] + ' with ' + sets[n - 1][1]);
    place = Z.nextPlace(t.current);
    zero = sets[n - 1][2];
  }
  assert.equal(place, '3444');
  assert.equal(t.chips[4], 10 + 3 * (5 + 2 + 2));             // each hand: five joins, the pair's 2, the chosen word's 2
  // the last hand: no joining; a sentence, a stake and a vote, as in the other game
  r.add('Ann', 'deal', 4, { _: 'keel' }, place);
  await play(r, 4, 'word', { 1: 'oak', 2: 'tar', 4: 'rib', 5: 'weed', 7: 'iron', 9: 'bilge' }, writer);
  await play(r, 4, 'eye', skip, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.current.bond, false);
  assert.equal(t.phase, 'line');
  // the poem so far is the three pairs; their words are the thread (less this hand's zero and its own words)
  assert.deepEqual(Z.threadWords(t, t.current).sort(), ['crab', 'gull', 'rope', 'sail', 'shell']);
  await play(r, 4, 'line', { 1: ['Oak and tar hold the rib.', 3], 2: ['A shell of oak, tarred against the weed.', 9], 4: ['Iron in the bilge.', 20], 5: ['Weed.', 1], 7: ['Rope and iron.', 2], 9: ['Bilge water.', 0] }, writer);
  await play(r, 4, 'vote', { 1: 2, 2: 4, 4: 2, 5: 2, 7: 2, 9: 2 }, writer);
  t = await Z.derive(r.list, CODE);
  assert.equal(t.over, true);
  assert.deepEqual(t.current.winners, [2]);
  assert.deepEqual(t.current.thread, { 2: 'shell', 7: 'Rope' });          // each picked up a word of an earlier pair
  assert.equal(t.current.pot, 35);
  assert.deepEqual(Z.poem(t).map(p => [p.word, !!p.bond, p.lines[0].line, p.lines[0].name]), [
    ['sea', true, 'gull with shell', 'Ann and Ben'], ['gull', true, 'rope with crab', 'Ann and Ben'], ['rope', true, 'keel with sail', 'Ann and Ben'],
    ['keel', false, 'A shell of oak, tarred against the weed.', 'Ben']]);
  assert.equal(Z.voiceText('keel', t.current, s => Z.nameOf(t, s)), 'keel — A shell of oak, tarred against the weed. (Ben, 5 votes of 6)');
  const book = Z.chipsBook(t);
  Object.keys(book).forEach(s => assert.equal(book[s].total, 10 + book[s].words + book[s].bonds + book[s].sentences));
  assert.deepEqual(book[4], { words: 6, bonds: 21, sentences: -20, thread: 0, total: 17 });
  const titles = Z.titles(t);
  assert.deepEqual(titles.find(x => x.title === 'Most joined'), { title: 'Most joined', names: ['Ann'], note: 'joined 15 times' });
  assert.deepEqual(titles.find(x => x.title === 'Boldest'), { title: 'Boldest', names: ['Ann'], note: 'staked 20 a sentence' });
  // the same entries read as the other game (the table not saying bond): the joins mean nothing, and the hand waits for sentences
  const plain = await Z.derive(r.list.map(e => e.kind === 'open' ? { ...e, data: { ...e.data, 9: '' } } : e), CODE);
  assert.equal(plain.hands[0].bond, false);
  assert.equal(plain.hands[0].stage, 'line');
  assert.equal(plain.hands.length, 1);
  assert.equal(Z.titles(plain).some(x => x.title === 'Most joined'), false);
});
