/* zero-law.js — the law of Zero (function:zero on the beach), as the page
   plays it. Pure logic, no page and no network: the flop, the seals, the
   chips, and the whole table worked out again from the room's entries every
   time it is read, so every phone at a table sees the same game.

   A table lives in pool:zero as entries, each {_: words anyone can read,
   1: who wrote it, 2: the place being played, 3: the beach's arrival stamp,
   6: the table code, 7: what kind of entry, 8: the hand, 9: the move}. Kinds:
     open   the host opens a table: 9 {_: the zero word, 1: host,
            3: computer seats, 4: their names in seat order,
            5: 'new' when the place is a new first word}
     sit    a person takes a seat, under the name the door gave them
     deal   the host deals a hand: 9 {_: the zero word}; hand one also names
            every seat, 9.n {_: name, 1: 'person' or 'computer'}
     seal   moves committed: 9 {_: step, n: SHA-256 for seat n}
     show   moves revealed: 9 {_: step, n: {_: move, 1: salt, 2: stake}}
     go     the host goes on without seats: 9 {_: step, 1: 'seal' or 'show',
            2: the seats, comma separated}
     pick   the winner picks the next zero: 9 {_: the seat whose word}
     close  the host closes the table
     note   a word about the game, left at the end
     bank   word chips, paid by the host's page from the bank once the eye
            has spoken (function:zero 2.1): 9 {_: 'words', n: 1 or 2 for each
            word that survived}, 2 for a word never played in the tree before,
            read from the tree when paid; the chosen word's 2 more are paid
            by the law itself when the pick lands
     leave  a person closes the game on their phone and frees their seat:
            before the deal the seat opens for the next to arrive; after it,
            the seat sits out every move left (the host closes with close)
     say    a computer player says a short thing at the table, written by
            the host's page: 9 {_: 'say', 1: the seat, 2: 'flop' or 'vote',
            3: what it said}. It moves nothing: no word, chip or vote.
   The seats are drawn at the deal: hand one's deal names who sits where, in
   whatever order the host's page drew, and the law takes it as written.
   Each step also keeps the beach's stamp of the entry that opened it, of the
   computer players' seals, of its last seal and of its last reveal, so every
   phone can count the same time down.
   Steps are 'word', 'eye' (the table's eye: the seat whose word does not
   belong, or 0 to skip), 'line' (a sentence and its stake) and 'vote'. In
   the code a player's sentence is still called a line; on screen it is
   always a sentence (spine:zero 4.2).

   A BOND TABLE (decided by Matthew, 2 December 2026) says so when it opens
   (open 9.9 'bond'). Its first three hands have no sentence, stake or vote.
   In their place is one more sealed step, 'bond': every seat names one word
   still standing, never its own. For a seat whose own word stands, that
   joins the two words; for a seat whose word is out, it counts as a join
   all the same. Then, with nothing more to wait for:
     - every join a word receives pays its writer 1 chip, from the bank;
     - two seats that joined their words to each other are a pair, and each
       is paid 2 more;
     - the word joined most wins the place and is the next zero, with the 2
       chips of a chosen word; on a tie a word in a pair comes first, then
       the card turned first at the flop (the order of the seals);
     - the place's voice is that word with the word its writer joined it to
       ('candle with coffee'), signed by both writers.
   The last hand is played as every hand of the other game is: a sentence, a
   stake and a vote. The game as it was is untouched: a table that does not
   say 'bond' plays and replays exactly as before.

   Where function:zero is silent the page settles it (spine:zero 5.1.7):
   every word knocked out makes a hand with no sentences, which counts, and
   the next is dealt at the same zero; a tie between equal stakes goes to
   the sentence that reached the beach first; a seat the host goes on
   without sits out that move only. */
(function (root) {
  'use strict';

  var PERSONAS = ['Child', 'Sailor', 'Poet', 'Engineer', 'Grandmother', 'Chef', 'Farmer', 'Night nurse'];
  var START = 10;          // chips each seat starts with (function:zero 1)
  var HANDS = 4;           // a game is four hands (function:zero 1, 7)
  var SEATS = 9;
  var STEPS = ['word', 'eye', 'bond', 'line', 'vote'];
  var SAY_MAX = 120;       // a computer player's remark, in characters

  // ---- words ------------------------------------------------------------------
  // A word as typed, trimmed of the punctuation round it; inside it, letters,
  // hyphens and apostrophes stay.
  function clean(w) {
    return String(w == null ? '' : w).replace(/[‘’]/g, "'").trim()
      .replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, '');
  }
  // One word, or why not (spine:zero 4.2.3).
  function oneWord(raw) {
    var t = String(raw == null ? '' : raw).trim();
    if (!t) return { ok: false, why: 'One word, no spaces' };
    if (/\s/.test(t)) return { ok: false, why: 'One word, no spaces' };
    var w = clean(t);
    if (!w || !/\p{L}/u.test(w)) return { ok: false, why: 'One word, no spaces' };
    if (w.length > 32) return { ok: false, why: 'A shorter word' };
    return { ok: true, word: w };
  }
  function fold(w) { return clean(w).toLowerCase(); }
  // p is the plural of s, in the simple way: house and houses, box and
  // boxes, berry and berries. Watch and watching stay apart (function:zero 2).
  function plural(p, s) {
    if (!s) return false;
    if (p === s + 's' || p === s + 'es') return true;
    return p.length > 3 && /ies$/.test(p) && /y$/.test(s) && p.slice(0, -3) === s.slice(0, -1);
  }
  function same(a, b) {
    var x = fold(a), y = fold(b);
    return !!x && (x === y || plural(x, y) || plural(y, x));
  }
  // The flop: words {seat: word} → {out: {seat: true}, ring: [seats]}.
  // Every seat whose word matches another's is knocked out.
  function flop(words) {
    var seats = Object.keys(words).map(Number).sort(function (a, b) { return a - b; });
    var out = {};
    seats.forEach(function (a) {
      seats.forEach(function (b) {
        if (a !== b && same(words[a], words[b])) out[a] = true;
      });
    });
    return { out: out, ring: seats.filter(function (s) { return !out[s]; }) };
  }
  // A line, kept to two short lines' worth.
  var LINE_MAX = 160;
  function oneLine(raw) {
    var t = String(raw == null ? '' : raw).replace(/\s+/g, ' ').trim().replace(/^[\[{]+\s*/, '');
    if (!t) return { ok: false, why: 'Write a sentence first' };
    if (t.length > LINE_MAX) return { ok: false, why: 'Shorter, please: the best sentences are said in a breath' };
    return { ok: true, line: t };
  }
  // A sentence that runs over the limit, cut to fit: at its last clause where
  // there is one, else at its last whole word, and closed with a full stop.
  // For a computer player's sentence that is still too long after it has been
  // told, so that a table never waits on a sentence that cannot be used.
  function clipLine(raw) {
    var t = String(raw == null ? '' : raw).replace(/\s+/g, ' ').trim().replace(/^[\[{]+\s*/, '');
    if (t.length <= LINE_MAX) return t;
    var head = t.slice(0, LINE_MAX - 1);
    var cut = Math.max(head.lastIndexOf('. '), head.lastIndexOf('; '), head.lastIndexOf(': '), head.lastIndexOf(', '), head.lastIndexOf(' — '));
    if (cut < 60) cut = head.lastIndexOf(' ');
    if (cut < 1) cut = LINE_MAX - 1;
    return head.slice(0, cut).replace(/[\s,;:.—-]+$/, '').replace(/\s+(and|or|but|nor|the|a|an|of|to|in|on|at|by|for|with|that|which|while|as|then)$/i, '').replace(/[\s,;:.—-]+$/, '') + '.';
  }

  // ---- seals ------------------------------------------------------------------
  function subtle() {
    var c = root.crypto || (typeof require === 'function' ? require('crypto').webcrypto : null);
    return c && c.subtle;
  }
  function randomBytes(n) {
    var c = root.crypto || (typeof require === 'function' ? require('crypto').webcrypto : null);
    var a = new Uint8Array(n);
    c.getRandomValues(a);
    return a;
  }
  function hex(bytes) {
    return Array.prototype.map.call(new Uint8Array(bytes), function (b) { return ('0' + b.toString(16)).slice(-2); }).join('');
  }
  function salt() { return hex(randomBytes(16)); }
  // What a move is, as sealed: a word, a line and its stake, a seat voted for.
  function moveText(step, move, stake) {
    return step === 'line' ? String(move) + '|' + String(stake == null ? 0 : stake) : String(move);
  }
  function sealText(code, hand, step, seat, move, stake, s) {
    return [code, hand, step, seat, moveText(step, move, stake), s].join('|');
  }
  var digests = {};
  function sha256(text) {
    if (digests[text]) return Promise.resolve(digests[text]);
    var bytes = new TextEncoder().encode(text);
    return subtle().digest('SHA-256', bytes).then(function (d) {
      digests[text] = hex(d);
      return digests[text];
    });
  }
  function seal(code, hand, step, seat, move, stake, s) {
    return sha256(sealText(code, hand, step, seat, move, stake, s));
  }

  // ---- addresses and the tree -----------------------------------------------------
  // A place is kept as its digits ("1583") and written as the beach writes
  // it in a floor-one block ("1.583").
  function at(digits) { digits = String(digits || ''); return digits.length > 1 ? digits[0] + '.' + digits.slice(1) : digits; }
  function digitsOf(addr) { return String(addr || '').replace(/[^0-9]/g, ''); }
  function nodeAt(tree, digits) {
    var n = tree;
    for (var i = 0; i < digits.length; i++) {
      if (!n || typeof n !== 'object') return undefined;
      n = n[digits[i]];
    }
    return n;
  }
  function textOf(node) {
    if (typeof node === 'string') return node;
    if (node && typeof node._ === 'string') return node._;
    return '';
  }
  function hasSeats(node) {
    if (!node || typeof node !== 'object') return false;
    for (var i = 1; i <= 9; i++) if (node[String(i)] != null) return true;
    return false;
  }
  // "torch · Child" → {word: 'torch', by: 'Child'}; "candle — line (…)" → {word: 'candle', voice: …}.
  function readPlace(node) {
    var t = textOf(node).trim();
    var dash = t.indexOf(' — ');
    if (dash > 0) return { word: t.slice(0, dash).trim(), voice: t.slice(dash + 3).trim(), by: '' };
    var dot = t.lastIndexOf(' · ');
    if (dot > 0) return { word: t.slice(0, dot).trim(), by: t.slice(dot + 3).trim(), voice: '' };
    return { word: t, by: '', voice: '' };
  }
  // Played: it has seats beneath it or a voice. A place never played again.
  function played(node) {
    return hasSeats(node) || !!readPlace(node).voice;
  }
  // Every word in the tree whose nine seats are all still open, in tree order.
  function openPlaces(tree) {
    var out = [];
    (function walk(node, digits, parent) {
      for (var i = 1; i <= 9; i++) {
        var k = String(i), n = node && node[k];
        if (n == null) continue;
        var p = readPlace(n), d = digits + k;
        if (!p.word) continue;
        if (!played(n)) out.push({ digits: d, word: p.word, by: p.by, parent: parent });
        else walk(n, d, p.word);
      }
    })(tree, '', '');
    return out;
  }
  // Top seats with no word yet: where a new first word can go.
  function freeTops(tree) {
    var out = [];
    for (var i = 1; i <= 9; i++) if (!tree || tree[String(i)] == null) out.push(String(i));
    return out;
  }
  // The words along a trail, top first: [{digits, word, voice}].
  function trail(tree, digits) {
    var out = [];
    for (var i = 1; i <= digits.length; i++) {
      var d = digits.slice(0, i), p = readPlace(nodeAt(tree, d));
      out.push({ digits: d, word: p.word, voice: p.voice, by: p.by });
    }
    return out;
  }
  function plural1(n, one, many) { return n + ' ' + (n === 1 ? one : many); }
  // The place's voice, as the tree has always carried it.
  function voiceText(word, h, nameOf) {
    // a bond hand: the word joined most with its other half, signed by both writers
    if (h.voice) return word + ' — ' + h.voice.text + ' (' + h.voice.by.map(nameOf).join(' and ') + ', joined by ' + h.voice.n + ' of ' + h.voice.m + ')';
    var m = h.votesCast;
    if (h.winners.length === 1) {
      var w = h.winners[0];
      return word + ' — ' + h.lines[w].line + ' (' + nameOf(w) + ', ' + plural1(h.tally[w] || 0, 'vote', 'votes') + ' of ' + m + ')';
    }
    var parts = h.winners.map(function (w) { return '“' + h.lines[w].line + '” (' + nameOf(w) + ')'; });
    var joined = parts.length === 2 ? parts.join(' and ') : parts.slice(0, -1).join(', ') + ' and ' + parts[parts.length - 1];
    return word + ' — tied, ' + plural1(h.tally[h.winners[0]] || 0, 'vote', 'votes') + ' each of ' + m + ': ' + joined;
  }
  // What a played place becomes: its voice, and each surviving word in its seat.
  function placeAfter(h, nameOf) {
    var o = { _: voiceText(h.zero, h, nameOf) };
    h.ring.forEach(function (s) { o[String(s)] = h.words[s] + ' · ' + nameOf(s); });
    return o;
  }

  // ---- the room's entries ----------------------------------------------------------
  // An entry as read: {addr, who, at, stamp, code, kind, hand, data, text}.
  function entryOf(addr, n) {
    if (!n || typeof n !== 'object' || typeof n._ !== 'string') return null;
    return {
      addr: addr,
      text: n._,
      who: typeof n['1'] === 'string' ? n['1'] : '',
      at: typeof n['2'] === 'string' ? n['2'] : '',
      stamp: typeof n['3'] === 'string' ? n['3'] : '',
      code: typeof n['6'] === 'string' ? n['6'] : '',
      kind: typeof n['7'] === 'string' ? n['7'] : '',
      hand: typeof n['8'] === 'string' ? Number(n['8']) || 0 : 0,
      data: n['9'] && typeof n['9'] === 'object' ? n['9'] : (typeof n['9'] === 'string' ? { _: n['9'] } : {})
    };
  }
  // Every entry under node, which stands at prefix in a block of the given
  // floor: entries sit at depth floor, and a "_" that holds an object is an
  // older, supernested root, read with a nought.
  function entriesIn(node, prefix, floor, out) {
    out = out || [];
    if (!node || typeof node !== 'object') return out;
    if (prefix.length >= floor) {
      var e = entryOf(prefix, node);
      if (e) out.push(e);
      return out;
    }
    if (node._ && typeof node._ === 'object') entriesIn(node._, prefix + '0', floor, out);
    for (var i = 1; i <= 9; i++) entriesIn(node[String(i)], prefix + i, floor, out);
    return out;
  }
  function codeKey(c) { return String(c || '').toUpperCase().replace(/[^A-Z0-9]/g, ''); }
  function byAddr(a, b) {
    var w = Math.max(a.addr.length, b.addr.length);
    var x = ('0'.repeat(w) + a.addr).slice(-w), y = ('0'.repeat(w) + b.addr).slice(-w);
    return x < y ? -1 : x > y ? 1 : 0;
  }

  // ---- the table, worked out --------------------------------------------------------
  function nameFold(n) { return String(n || '').toLowerCase().replace(/\s+/g, ' ').trim(); }
  function seatsCsv(s) {
    return String(s || '').split(',').map(function (x) { return Number(x.trim()); }).filter(function (x) { return x >= 1 && x <= 9; });
  }
  // opened: the beach's stamp of the entry that opened the step; computersAt,
  // sealedAt and shownAt are stamped as the step goes.
  function newStep(name, need, opened) {
    return { name: name, need: need.slice(), seals: {}, shows: {}, skipSeal: {}, skipShow: {}, closed: false, sealed: false, shown: false,
      opened: opened || '', computersAt: '', sealedAt: '', shownAt: '' };
  }
  function stepFor(h) {
    return h.stage === 'word' ? h.steps.word : h.stage === 'eye' ? h.steps.eye : h.stage === 'bond' ? h.steps.bond : h.stage === 'line' ? h.steps.line : h.stage === 'vote' ? h.steps.vote : null;
  }
  // Seats still to seal, or to show, in a step.
  function waitingSeal(st) {
    return st.need.filter(function (s) { return !st.seals[s] && !st.skipSeal[s]; });
  }
  function waitingShow(st) {
    return st.need.filter(function (s) { return st.seals[s] && !st.shows[s] && !st.skipShow[s]; });
  }

  // The whole table from its entries, oldest first. Resolves the state:
  // {code, open, sits, roster, hands, chips, phase, over, closed, final}.
  function derive(all, code) {
    var key = codeKey(code);
    var list = all.filter(function (e) { return codeKey(e.code) === key; }).sort(byAddr);
    var t = { code: code, open: null, sits: [], roster: null, hands: [], chips: {}, phase: 'none', over: false, closed: false, notes: [], last: null, gone: {} };
    var checks = [];
    // First pass: gather what must be checked against its seal.
    list.forEach(function (e) { t.last = e; });
    return Promise.all(list.map(function (e, i) {
      if (e.kind !== 'show') return null;
      var step = e.data._, out = {};
      return Promise.all(Object.keys(e.data).filter(function (k) { return /^[1-9]$/.test(k); }).map(function (k) {
        var m = e.data[k];
        if (!m || typeof m !== 'object') return null;
        return seal(e.code, e.hand, step, k, textOf(m), m['2'], m['1']).then(function (h) { out[k] = h; });
      })).then(function () { checks[i] = out; });
    })).then(function () {
      list.forEach(function (e, i) { apply(t, e, checks[i] || {}); });
      finish(t);
      return t;
    });
  }

  function hostName(t) { return t.open ? t.open.host : ''; }
  function nameOf(t, s) {
    var r = t.roster && t.roster[s];
    if (r) return r.name;
    var seats = provisional(t);
    return seats[s] ? seats[s].name : 'seat ' + s;
  }
  // Seats before the deal: the host first, people in the order they sat,
  // then the computer seats.
  function provisional(t) {
    var seats = {};
    if (!t.open) return seats;
    var people = SEATS - t.open.computers;
    seats[1] = { name: t.open.host, kind: 'person' };
    var n = 2;
    t.sits.forEach(function (s) { if (n <= people) seats[n++] = { name: s.name, kind: 'person' }; });
    t.open.personas.forEach(function (p, i) { seats[people + 1 + i] = { name: p, kind: 'computer' }; });
    return seats;
  }
  function isComputer(t, s) { return !!(t.roster && t.roster[s] && t.roster[s].kind === 'computer'); }
  // Who may write for a seat: its person, or the host for a computer seat.
  function writerOf(t, s) { return isComputer(t, s) ? hostName(t) : nameOf(t, s); }

  function apply(t, e, check) {
    var d = e.data || {};
    t.stampNow = e.stamp || '';
    if (e.kind === 'note' && t.open) { t.notes.push({ who: e.who, text: e.text, stamp: e.stamp }); return; }
    // A computer player's remark: from the host, for a computer seat, once
    // what it speaks of is on the table. One after the flop and one after the
    // vote, a hand; the first to arrive stands. It may land after the close.
    if (e.kind === 'say') {
      var sh = t.open && t.roster ? t.hands[e.hand - 1] : null;
      if (!sh || e.who !== t.open.host) return;
      var seat = Number(d['1']), when = d['2'] === 'vote' ? 'vote' : 'flop';
      var said = typeof d['3'] === 'string' ? d['3'].replace(/\s+/g, ' ').trim().slice(0, SAY_MAX) : '';
      var ready = when === 'flop' ? sh.steps.word.shown : sh.winners.length > 0;
      if (said && ready && isComputer(t, seat) && !sh.says[when]) sh.says[when] = { seat: seat, text: said, stamp: e.stamp };
      return;
    }
    if (t.closed) return;
    if (e.kind === 'open') {
      if (t.open) return;
      var personas = String(d['4'] || '').split(',').map(function (x) { return x.trim(); }).filter(Boolean);
      t.open = {
        addr: e.addr, host: String(d['1'] || e.who || ''), word: String(d._ || ''),
        place: digitsOf(e.at), computers: Math.max(0, Math.min(8, Number(d['3']) || 0)), personas: personas,
        isNew: d['5'] === 'new', stamp: e.stamp,
        // A table opened since the table's eye was added says so; one opened
        // before it played straight from the flop to the sentences.
        eye: d['6'] === 'eye',
        // and one opened since word chips says so; older tables pay none
        chips: d['7'] === 'chips',
        // and one opened since the thread says so (decided by Matthew, 10 November 2026)
        thread: d['8'] === 'thread',
        // and a bond table says so: three hands of joining, then one sentence (decided by Matthew, 2 December 2026)
        bond: d['9'] === 'bond'
      };
      t.open.personas = personas.slice(0, t.open.computers);
      t.phase = 'waiting';
      return;
    }
    if (!t.open) return;
    var host = e.who === t.open.host;
    if (e.kind === 'close') { if (host) t.closed = true; return; }
    if (e.kind === 'leave') {
      if (host) return;                       // the host closes the table instead
      if (!t.roster) {                        // before the deal: the seat opens again
        t.sits = t.sits.filter(function (x) { return nameFold(x.name) !== nameFold(e.who); });
        return;
      }
      var gs = 0;
      Object.keys(t.roster).forEach(function (k) { if (t.roster[k].kind === 'person' && t.roster[k].name === e.who) gs = Number(k); });
      if (!gs || t.gone[gs]) return;
      t.gone[gs] = true;
      // the move now waiting on this seat waits no more
      var hl = t.hands[t.hands.length - 1], sl = hl && stepFor(hl);
      if (sl && sl.need.indexOf(gs) >= 0) {
        if (!sl.seals[gs]) sl.skipSeal[gs] = true;
        else if (!sl.shows[gs]) sl.skipShow[gs] = true;
        advance(t, hl);
      }
      return;
    }
    if (e.kind === 'sit') {
      if (t.roster) return;
      var nm = String(e.who || '').trim();
      var taken = [t.open.host].concat(t.sits.map(function (s) { return s.name; })).concat(t.open.personas);
      if (!nm || taken.some(function (x) { return nameFold(x) === nameFold(nm); })) return;
      if (t.sits.length >= SEATS - t.open.computers - 1) return;
      t.sits.push({ name: nm, addr: e.addr });
      return;
    }
    if (e.kind === 'deal') {
      if (!host) return;
      var n = t.hands.length + 1;
      if (e.hand !== n || n > HANDS) return;
      var prev = t.hands[n - 2];
      if (prev && prev.stage !== 'done') return;
      if (n === 1) {
        var roster = {};
        for (var s = 1; s <= SEATS; s++) {
          var r = d[String(s)];
          if (r && typeof r === 'object' && textOf(r)) roster[s] = { name: textOf(r), kind: r['1'] === 'computer' ? 'computer' : 'person' };
        }
        if (!Object.keys(roster).length) return;
        t.roster = roster;
        Object.keys(roster).forEach(function (k) { t.chips[k] = START; });
      }
      var place = digitsOf(e.at);
      var active = Object.keys(t.roster).map(Number).filter(function (k) { return t.chips[k] > 0 && !t.gone[k]; }).sort(function (a, b) { return a - b; });
      var h = {
        n: n, place: place, zero: String(d._ || ''), dealAddr: e.addr, active: active,
        steps: { word: newStep('word', active, e.stamp) }, words: {}, voidSeats: {}, out: {}, ring: [], lines: {}, votes: {},
        tally: {}, winners: [], pot: 0, shares: {}, picker: 0, pick: 0, stage: 'word', noRing: false, votesCast: 0, chipsBefore: copy(t.chips),
        survivors: [], marks: {}, marked: {}, eyeOut: {}, wordChips: {}, banked: false, chosenChips: 0,
        whys: {}, thread: {}, says: {}, bankedAt: '',
        // a bond hand (the first three of a bond table): who joined which seat's word, the joins each word
        // received, the pairs that chose each other, what the bank paid for them, and the place's voice
        bond: !!t.open.bond && n < HANDS, bonds: {}, joined: {}, joins: 0, pairs: [], bondChips: {}, voice: null
      };
      t.hands.push(h);
      if (!active.length) h.stage = 'done';
      return;
    }
    var h2 = t.hands[t.hands.length - 1];
    if (!h2 || e.hand !== h2.n) return;
    if (e.kind === 'pick') {
      if (h2.stage !== 'voice') return;
      // The picker picks; the host may pick for a computer seat, or for a
      // person who has gone (the page offers it only after a long wait).
      if (e.who !== writerOf(t, h2.picker) && !host) return;
      var ps = Number(d._);
      if (h2.ring.indexOf(ps) < 0) return;
      h2.pick = ps;
      h2.stage = 'done';
      // 2 more chips from the bank to the word chosen as the next zero (function:zero 2.1)
      if (t.open.chips) { t.chips[ps] += 2; h2.chosenChips = 2; }
      return;
    }
    if (e.kind === 'bank') {
      // word chips, once a hand, from the host, for words still standing after the eye
      if (!host || !t.open.chips || h2.banked || !h2.steps.word.shown || h2.stage === 'eye' || h2.stage === 'word' || d._ !== 'words') return;
      h2.ring.forEach(function (s) {
        var n = Number(d[String(s)]);
        if (n !== 1 && n !== 2) return;
        h2.wordChips[s] = n;
        t.chips[s] += n;
      });
      h2.banked = true;
      h2.bankedAt = e.stamp || '';
      return;
    }
    var st = stepFor(h2);
    // A table from before the eye: its record goes from the flop straight to
    // the sentences, so its eye is passed over and nobody is sent out.
    if (st && st.name === 'eye' && !t.open.eye && d._ === 'line' && (e.kind === 'seal' || e.kind === 'go')) {
      h2.ring = h2.survivors.slice();
      h2.noEye = true;
      h2.stage = 'line';
      h2.steps.line = newStep('line', h2.ring.filter(function (k) { return !t.gone[k]; }), e.stamp);
      st = h2.steps.line;
    }
    if (!st || d._ !== st.name) return;
    if (e.kind === 'seal') {
      if (st.closed) return;
      for (var k = 1; k <= SEATS; k++) {
        var hash = d[String(k)];
        if (typeof hash !== 'string' || !/^[0-9a-f]{64}$/.test(hash)) continue;
        if (st.need.indexOf(k) < 0 || st.seals[k] || st.skipSeal[k]) continue;
        if (e.who !== writerOf(t, k)) continue;
        st.seals[k] = { hash: hash, addr: e.addr };
        if (isComputer(t, k)) st.computersAt = e.stamp || '';
      }
    } else if (e.kind === 'go') {
      if (!host) return;
      seatsCsv(d['2']).forEach(function (k) {
        if (d['1'] === 'show') { if (st.seals[k] && !st.shows[k]) st.skipShow[k] = true; }
        else if (!st.seals[k]) st.skipSeal[k] = true;
      });
    } else if (e.kind === 'show') {
      for (var j = 1; j <= SEATS; j++) {
        var m = d[String(j)];
        if (!m || typeof m !== 'object' || !st.seals[j] || st.shows[j] || st.skipShow[j]) continue;
        st.closed = true;     // sealing ends with the first reveal
        st.shows[j] = { move: textOf(m), stake: Number(m['2']) || 0, ok: check[String(j)] === st.seals[j].hash, addr: e.addr,
          why: typeof m['3'] === 'string' ? m['3'].replace(/\s+/g, ' ').trim().slice(0, 200) : '' };
      }
    }
    advance(t, h2);
  }

  function copy(o) { var c = {}; Object.keys(o).forEach(function (k) { c[k] = o[k]; }); return c; }

  // Move a hand on as far as its moves allow.
  function advance(t, h) {
    var st = stepFor(h);
    if (!st) return;
    if (!waitingSeal(st).length) { if (!st.sealed) st.sealedAt = t.stampNow || ''; st.sealed = true; st.closed = true; }
    if (!st.sealed || waitingShow(st).length) return;
    st.shown = true;
    st.shownAt = t.stampNow || '';
    var ok = function (s) { return st.shows[s] && st.shows[s].ok; };
    if (st.name === 'word') {
      var words = {};
      h.active.forEach(function (s) {
        if (ok(s) && oneWord(st.shows[s].move).ok) words[s] = oneWord(st.shows[s].move).word;
        else h.voidSeats[s] = true;
      });
      var f = flop(words);
      h.words = words;
      h.out = f.out;
      h.active.forEach(function (s) { if (h.voidSeats[s]) h.out[s] = true; });
      h.survivors = f.ring;
      h.ring = f.ring;
      if (!h.ring.length) { h.noRing = true; h.stage = 'done'; return; }
      // The table's eye (function:zero 2): every seat may mark one word that
      // does not belong under the zero, never its own, or skip.
      h.stage = 'eye';
      h.steps.eye = newStep('eye', Object.keys(t.roster).map(Number).filter(function (k) { return !t.gone[k]; }).sort(function (a, b) { return a - b; }), t.stampNow);
      return advance(t, h);
    }
    if (st.name === 'eye') {
      st.need.forEach(function (s) {
        if (!ok(s)) return;
        var m = Number(st.shows[s].move);
        if (!m || m === s || h.survivors.indexOf(m) < 0) return;
        h.marks[s] = m;
        h.marked[m] = (h.marked[m] || 0) + 1;
      });
      // A word marked by more than half the seats goes out; its seat stays empty.
      var seats = Object.keys(t.roster).length;
      h.survivors.forEach(function (s) { if ((h.marked[s] || 0) * 2 > seats) { h.eyeOut[s] = true; h.out[s] = true; } });
      h.ring = h.survivors.filter(function (s) { return !h.eyeOut[s]; });
      if (!h.ring.length) { h.noRing = true; h.stage = 'done'; return; }
      if (h.bond) {
        // one word standing has nothing to be joined to: it wins the place as it is
        if (h.ring.length < 2) return settleBonds(t, h);
        // every seat names one standing word, never its own; a seat whose word is out names one too
        h.stage = 'bond';
        h.steps.bond = newStep('bond', Object.keys(t.roster).map(Number).filter(function (k) { return !t.gone[k]; }).sort(function (a, b) { return a - b; }), t.stampNow);
        return advance(t, h);
      }
      h.stage = 'line';
      h.steps.line = newStep('line', h.ring.filter(function (k) { return !t.gone[k]; }), t.stampNow);
      return advance(t, h);
    }
    if (st.name === 'bond') {
      st.need.forEach(function (s) {
        if (!ok(s)) return;
        var v = Number(st.shows[s].move);
        if (!v || v === s || h.ring.indexOf(v) < 0) return;
        h.bonds[s] = v;
        h.joined[v] = (h.joined[v] || 0) + 1;
        h.joins++;
        if (st.shows[s].why) h.whys[s] = st.shows[s].why;
      });
      return settleBonds(t, h);
    }
    if (st.name === 'line') {
      h.ring.forEach(function (s) {
        if (!ok(s) || !oneLine(st.shows[s].move).ok) return;
        var stake = Math.max(0, Math.min(stakeable(h, s), Math.floor(st.shows[s].stake || 0)));
        h.lines[s] = { line: oneLine(st.shows[s].move).line, stake: stake, sealAddr: st.seals[s].addr };
      });
      var writers = Object.keys(h.lines).map(Number);
      if (!writers.length) { h.noRing = true; h.stage = 'done'; return; }
      h.pot = writers.reduce(function (a, s) { return a + h.lines[s].stake; }, 0);
      // Every seat votes, never for its own line; a seat with nothing else to vote for sits it out.
      var voters = Object.keys(t.roster).map(Number).filter(function (s) {
        return writers.some(function (w) { return w !== s; });
      }).sort(function (a, b) { return a - b; });
      h.stage = 'vote';
      h.steps.vote = newStep('vote', voters.filter(function (k) { return !t.gone[k]; }), t.stampNow);
      return advance(t, h);
    }
    if (st.name === 'vote') {
      var lineSeats = Object.keys(h.lines).map(Number);
      lineSeats.forEach(function (s) { h.tally[s] = 0; });
      st.need.forEach(function (s) {
        if (!ok(s)) return;
        var v = Number(st.shows[s].move);
        if (v === s || !h.lines[v]) return;
        h.votes[s] = v;
        h.tally[v]++;
        h.votesCast++;
        if (st.shows[s].why) h.whys[s] = st.shows[s].why;
      });
      var max = Math.max.apply(null, lineSeats.map(function (s) { return h.tally[s]; }));
      var order = function (a, b) {
        return (h.lines[b].stake - h.lines[a].stake) || byAddr({ addr: h.lines[a].sealAddr }, { addr: h.lines[b].sealAddr }) || (a - b);
      };
      h.winners = lineSeats.filter(function (s) { return h.tally[s] === max; }).sort(order);
      var each = Math.floor(h.pot / h.winners.length), odd = h.pot - each * h.winners.length;
      h.winners.forEach(function (s, i) { h.shares[s] = each + (i < odd ? 1 : 0); });
      lineSeats.forEach(function (s) { t.chips[s] -= h.lines[s].stake; });
      h.winners.forEach(function (s) { t.chips[s] += h.shares[s]; });
      // The thread: 1 chip from the bank, never the pot, to every sentence
      // that picks up a word from the poem so far, so four hands grow into one poem.
      if (t.open.thread) {
        var loose = threadWords(t, h);
        lineSeats.forEach(function (s) {
          var hit = picksUp(h.lines[s].line, loose);
          if (!hit) return;
          h.thread[s] = hit;
          t.chips[s] += 1;
        });
      }
      h.picker = h.winners[0];
      h.stage = h.n >= HANDS ? 'done' : 'voice';
    }
  }

  // A bond hand, settled from its joins (see the head of this file). Nothing
  // is left to choose: the word joined most is the next zero.
  function settleBonds(t, h) {
    var order = flipOrder(h), paired = {};
    h.ring.forEach(function (a) {
      h.ring.forEach(function (b) {
        if (a < b && h.bonds[a] === b && h.bonds[b] === a) { h.pairs.push([a, b]); paired[a] = paired[b] = true; }
      });
    });
    // from the bank: 1 a join received, 2 more to each of a pair
    h.ring.forEach(function (s) {
      var n = (h.joined[s] || 0) + (paired[s] ? 2 : 0);
      if (!n) return;
      h.bondChips[s] = n;
      t.chips[s] += n;
    });
    // most joined; then a word in a pair; then the card turned first
    var first = h.ring.slice().sort(function (a, b) {
      return ((h.joined[b] || 0) - (h.joined[a] || 0)) || ((paired[b] ? 1 : 0) - (paired[a] ? 1 : 0)) || (order.indexOf(a) - order.indexOf(b));
    })[0];
    // its other half: the word its own writer joined it to; failing that, the first-turned word that was joined to it
    var other = h.bonds[first] || order.filter(function (s) { return h.ring.indexOf(s) >= 0 && h.bonds[s] === first; })[0] || 0;
    h.winners = [first];
    h.picker = first;
    h.pick = first;
    if (t.open.chips) { t.chips[first] += 2; h.chosenChips = 2; }
    h.voice = { seat: first, other: other, by: other ? [first, other] : [first], n: h.joined[first] || 0, m: h.joins,
      text: h.words[first] + (other ? ' with ' + h.words[other] : '') };
    h.stage = 'done';
  }
  // What a hand left as its place's voice, as words: a bond hand's pair, or the winning sentences.
  function said(h) {
    if (h.voice) return [h.voice.text];
    return h.winners.map(function (w) { return h.lines[w].line; });
  }

  function finish(t) {
    var h = t.hands[t.hands.length - 1];
    var anyChips = t.roster && Object.keys(t.roster).some(function (k) { return t.chips[k] > 0; });
    if (h && h.stage === 'done' && (h.n >= HANDS || !anyChips)) t.over = true;
    if (t.over) {
      var max = Math.max.apply(null, Object.keys(t.roster).map(function (k) { return t.chips[k]; }));
      t.final = Object.keys(t.roster).map(Number).filter(function (k) { return t.chips[k] === max; });
    }
    t.phase = t.closed && !t.over ? 'closed' : t.over ? 'end' : !t.open ? 'none' : !h ? 'waiting' : h.stage;
    t.current = h || null;
    t.seats = t.roster || provisional(t);
  }

  // The order the cards are turned in at the flop: by the words' seals, which
  // nobody can choose and every phone reads alike. A seat that sealed no word
  // has no card to turn.
  function flipOrder(h) {
    var st = h.steps.word;
    return h.active.filter(function (s) { return st.seals[s]; }).sort(function (a, b) {
      var x = st.seals[a].hash, y = st.seals[b].hash;
      return x < y ? -1 : x > y ? 1 : a - b;
    });
  }

  // Where the next hand is dealt: beneath the picked word, or at the same
  // zero when a hand had no ring.
  function nextPlace(h) {
    if (!h || h.stage !== 'done') return null;
    if (h.noRing) return h.place;
    if (h.pick) return h.place + String(h.pick);
    return null;
  }

  // The game's poem: the winning lines down the trail.
  // What a seat may stake in the turn: all its chips, the word chips just paid included.
  function stakeable(h, s) { return (h.chipsBefore[s] || 0) + (h.wordChips[s] || 0); }
  // Every word in the tree, folded, for the bank's question: played before?
  function playedBefore(tree, word) {
    var found = false;
    (function walk(node) {
      if (found || !node || typeof node !== 'object') return;
      for (var i = 1; i <= 9; i++) {
        var n = node[String(i)];
        if (n == null) continue;
        if (same(readPlace(n).word, word)) { found = true; return; }
        walk(n);
      }
    })(tree);
    return found;
  }
  // ---- the thread -------------------------------------------------------------------
  // The words of a sentence, as they are counted and matched.
  function wordsIn(line) { return String(line || '').match(/[\p{L}\p{N}]+(?:['’-][\p{L}\p{N}]+)*/gu) || []; }
  // Small words carry no thread: only a word that means something can be picked up.
  var SMALL = {};
  ('a about above after again all almost along also always am among an and any are around as at away back be because been before being below ' +
    'beneath beside between both but by can could did do does doing done down during each either else even ever every for from get gets got had ' +
    'has have having he her here hers him his how however i if in into is it its just keep keeps kept less let like made make makes many may me ' +
    'might mine more most much must my near never no nor not now of off on once one only onto or other our ours out over own past per put same ' +
    'shall she should since so some still such than that the their theirs them then there these they this those though through till to too toward ' +
    'towards under until up upon us very was we were what when where whether which while who whom whose why will with within without would yet ' +
    'you your yours two three four five six seven eight nine ten').split(' ').forEach(function (w) { SMALL[w] = true; });
  function bare(token) { return fold(String(token).replace(/['’]s$/i, '')); }
  // The loose words of the poem so far: every word of the winning sentences
  // before this hand that means something, less the words this hand's
  // sentences are asked to hold anyway (its zero and the words turned at it).
  function threadWords(t, h) {
    var mine = [h.zero].concat(Object.keys(h.words).map(function (k) { return h.words[k]; }));
    var out = [];
    t.hands.forEach(function (g) {
      if (g.n >= h.n) return;
      said(g).forEach(function (line) {
        wordsIn(line).forEach(function (tk) {
          var b = bare(tk);
          if (b.length < 3 || SMALL[b] || /^\d+$/.test(b)) return;
          if (mine.some(function (m) { return same(b, m); })) return;
          if (!out.some(function (o) { return same(o, b); })) out.push(b);
        });
      });
    });
    return out;
  }
  // The word of a sentence that picks up the thread, as it was written, or ''.
  function picksUp(line, loose) {
    if (!loose.length) return '';
    var tokens = wordsIn(line);
    for (var i = 0; i < tokens.length; i++) {
      var b = bare(tokens[i]);
      if (b.length >= 3 && loose.some(function (o) { return same(o, b); })) return tokens[i];
    }
    return '';
  }

  // Each seat's chips at the end, from words and from sentences (spine:zero 4.32).
  // A chip for the thread is a chip from a sentence, and is counted there.
  function chipsBook(t) {
    var book = {};
    Object.keys(t.roster || {}).forEach(function (k) {
      var s = Number(k), words = 0, sentences = 0, thread = 0, bonds = 0;
      t.hands.forEach(function (h) {
        bonds += h.bondChips[s] || 0;
        words += (h.wordChips[s] || 0) + (h.pick === s ? h.chosenChips : 0);
        sentences += (h.shares[s] || 0) - (h.lines[s] ? h.lines[s].stake : 0) + (h.thread[s] ? 1 : 0);
        if (h.thread[s]) thread++;
      });
      book[s] = { words: words, bonds: bonds, sentences: sentences, thread: thread, total: t.chips[s] };
    });
    return book;
  }

  function poem(t) {
    return t.hands.filter(function (h) { return h.winners.length; }).map(function (h) {
      // a bond hand's line is its pair, signed by both writers
      if (h.voice) return { word: h.zero, digits: h.place, bond: true, lines: [{ line: h.voice.text, name: h.voice.by.map(function (s) { return nameOf(t, s); }).join(' and '), votes: h.voice.n, thread: '' }] };
      return { word: h.zero, digits: h.place, lines: h.winners.map(function (w) { return { line: h.lines[w].line, name: nameOf(t, w), votes: h.tally[w], thread: h.thread[w] || '' }; }) };
    });
  }

  // Titles for the end card, each read from what the table already records:
  // [{title, names, note}]. Boldest: the highest stake a sentence, on average.
  // Most original: the most words nobody had played anywhere in the tree
  // before (the bank's own count). Kept the thread: the most sentences that
  // picked up a word from the poem so far. A title nobody earned is left out.
  function titles(t) {
    var seats = Object.keys(t.roster || {}).map(Number).sort(function (a, b) { return a - b; });
    var out = [];
    var best = function (title, score, note) {
      var scored = seats.map(function (s) { return { s: s, v: score(s) }; }).filter(function (x) { return x.v > 0; });
      if (!scored.length) return;
      var max = Math.max.apply(null, scored.map(function (x) { return x.v; }));
      var who = scored.filter(function (x) { return x.v === max; }).map(function (x) { return nameOf(t, x.s); });
      if (who.length === seats.length && seats.length > 1) return;       // everyone alike: nobody stands out
      out.push({ title: title, names: who, note: note(max) });
    };
    var round = function (x) { return String(Math.round(x * 10) / 10); };
    best('Boldest', function (s) {
      var st = [];
      t.hands.forEach(function (h) { if (h.winners.length && h.lines[s]) st.push(h.lines[s].stake); });
      return st.length ? st.reduce(function (a, b) { return a + b; }, 0) / st.length : 0;
    }, function (v) { return 'staked ' + round(v) + ' a sentence'; });
    best('Most original', function (s) {
      return t.hands.filter(function (h) { return h.wordChips[s] === 2; }).length;
    }, function (v) { return v + (v === 1 ? ' word' : ' words') + ' new to the tree'; });
    // at a bond table: whose words the table reached for most, over the three hands of joining
    best('Most joined', function (s) {
      return t.hands.reduce(function (a, h) { return a + (h.bond ? (h.joined[s] || 0) : 0); }, 0);
    }, function (v) { return 'joined ' + v + (v === 1 ? ' time' : ' times'); });
    best('Kept the thread', function (s) {
      return t.hands.filter(function (h) { return h.thread[s]; }).length;
    }, function (v) { return v + (v === 1 ? ' sentence' : ' sentences') + ' picked it up'; });
    return out;
  }

  var api = {
    PERSONAS: PERSONAS, START: START, HANDS: HANDS, SEATS: SEATS, STEPS: STEPS, SAY_MAX: SAY_MAX, flipOrder: flipOrder, said: said,
    clean: clean, oneWord: oneWord, oneLine: oneLine, clipLine: clipLine, LINE_MAX: LINE_MAX, fold: fold, same: same, flop: flop,
    salt: salt, seal: seal, sealText: sealText, sha256: sha256,
    at: at, digitsOf: digitsOf, nodeAt: nodeAt, textOf: textOf, readPlace: readPlace, played: played,
    openPlaces: openPlaces, freeTops: freeTops, trail: trail, voiceText: voiceText, placeAfter: placeAfter,
    entryOf: entryOf, entriesIn: entriesIn, codeKey: codeKey, byAddr: byAddr,
    derive: derive, nameOf: nameOf, isComputer: isComputer, writerOf: writerOf, provisional: provisional,
    waitingSeal: waitingSeal, waitingShow: waitingShow, stepFor: stepFor, nextPlace: nextPlace, poem: poem,
    stakeable: stakeable, playedBefore: playedBefore, chipsBook: chipsBook,
    wordsIn: wordsIn, threadWords: threadWords, picksUp: picksUp, titles: titles
  };
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.ZeroLaw = api;
})(typeof self !== 'undefined' ? self : this);
