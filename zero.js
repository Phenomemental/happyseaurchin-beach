/* zero.js — the page of Zero (spine:zero 4.2 to 4.6). The law, the seals
   and the working-out of a table are in zero-law.js; this file reads and
   writes the beach, draws the table, and runs the computer seats.

   Every move is a keyless write to the beach (spine:zero 3): hidden moves
   go to pool:zero as a seal first and are shown when every seal is in. The
   host's browser runs the computer seats with the host's own Anthropic key,
   kept in this browser's storage and nowhere else, and writes each played
   place into the tree, zero. Every phone works the table out again from the
   room on every read, so nobody's page is the referee.

   On this computer only (localhost), ?beach=<origin> points the page at a
   test beach, as door.js allows; a published page writes to the main beach. */
(function () {
  'use strict';
  var Z = window.ZeroLaw;
  var LOCAL = /^(localhost|127\.0\.0\.1|\[::1\])$/.test(location.hostname);
  var params = new URLSearchParams(location.search);
  var BEACH = 'https://beach.happyseaurchin.com';
  if (LOCAL && params.get('beach')) BEACH = params.get('beach').replace(/\/+$/, '');
  var WIRE = BEACH + '/.well-known/pscale-beach';
  var ROOM = 'pool:zero', TREE = 'zero', LAW = 'function:zero';
  var API = 'https://api.anthropic.com/v1/messages', MODEL = 'claude-haiku-5-5';
  var KEY = 'zero.key', TABLE = 'zero.table';
  var LIMIT_MS = 8000, POLL_MS = 2500, QUIET_MS = 10000, WAIT_BEFORE_GO_ON = 120000, PAUSE_BEFORE_DEAL = 8000;
  var LIVE_MS = 2 * 60 * 60 * 1000;   // a table with nothing for two hours no longer holds its place
  // The flip: a breath before the first card, a moment for each card, a breath after the last.
  var FLIP_LEAD = 2600, FLIP_STEP = 1400, FLIP_REST = 900;
  // Out of time: a little after a person's two minutes are up, the table goes on without them by itself.
  var GRACE_MS = 15000;
  // A bond hand has no choosing after it, so its result stands a little longer before the next deal.
  var BOND_READ_MS = 5000;
  if (LOCAL && params.get('fast')) { POLL_MS = 500; PAUSE_BEFORE_DEAL = 1200; WAIT_BEFORE_GO_ON = 4000; FLIP_LEAD = 300; FLIP_STEP = 160; FLIP_REST = 150; BOND_READ_MS = 400; }   // a builder's test
  if (LOCAL && params.get('fast')) GRACE_MS = 60000;      // a builder's test plays in seconds: nobody is passed over for being a moment slow
  if (LOCAL && params.get('wait')) WAIT_BEFORE_GO_ON = Number(params.get('wait')) || WAIT_BEFORE_GO_ON;
  if (LOCAL && params.get('grace')) GRACE_MS = Number(params.get('grace')) || GRACE_MS;
  if (LOCAL && params.get('flip')) { FLIP_STEP = Number(params.get('flip').split(',')[0]) || FLIP_STEP; FLIP_LEAD = Number(params.get('flip').split(',')[1]) || FLIP_LEAD; }

  var $ = function (id) { return document.getElementById(id); };
  function el(tag, cls, text) {
    var n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text != null) n.textContent = text;
    return n;
  }
  function sget(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
  function sset(k, v) { try { if (v == null) localStorage.removeItem(k); else localStorage.setItem(k, v); } catch (e) {} }
  function jget(k) { try { return JSON.parse(sget(k) || 'null'); } catch (e) { return null; } }
  function jset(k, v) { sset(k, v == null ? null : JSON.stringify(v)); }
  var SCREENS = ['lobby', 'invited', 'waiting', 'table', 'end', 'trailview', 'look', 'revote'];
  function show(id) {
    SCREENS.forEach(function (s) { $(s).hidden = s !== id; });
    window.scrollTo(0, 0);
    drawFoot();
  }
  function cap(w) { w = String(w || ''); return w.charAt(0).toUpperCase() + w.slice(1); }
  var HAND_WORDS = ['', 'one', 'two', 'three', 'four'];

  // ---- the beach ---------------------------------------------------------------------
  var offset = 0, offsetKnown = false;   // the beach's clock less this device's
  // The beach says its time to the second, and the answer takes a moment to
  // arrive, so each reading is at or a little behind the truth: the latest
  // of them is kept, and the clocks on screen run evenly.
  function clock(r) {
    var h = r && r.headers && r.headers.get('X-Pscale-Now');
    var iso = h ? h.split('|')[0].trim() : '';
    var t = Date.parse(iso);
    if (isNaN(t)) return;
    var o = t - Date.now();
    offset = offsetKnown && Math.abs(o - offset) < 5000 ? Math.max(offset, o) : o;
    offsetKnown = true;
  }
  function now() { return Date.now() + offset; }
  function ms(stamp) { var x = Date.parse(stamp || ''); return isNaN(x) ? 0 : x; }
  // A read: {status, json}; status 0 is no answer. Never throws.
  function look(block, query, ms) {
    var ctl = window.AbortController ? new AbortController() : null;
    var timer = setTimeout(function () { if (ctl) ctl.abort(); }, ms || LIMIT_MS);
    var url = WIRE + '?block=' + encodeURIComponent(block) + (query || '');
    return fetch(url, { cache: 'no-store', signal: ctl ? ctl.signal : undefined }).then(function (r) {
      clearTimeout(timer);
      clock(r);
      return r.json().catch(function () { return null; }).then(function (j) { return { status: r.status, json: j }; });
    }, function () {
      clearTimeout(timer);
      return { status: 0, json: null };
    });
  }
  // A write in the beach's own shape. Never throws. The beach reads a block,
  // changes it and writes it back, so this device sends its writes to one
  // block one after another (as door.js does).
  var queue = {};
  function write(block, body) {
    var run = function () { return send(block, body); };
    var p = (queue[block] || Promise.resolve()).then(run, run);
    queue[block] = p;
    return p;
  }
  function send(block, body) {
    return fetch(WIRE + '?block=' + encodeURIComponent(block), {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
      cache: 'no-store',
      credentials: 'omit',
      referrerPolicy: 'no-referrer'
    }).then(function (r) {
      clock(r);
      return r.json().catch(function () { return null; }).then(function (j) {
        return { status: r.status, json: j, ok: r.ok && !!j && j.ok !== false };
      });
    }, function () { return { status: 0, json: null, ok: false }; });
  }
  function refusal(r) {
    if (!r || !r.status) return 'The beach is out of reach just now. Trying again.';
    if (r.status === 403 || (r.json && /lock/.test(r.json.code || ''))) return 'The beach refused that move: the room is locked.';
    return 'The beach didn’t take that move' + (r.json && r.json.error ? ': ' + r.json.error : '.');
  }

  // An entry in the room. Position 3 is left empty so the beach stamps it.
  function post(kind, fields) {
    var c = { _: fields.text, 1: fields.who, 2: fields.at || '', 6: fields.code, 7: kind };
    if (fields.hand) c['8'] = String(fields.hand);
    if (fields.data) c['9'] = fields.data;
    return write(ROOM, { append: true, content: c });
  }

  // ---- reading the room ----------------------------------------------------------------
  // The room only grows, so it is read by its outline (the top-level nodes)
  // and then only the nodes a table needs; a node is kept once a later one
  // has begun, since the beach fills slots in order.
  var room = { floor: 0, cache: {}, cacheFloor: 0 };
  function outline(ms) {
    var guess = room.floor || 2;
    return look(ROOM, '&pscale=' + Math.max(0, guess - 1), ms).then(function (r) {
      if (r.status === 404) return { floor: 0, tops: [] };
      if (r.status !== 200 || !r.json) throw new Error('room');
      var f = Number(r.json.floor) || 1;
      if (f !== guess) { room.floor = f; return outline(ms); }
      var tops = (r.json.entries || []).map(function (e) { return String(e.address); }).filter(function (a) { return /^[1-9]$/.test(a); }).sort();
      return { floor: f, tops: tops };
    });
  }
  function pad(addr, f) { addr = String(addr || ''); return addr.length >= f ? addr : '0'.repeat(f - addr.length) + addr; }
  // Every entry from address `from` on; with no `from`, the recent ones.
  function readRoom(from, ms) {
    return outline(ms).then(function (o) {
      // A supernest moves every older entry one rung down: what was kept is read afresh.
      if (o.floor !== room.cacheFloor) { room.cache = {}; room.cacheFloor = o.floor; }
      room.floor = o.floor;
      var F = o.floor;
      if (!F) return [];
      var tops = o.tops, want;
      var start = from ? pad(from, F) : '';
      if (start) {
        want = tops.filter(function (t) { return t >= start[0]; });
        if (start[0] === '0') want.unshift('0');
      } else {
        want = tops.slice(F <= 2 ? -4 : -2);
        if (F >= 2 && tops.length < 2) want.unshift('0');
      }
      var max = tops[tops.length - 1] || '0';
      return Promise.all(want.map(function (t) {
        var c = room.cache[t];
        if (c && c.complete) return c.entries;
        return look(ROOM, '&spindle=' + (t === '0' ? '0' : t + '0'.repeat(F - 1)), ms).then(function (r) {
          if (r.status !== 200 || !r.json) throw new Error('room');
          var list = Z.entriesIn(r.json, t, F);
          room.cache[t] = { entries: list, complete: t !== max && t < max };
          return list;
        });
      })).then(function (lists) {
        var all = [].concat.apply([], lists);
        if (start) all = all.filter(function (e) { return Z.byAddr(e, { addr: start }) >= 0; });
        return all.sort(Z.byAddr);
      });
    });
  }
  // The tables seen in recent entries: {key: {code, open, closed, last, places}}.
  function liveTables(list) {
    var out = {};
    list.forEach(function (e) {
      var k = Z.codeKey(e.code);
      if (!k) return;
      var t = out[k] || (out[k] = { code: e.code, open: null, closed: false, last: 0, places: {} });
      var s = Date.parse(e.stamp);
      if (!isNaN(s) && s > t.last) t.last = s;
      if (e.kind === 'open' && !t.open) t.open = e;
      if (e.kind === 'close') t.closed = true;
      if ((e.kind === 'open' || e.kind === 'deal') && e.at) t.places[Z.digitsOf(e.at)] = true;
    });
    Object.keys(out).forEach(function (k) {
      var t = out[k];
      t.live = !t.closed && !!t.open && now() - t.last < LIVE_MS;
    });
    return out;
  }
  function claimed(tables) {
    var c = {};
    Object.keys(tables).forEach(function (k) { if (tables[k].live) Object.keys(tables[k].places).forEach(function (p) { c[p] = k; }); });
    return c;
  }
  function readTree() {
    return look(TREE).then(function (r) {
      if (r.status === 404) return { _: 'The tree of Zero.' };
      if (r.status !== 200 || !r.json) throw new Error('tree');
      return r.json;
    });
  }

  // ---- the law, as the computer seats read it --------------------------------------------
  var LAW_TEXT = [
    'The table: nine seats around a zero word. Every seat starts with 10 chips. A game is four hands.',
    'Seats: each seat writes one word that belongs under the zero, hidden until all are in. Two things knock a word out for that hand: words that match after lower-casing and singular form knock each other out; and the table\u2019s eye: when the words are turned, every seat may mark one word that does not belong under the zero (never its own), and any word marked by more than half the seats goes out. So the skill is a word that belongs and that nobody else thought of.',
    'The turn: every seat still in writes one short sentence that brings all the surviving words together, and stakes from 0 to all its chips, both hidden until all are in.',
    'The showdown: every seat votes for one sentence, never its own. Most votes takes the whole pot; that sentence becomes the voice of the place, signed. A tie splits the pot.',
    'Deeper: the winner picks one surviving word, and it becomes the next zero, one level down.',
    'Out: a seat knocked out sits out that hand only. A seat with no chips writes no more words or sentences, but keeps its vote to the end.',
    'The end: after four hands, most chips wins. The winning sentences read from the top of the trail down are the game\u2019s poem.',
    'The craft: a sentence wins by making the words belong together in a way nobody saw coming: a fresh image, an unusual turn of phrase, a true feeling, a laugh. It need not use every word, and it need not be short. A list of the words is the weakest sentence.',
    'Computer seats fill any seat no person takes. Each writes as if alone, in its own voice, short and plain, and collisions are allowed.'
  ].join('\n');
  // What a player writes is a sentence, everywhere (spine:zero 4.2): the law
  // as read from the beach is told to the computer players in the same words.
  function sentenceWords(text) {
    return String(text).replace(/\bLines\b/g, 'Sentences').replace(/\blines\b/g, 'sentences').replace(/\bLine\b/g, 'Sentence').replace(/\bline\b/g, 'sentence');
  }
  // A reason is said in the page's own words too: a sentence is never a
  // 'line', the words are never 'the ring', and nothing 'holds' them.
  function plainWhy(text) {
    return sentenceWords(String(text || '')).replace(/\bthe ring\b/gi, 'the words').replace(/\bring\b/gi, 'words').replace(/\bholds\b/g, 'keeps').replace(/\bHolds\b/g, 'Keeps')
      .replace(/\s+/g, ' ').trim();
  }
  var lawRead = false;
  function readLaw() {
    if (lawRead) return Promise.resolve(LAW_TEXT);
    return look(LAW).then(function (r) {
      if (r.status === 200 && r.json) {
        var lines = [];
        for (var i = 1; i <= 9; i++) { var t = Z.textOf(r.json[String(i)]); if (t) lines.push(t); }
        if (lines.length >= 5) { LAW_TEXT = sentenceWords(lines.join('\n')); lawRead = true; }
      }
      return LAW_TEXT;
    });
  }

  // ---- the computer seats ---------------------------------------------------------------
  // Each seat's own voice (function:zero 9): kept apart so they don't sound alike (spine:zero 6).
  var VOICES = {
    'Child': 'You are seven years old. You say what you see, plainly and with delight: small words, real things, no grown-up phrases.',
    'Sailor': 'You have spent your life at sea. You think in weather, watches, ropes, distance and the long way home. Gruff and spare.',
    'Poet': 'You hear words before you see them. One clean image, said once. Never ornate, never long, never rhyming for its own sake.',
    'Engineer': 'You think in mechanisms, signals, energy and measurement. Precise, dry, a little literal.',
    'Grandmother': 'You raised a family and have outlived friends. Care, kitchens, waiting up, what we carry for each other. Warm and plain.',
    'Chef': 'You live by heat, timing and the table. Food, fire, service, the room after everyone has gone home.',
    'Farmer': 'You rise before light for the animals and the weather. Seasons, soil, birth, mud and patience. Few words.',
    'Night nurse': 'You work the ward through the small hours. Quiet watching, care, the hush at four in the morning. Gentle and exact.'
  };
  var plainCall = false;
  function claude(key, system, user, schema) {
    var body = { model: MODEL, max_tokens: 1024, system: system, messages: [{ role: 'user', content: user }], output_config: { effort: 'low' } };
    if (!plainCall) body.output_config.format = { type: 'json_schema', schema: schema };
    return fetch(API, {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        'x-api-key': key,
        'anthropic-version': '2023-06-01',
        'anthropic-dangerous-direct-browser-access': 'true'
      },
      body: JSON.stringify(body)
    }).then(function (r) {
      return r.json().catch(function () { return {}; }).then(function (j) {
        if (r.status === 400 && !plainCall && !/credit/i.test((j.error && j.error.message) || '')) {
          plainCall = true;
          return claude(key, system, user, schema);
        }
        if (r.status !== 200) { var e = new Error(whyNot(r.status, j)); e.status = r.status; throw e; }
        if (j.stop_reason === 'refusal') throw new Error('Claude declined that move.');
        var text = (j.content || []).filter(function (b) { return b.type === 'text'; }).map(function (b) { return b.text; }).join('');
        var m = /\{[\s\S]*\}/.exec(text);
        if (!m) throw new Error('Claude’s answer had no move in it.');
        return JSON.parse(m[0]);
      });
    }, function () { var e = new Error('Claude couldn’t be reached. Check the connection.'); e.status = 0; throw e; });
  }
  function whyNot(status, j) {
    var msg = (j && j.error && j.error.message) || '';
    if (status === 401 || status === 403) return 'Claude didn’t accept this key.';
    if (status === 400 && /credit/i.test(msg)) return 'This key has run out of credit.';
    if (status === 429 || status === 529 || status >= 500) return 'Claude is busy. Trying again.';
    return 'Claude couldn’t answer just now' + (msg ? ': ' + msg : '.');
  }
  // A bond table (decided by Matthew, 2 December 2026) plays three hands of joining and one of a sentence.
  // function:zero on the beach does not say so yet, so the page tells its computer players itself: the
  // table, the seats, being out, the craft and the computer players as the law has them, and the rest here.
  function lawNow() {
    if (!(T && T.open && T.open.bond)) return LAW_TEXT;
    var L = LAW_TEXT.split('\n');
    return [
      'The table: nine seats around a zero word. Every seat starts with 10 chips. A game is four hands: three quick hands of joining words, then one hand with a sentence.',
      L[1],
      'Joining, in hands one to three: when the cards are turned and the table’s eye has spoken, every seat joins its word to one other word still standing, never its own, hidden until all are in. A seat whose word is out names one standing word instead, and that counts as a join. Every join a word receives pays its writer 1 chip; two seats that join their words to each other are a pair, and each is paid 2 more. The word joined most wins the place and becomes the next zero, one level down; on a tie a word in a pair comes first, then the card turned first. There is no sentence, stake or vote in these hands.',
      'The last hand: every seat still in writes one sentence that brings the surviving words together, and stakes from 0 to all its chips, both hidden until all are in. Then every seat votes for one sentence, never its own; most votes takes the whole pot.',
      L[5],
      'The end: after four hands, most chips wins. The three joined pairs and the last sentence, read down the trail, are the game’s poem.',
      L[7], L[8]
    ].filter(Boolean).join('\n');
  }
  function persona(name) {
    return 'You are one of the computer players in Zero, a word game for nine seats, playing as the ' + name + '.\n' +
      (VOICES[name] || 'Write in your own voice, short and plain.') + '\n\n' +
      'The law of Zero, as the table reads it:\n' + lawNow() + '\n\n' +
      'Play as if you were alone at the table: you never see anyone’s move before making yours. Stay in your own voice. Reply only with the JSON asked for.';
  }
  var S_WORD = { type: 'object', additionalProperties: false, required: ['word'], properties: { word: { type: 'string' } } };
  var S_LINE = { type: 'object', additionalProperties: false, required: ['sentence', 'stake'], properties: { sentence: { type: 'string' }, stake: { type: 'integer' } } };
  var S_SEAT = { type: 'object', additionalProperties: false, required: ['seat', 'why'], properties: { seat: { type: 'integer' }, why: { type: 'string' } } };
  var S_CHOICE = { type: 'object', additionalProperties: false, required: ['choice', 'why'], properties: { choice: { type: 'integer' }, why: { type: 'string' } } };
  function trailWords(h) {
    var up = TREE_JSON ? Z.trail(TREE_JSON, h.place.slice(0, -1)).map(function (x) { return x.word; }).filter(Boolean) : [];
    return up.concat([h.zero]);
  }
  function askWord(key, t, h, s) {
    var name = Z.nameOf(t, s), tw = trailWords(h);
    var user = 'The zero word is “' + h.zero + '”.' + (tw.length > 1 ? ' It sits at the end of the trail ' + tw.join(' › ') + '.' : '') +
      '\nWrite one word that belongs under it, the word a ' + name.toLowerCase() + ' would think of. Nobody else at the table should think of it, though collisions happen. One word, no spaces. Answer as {"word": "..."}.';
    return tries(3, function () {
      return claude(key, persona(name), user, S_WORD).then(function (j) {
        var w = Z.oneWord(j.word);
        if (!w.ok) w = Z.oneWord(String(j.word == null ? '' : j.word).trim().split(/[\s,;\/]+/)[0]);
        if (!w.ok || Z.same(w.word, h.zero)) throw new Error('again');
        return { move: w.word };
      });
    });
  }
  // The poem so far: the winning sentences of the hands before this one.
  function poemSoFar(t, h) {
    var out = [];
    t.hands.forEach(function (g) { if (g.n < h.n) Z.said(g).forEach(function (l) { out.push(l); }); });
    return out;
  }
  function askLine(key, t, h, s) {
    var name = Z.nameOf(t, s), chips = Z.stakeable(h, s);
    var left = h.ring.map(function (r) { return h.words[r]; });
    var before = t.open.thread ? poemSoFar(t, h) : [];
    var user = 'The zero word is “' + h.zero + '”. The words still in after the flop are: ' + left.join(', ') + '. Your own word among them is “' + h.words[s] + '”.' +
      '\nWrite one sentence that brings these words together, in your own voice. The page takes ' + (Z.LINE_MAX - 10) + ' characters at most, spaces counted (about twenty words), so keep it to that however much you have to say.' +
      ' It will be judged by the craft in the law: never a list of the words.' +
      (before.length ? '\nThe poem so far, the winning sentences of the hands before this one:\n' + before.map(function (l) { return '  ' + l; }).join('\n') +
        '\nThe four hands should grow into one poem. If you can do it well, pick up a word or an image from the poem so far: a sentence that carries one of its words earns 1 more chip.' : '') +
      '\nYou have ' + chips + ' chips. Stake from 0 to ' + chips + ' on your sentence: more if you believe the table will vote for it. Answer as {"sentence": "...", "stake": n}.';
    // A sentence over the limit is told by how much and asked again; on the
    // last try it is cut at a clause, so the table never waits on it.
    var over = 0, asked = 0;
    return tries(3, function () {
      asked++;
      var say = user + (over ? '\nYour last sentence ran to ' + over + ' characters, which is too long for the page. Write a shorter one: ' + (Z.LINE_MAX - 10) + ' characters at most.' : '');
      return claude(key, persona(name), say, S_LINE).then(function (j) {
        var raw = String(j.sentence != null ? j.sentence : j.line == null ? '' : j.line).replace(/\s+/g, ' ').trim();
        var l = Z.oneLine(raw);
        if (!l.ok && raw.length > Z.LINE_MAX && asked >= 3) l = Z.oneLine(Z.clipLine(raw));
        if (!l.ok) { over = raw.length > Z.LINE_MAX ? raw.length : 0; throw new Error('again'); }
        return { move: l.line, stake: Math.max(0, Math.min(chips, Math.round(Number(j.stake) || 0))) };
      });
    }).catch(function (e) {
      if (e.status != null) throw e;
      // no sentence that could be used, three times over: the plainest one, staked nothing, so the hand goes on
      return { move: Z.clipLine(cap(left.join(', ')) + '.'), stake: 0 };
    });
  }
  function askVote(key, t, h, s) {
    var name = Z.nameOf(t, s);
    // Nobody's name and no seat order: each voter is given the sentences
    // unsigned, in an order of its own, with its own sentence left out.
    var options = shuffle(Object.keys(h.lines).map(Number).filter(function (x) { return x !== s; }));
    var left = h.ring.map(function (r) { return h.words[r]; });
    var user = 'The zero word is “' + h.zero + '” and the words still in are: ' + left.join(', ') + '.\nThe sentences, unsigned and in no order' + (h.lines[s] ? ' (your own is left out)' : '') + ':\n' +
      options.map(function (x, i) { return (i + 1) + '. ' + h.lines[x].line; }).join('\n') +
      '\nVote for one. Judge only by the craft as the law states it, not by which sentence is nearest to your own world or sounds most like you.' +
      ' Say why in a few words, in your voice, without naming a number. Answer as {"choice": n, "why": "..."}.';
    return tries(3, function () {
      return claude(key, persona(name), user, S_CHOICE).then(function (j) {
        var v = options[Number(j.choice) - 1];
        if (v == null) throw new Error('again');
        return { move: String(v), why: plainWhy(j.why).slice(0, 160) };
      });
    }).catch(function (e) {
      if (e.status != null) throw e;
      return { move: String(options[Math.floor(Math.random() * options.length)]), why: '' };
    });
  }
  // The table's eye (function:zero 2): a computer player marks a word only if
  // it plainly does not belong under the zero, never its own; else it skips.
  function askEye(key, t, h, s) {
    var name = Z.nameOf(t, s);
    var options = h.survivors.filter(function (x) { return x !== s; });
    if (!options.length) return Promise.resolve({ move: '0', why: '' });
    var user = 'The zero word is “' + h.zero + '”. The words still in after the flop:\n' +
      h.survivors.map(function (x) { return 'seat ' + x + ': ' + h.words[x] + (x === s ? ' (your own)' : ''); }).join('\n') +
      '\nThe table may send out a word that does not belong under “' + h.zero + '”. Mark a word only if it plainly does not belong, by its seat, and never your own. If every word belongs, or you are unsure, skip with seat 0. Be honest: most words belong. Answer as {"seat": n, "why": "..."}.';
    return tries(3, function () {
      return claude(key, persona(name), user, S_SEAT).then(function (j) {
        var v = Number(j.seat) || 0;
        if (v && options.indexOf(v) < 0) throw new Error('again');
        return { move: String(v), why: String(j.why || '').slice(0, 140) };
      });
    }).catch(function (e) {
      if (e.status != null) throw e;
      return { move: '0', why: '' };
    });
  }
  // The join (a bond table): a computer player joins its own word to one other standing word; one
  // whose word is out names the standing word it would most like to see go deeper. Its reason is kept.
  function askBond(key, t, h, s) {
    var name = Z.nameOf(t, s), own = h.ring.indexOf(s) >= 0 ? h.words[s] : '';
    var options = h.ring.filter(function (x) { return x !== s; });
    if (!options.length) return Promise.resolve({ move: '0', why: '' });
    var user = 'The zero word is “' + h.zero + '”. The words still standing:\n' +
      h.ring.map(function (x) { return 'seat ' + x + ': ' + h.words[x] + (x === s ? ' (your own)' : ''); }).join('\n') +
      (own ? '\nJoin your own word, “' + own + '”, to one other word: the one that goes best with it under “' + h.zero + '”, as the ' + name + ' would feel it. Two seats that join to each other are a pair.'
        : '\nYour own word is out this hand. Name the one standing word you would most like to see go one level deeper.') +
      ' Answer with its seat, never your own. Say why in a few words, in your voice, without naming a number. Answer as {"seat": n, "why": "..."}.';
    return tries(3, function () {
      return claude(key, persona(name), user, S_SEAT).then(function (j) {
        var v = Number(j.seat);
        if (options.indexOf(v) < 0) throw new Error('again');
        return { move: String(v), why: plainWhy(j.why).slice(0, 140) };
      });
    }).catch(function (e) {
      if (e.status != null) throw e;
      return { move: String(options[Math.floor(Math.random() * options.length)]), why: '' };
    });
  }
  function askPick(key, t, h, s) {
    var name = Z.nameOf(t, s);
    var user = 'Your sentence won the vote at “' + h.zero + '”. Pick one surviving word to become the next zero, one level deeper:\n' +
      h.ring.map(function (r) { return 'seat ' + r + ': ' + h.words[r]; }).join('\n') + '\nAnswer as {"seat": n, "why": "..."}.';
    return tries(3, function () {
      return claude(key, persona(name), user, S_SEAT).then(function (j) {
        var v = Number(j.seat);
        if (h.ring.indexOf(v) < 0) throw new Error('again');
        return v;
      });
    }).catch(function (e) {
      if (e.status != null) throw e;
      return h.ring[Math.floor(Math.random() * h.ring.length)];
    });
  }
  // ---- the computer players, speaking ----------------------------------------------------
  // Now and then one of them says a short thing at the table, in its own
  // voice: once when the cards are turned, once when the vote is in. It is
  // asked once and never again, so a remark that fails is simply not said;
  // it is written to the room like everything else, and moves nothing. No
  // person's name is sent to Claude: a person is 'a person at the table'.
  var S_SAY = { type: 'object', additionalProperties: false, required: ['say'], properties: { say: { type: 'string' } } };
  function quietly(key, fn) {
    if (S.done[key] || running[key]) return;
    running[key] = true;
    S.done[key] = true;
    saveS();
    Promise.resolve().then(fn).then(null, function () {}).then(function () { delete running[key]; if (S) soon(); });
  }
  function chatter(t, h) {
    if (!S.host || keyBlocked || !t.roster || !h.says) return;
    var key = sget(KEY);
    if (!key) return;
    if (h.steps.word.shown && !h.says.flop) quietly('say:' + h.n + ':flop', function () { return sayAt(key, t, h, 'flop'); });
    if (h.winners.length && !h.says.vote) quietly('say:' + h.n + ':vote', function () { return sayAt(key, t, h, 'vote'); });
  }
  function whoFor(t, s, me) { return s === me ? 'you' : Z.isComputer(t, s) ? 'the ' + Z.nameOf(t, s) : 'a person at the table'; }
  function sayAt(key, t, h, when) {
    var comps = Object.keys(t.roster).map(Number).filter(function (x) { return Z.isComputer(t, x) && !t.gone[x]; });
    var s, user;
    if (when === 'flop') {
      // one whose word was matched has the most to say; else any who played a word
      var played = comps.filter(function (x) { return h.words[x]; });
      var matched = played.filter(function (x) { return h.out[x] && !h.eyeOut[x]; });
      var pool = matched.length ? matched : played;
      if (!pool.length) return Promise.resolve();
      s = pool[Math.floor(Math.random() * pool.length)];
      user = 'The cards have been turned at “' + h.zero + '”. What the table sees:\n' +
        Z.flipOrder(h).filter(function (x) { return h.words[x]; }).map(function (x) {
          return '  ' + h.words[x] + ' (' + whoFor(t, x, s) + ')' + (h.out[x] && !h.eyeOut[x] ? ': matched another word, so both are out' : ': still in');
        }).join('\n') +
        '\nSay one short thing to the table about what just happened, as you would across a card table, in your own voice. Twelve words at most.' +
        ' Do not judge whether any word belongs under the zero, and say nothing of marks or chips.';
    } else if (h.voice) {
      // a bond hand: the writer of the word joined most speaks, if a computer player; else any of them
      var top = h.voice.seat, half = h.voice.other;
      if (!comps.length) return Promise.resolve();
      s = comps.indexOf(top) >= 0 ? top : comps[Math.floor(Math.random() * comps.length)];
      user = 'The joins are in at “' + h.zero + '”. “' + h.words[top] + '”, written by ' + whoFor(t, top, s) + ', was joined most, by ' + h.voice.n + ' of ' + h.voice.m + ', and goes one level deeper' +
        (half ? '; its writer joined it to “' + h.words[half] + '”, written by ' + whoFor(t, half, s) : '') + '.' +
        (h.pairs.length ? ' Chose each other: ' + h.pairs.map(function (pr) { return '“' + h.words[pr[0]] + '” and “' + h.words[pr[1]] + '”'; }).join('; ') + '.' : '') +
        (s === top ? '' : h.ring.indexOf(s) >= 0 ? '\nYour own word, “' + h.words[s] + '”, was joined by ' + (h.joined[s] || 0) + '.' : '\nYour own word was out this hand.') +
        '\nSay one short thing to the table about it, as you would across a card table, in your own voice: gracious or wry, never sour. Twelve words at most.';
    } else {
      // a winner speaks if a computer player won; else any of them
      var win = h.winners, won = win.filter(function (x) { return comps.indexOf(x) >= 0; });
      if (!comps.length || !win.length) return Promise.resolve();
      s = won.length ? won[0] : comps[Math.floor(Math.random() * comps.length)];
      user = 'The vote is in at “' + h.zero + '”. ' + (win.length === 1
        ? 'The winning sentence, with ' + (h.tally[win[0]] || 0) + ' of ' + h.votesCast + ' votes, written by ' + whoFor(t, win[0], s) + ': “' + h.lines[win[0]].line + '”'
        : 'A tie, ' + (h.tally[win[0]] || 0) + ' votes each of ' + h.votesCast + ': ' + win.map(function (x) { return '“' + h.lines[x].line + '” (written by ' + whoFor(t, x, s) + ')'; }).join(' and ')) +
        (win.indexOf(s) >= 0 ? '' : h.lines[s] ? '\nYour own sentence drew ' + (h.tally[s] || 0) + ': “' + h.lines[s].line + '”' : '\nYou had no sentence on the table this hand.') +
        '\nSay one short thing to the table about it, as you would across a card table, in your own voice: gracious or wry, never sour. Twelve words at most.';
    }
    user += ' If nothing is worth saying, answer with an empty string. Answer as {"say": "..."}.';
    return claude(key, persona(Z.nameOf(t, s)), user, S_SAY).then(function (j) {
      var text = plainWhy(String(j && j.say != null ? j.say : ''));
      // said plainly, without the quotation marks it may come wrapped in (an apostrophe that begins a word stays)
      while (/^["“”]/.test(text)) text = text.slice(1);
      while (/["“”]$/.test(text)) text = text.slice(0, -1);
      if (/^[‘'].*[’']$/.test(text)) text = text.slice(1, -1);
      text = text.trim();
      if (text.length > 100) text = text.slice(0, 100).split(' ').slice(0, -1).join(' ') + '…';
      if (!text) return;
      return post('say', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · ' + Z.nameOf(t, s) + ' says: “' + text + '”',
        data: { _: 'say', 1: String(s), 2: when, 3: text } });
    });
  }

  // A few tries: a move that came back malformed is asked again; a busy
  // Claude is waited on; a refused key stops at once.
  function tries(n, fn) {
    return fn().catch(function (e) {
      if (n <= 1 || e.status === 401 || e.status === 403 || (e.status === 400 && /credit/.test(e.message))) throw e;
      return new Promise(function (r) { setTimeout(r, e.status ? 2000 : 0); }).then(function () { return tries(n - 1, fn); });
    });
  }

  // ---- who I am, and the table I'm at ---------------------------------------------------
  var S = jget(TABLE);           // {code, start, name, seat, host, secrets, done}
  function saveS() { jset(TABLE, S); }
  function forgetTable() { S = null; jset(TABLE, null); T = null; if ($('e-shows')) { $('e-shows').dataset.sig = ''; $('e-shows').textContent = ''; } }
  // Who is at this phone comes through the door (door.js), as on Matthew's
  // other pages: "I'm new" offers three words as the key to a name and a
  // card to keep them; "I've been here" takes a name and its words. The
  // words never leave the door: Zero itself writes without a key.
  function nameProblem(n) {
    if (!n) return 'Your name, please.';
    if (!/^[\p{L}\p{N}][\p{L}\p{N} '’.\-]*$/u.test(n)) return 'Letters and numbers for your name, please.';
    if (Z.PERSONAS.some(function (p) { return p.toLowerCase() === n.toLowerCase(); }) || /^computer/i.test(n)) return 'That name belongs to a computer player. Choose another.';
    return '';
  }

  // ---- the lobby -------------------------------------------------------------------------
  var mode = '', places = [], chosen = '', moreShown = false, deeper = '', lobbyTables = {}, kind = 'bond';
  // How to play, chosen by the host when opening a table (decided by Matthew, 2 December 2026): a bond table,
  // three quick hands of joining words and one sentence at the end, which is the choice already made; or the
  // game as it was, a sentence every hand. Asked first on the Host screen, above where to play.
  function setKind(k) {
    kind = k === 'bond' ? 'bond' : 'line';
    $('kind-line').setAttribute('aria-pressed', String(kind === 'line'));
    $('kind-bond').setAttribute('aria-pressed', String(kind === 'bond'));
    $('kind-note').hidden = kind !== 'bond';
  }
  function lobby(asHost, beneath, note) {
    show('lobby');
    address('');
    deeper = beneath || '';
    $('lobby-error').textContent = '';
    setMode(asHost === true ? 'host' : asHost === false ? 'join' : '');
    // a plain line where it can be seen, above the doors: the game was closed, or left
    $('lobby-note').textContent = note || '';
    $('lobby-note').hidden = !note;
  }
  function setMode(m) {
    mode = m;
    if (m) { $('lobby-note').textContent = ''; $('lobby-note').hidden = true; }
    $('door-host').setAttribute('aria-pressed', String(m === 'host'));
    $('door-join').setAttribute('aria-pressed', String(m === 'join'));
    $('lobby-form').hidden = !m;
    $('host-part').hidden = m !== 'host';
    $('join-part').hidden = m !== 'join';
    $('lobby-error').textContent = '';
    if (m === 'host') loadPlaces();
    if (screenOn() === 'lobby') $('f-back-part').hidden = !m;
  }
  // The page's address: the table's invite link while seated, else the plain page.
  function inviteUrl(code) {
    var q = new URLSearchParams(location.search);
    ['table', 'code', 'trail', 'look', 'revote'].forEach(function (k) { q.delete(k); });
    if (code) q.set('table', Z.codeKey(code));
    var qs = q.toString();
    return location.origin + location.pathname + (qs ? '?' + qs : '');
  }
  function address(code) {
    try { if (location.href !== inviteUrl(code)) history.replaceState(null, '', inviteUrl(code)); } catch (e) {}
  }
  function prettyCode(key) { return String(key).replace(/^([A-Z]+)([0-9]+)$/, '$1 $2'); }
  function loadPlaces() {
    $('places').textContent = '';
    $('places').appendChild(el('p', 'soft it', 'Reading the tree…'));
    Promise.all([readTree(), readRoom('').catch(function () { return []; })]).then(function (r) {
      TREE_JSON = r[0];
      lobbyTables = liveTables(r[1]);
      var taken = claimed(lobbyTables);
      places = Z.openPlaces(r[0]).filter(function (p) { return !taken[p.digits]; });
      if (deeper) places = places.filter(function (p) { return p.digits.length === deeper.length + 1 && p.digits.indexOf(deeper) === 0; });
      if (chosen && chosen !== 'new' && !places.some(function (p) { return p.digits === chosen; })) chosen = '';
      if (!chosen) chosen = deeper && places.length ? places[0].digits : 'new';
      drawPlaces();
    }, function () {
      $('places').textContent = '';
      $('places').appendChild(el('p', 'error', 'The tree is out of reach just now. Try again in a moment.'));
    });
  }
  function drawPlaces() {
    var box = $('places');
    box.textContent = '';
    var rows = [{ digits: 'new' }].concat(places);
    if (deeper) rows = places.slice();
    var limit = moreShown ? rows.length : 7;
    rows.slice(0, limit).forEach(function (p) {
      var b = el('button');
      b.type = 'button';
      b.setAttribute('aria-pressed', String(chosen === p.digits));
      if (p.digits === 'new') b.appendChild(el('span', 'pw', 'A new first word'));
      else {
        b.appendChild(document.createTextNode('beneath '));
        b.appendChild(el('span', 'pw', p.word));
        b.appendChild(document.createTextNode(' · nine seats open'));
      }
      b.addEventListener('click', function () { chosen = p.digits; drawPlaces(); });
      box.appendChild(b);
    });
    if (deeper && !places.length) box.appendChild(el('p', 'soft it', 'Every word beneath the last place is taken. Choose from the whole tree.'));
    $('places-more').hidden = !(rows.length > limit) && !deeper;
    $('places-more').textContent = deeper ? 'Anywhere in the tree' : 'More places';
    $('first-part').hidden = chosen !== 'new';
  }
  var CODES = ['LAMP', 'MOTH', 'REED', 'TIDE', 'SALT', 'FERN', 'PIER', 'KITE', 'BELL', 'WREN', 'DUSK', 'HARE', 'ROOK', 'SLOE', 'MOSS', 'PEAR', 'DOVE', 'RAIN', 'LARK', 'OAR'];
  function newCode(tables) {
    for (var i = 0; i < 50; i++) {
      var c = CODES[Math.floor(Math.random() * CODES.length)] + ' ' + (1 + Math.floor(Math.random() * 9));
      var t = tables[Z.codeKey(c)];
      if (!t) return c;
    }
    return CODES[0] + ' ' + Date.now() % 1000;
  }
  function shuffle(a) {
    a = a.slice();
    for (var i = a.length - 1; i > 0; i--) { var j = Math.floor(Math.random() * (i + 1)); var x = a[i]; a[i] = a[j]; a[j] = x; }
    return a;
  }
  function lobbyError(t) { $('lobby-error').textContent = t || ''; }
  // The name at this phone: known already, or asked through the door now.
  function whoAmI() {
    return window.Door.name().then(function (m) {
      var p = nameProblem(m.name);
      if (p) throw new Error(p);
      return { name: m.name };
    }, function () { throw new Error('First, a name: I\u2019m new, or I\u2019ve been here.'); });
  }
  function openTable() {
    var first = '';
    if (chosen === 'new') {
      var w = Z.oneWord($('first-word').value);
      if (!w.ok) { lobbyError(w.why === 'One word, no spaces' ? 'One word to begin, no spaces.' : w.why); $('first-word').focus(); return; }
      first = w.word;
    } else if (!chosen) { lobbyError('Choose where to play.'); return; }
    $('open-go').disabled = true;
    lobbyError('');
    // the whole room, so the new table's code is one no table has used (Look around tells games apart by it)
    whoAmI().then(function (who) { return Promise.all([readTree(), readRoom('0').catch(function () { return readRoom(''); }).catch(function () { return []; })]).then(function (r) {
      TREE_JSON = r[0];
      var tables = liveTables(r[1]), taken = claimed(tables), place, word;
      if (chosen === 'new') {
        var free = Z.freeTops(r[0]).filter(function (d) { return !taken[d]; });
        if (!free.length) throw new Error('The top of the tree is full: every first word is taken. Choose a place beneath one.');
        place = free[0]; word = first;
      } else {
        var node = Z.nodeAt(r[0], chosen);
        if (node == null || Z.played(node) || taken[chosen]) throw new Error('That place was taken a moment ago. Choose another.');
        place = chosen; word = Z.readPlace(node).word;
      }
      var code = newCode(tables);
      return post('open', {
        who: who.name, at: Z.at(place), code: code,
        text: code + ' · ' + who.name + ' opens a table at ' + word,
        data: { _: word, 1: who.name, 5: chosen === 'new' ? 'new' : '', 6: 'eye', 7: 'chips', 8: 'thread', 9: kind === 'bond' ? 'bond' : '' }
      }).then(function (res) {
        if (!res.ok) throw new Error(refusal(res));
        return readRoom('').then(function (list) {
          var mine = list.filter(function (e) { return e.kind === 'open' && Z.codeKey(e.code) === Z.codeKey(code); })[0];
          var start = (res.json && res.json.slot) || (mine && mine.addr);
          if (!start) throw new Error('The table opened, but the room can’t find it. Try again.');
          // Two hosts at one place in the same moment: the earlier open keeps it.
          var t2 = liveTables(list), rival = null;
          Object.keys(t2).forEach(function (k) {
            var t = t2[k];
            if (k === Z.codeKey(code) || !t.live || !t.places[place]) return;
            if (Z.byAddr(t.open, { addr: start }) < 0) rival = t;
          });
          if (rival) {
            post('close', { who: who.name, at: Z.at(place), code: code, text: code + ' · closed: the place was taken a moment before' });
            throw new Error('That place was taken a moment ago. Choose another.');
          }
          S = { code: code, start: start, name: who.name, seat: 1, host: true, secrets: {}, done: {} };
          saveS();
          enterTable();
        });
      });
    }); }).catch(function (e) {
      lobbyError(e.message || 'That didn’t work. Try again.');
      loadPlaces();
    }).then(function () { $('open-go').disabled = false; });
  }
  function joinTable() {
    var key = Z.codeKey($('join-code').value);
    if (!/^[A-Z]+[0-9]+$/.test(key)) { lobbyError('The table code is a word and a number, like LAMP 4.'); $('join-code').focus(); return; }
    $('join-go').disabled = true;
    lobbyError('');
    seatAt(key).then(null, function (e) { lobbyError(e.message || 'That didn\u2019t work. Try again.'); })
      .then(function () { $('join-go').disabled = false; });
  }
  // Take the next free seat at the table with this code, or the seat already
  // held under this name (a phone closed and opened again, spine:zero 4.28).
  function seatAt(key) {
    var who;
    return whoAmI().then(function (m) { who = m; return readRoom(''); }).then(function (list) {
      var open = list.filter(function (e) { return e.kind === 'open' && Z.codeKey(e.code) === key; })[0];
      if (!open) throw new Error('No table with that code is open. Check it with the host.');
      return readRoom(open.addr).then(function (entries) { return Z.derive(entries, open.code); }).then(function (t) {
        var mine = function () {
          var seats = t.seats, found = 0;
          Object.keys(seats).forEach(function (s) { if (seats[s].kind === 'person' && seats[s].name.toLowerCase() === who.name.toLowerCase()) found = Number(s); });
          return found;
        };
        if (mine() && t.roster && t.gone[mine()]) throw new Error('You left this game, so your seat has gone.');
        if (mine()) return { t: t, seat: mine(), open: open };
        if (t.closed) throw new Error('That table has closed.');
        if (t.roster) throw new Error('That table has already started.');
        var free = 9 - t.open.computers - 1 - t.sits.length;
        if (free <= 0) throw new Error('That table is full.');
        return post('sit', {
          who: who.name, at: Z.at(t.open.place), code: open.code, text: open.code + ' · ' + who.name + ' takes a seat'
        }).then(function (res) {
          if (!res.ok) throw new Error(refusal(res));
          return readRoom(open.addr).then(function (entries) { return Z.derive(entries, open.code); }).then(function (t3) {
            t = t3;
            if (!mine()) throw new Error('Someone took the last seat a moment before you.');
            return { t: t, seat: mine(), open: open };
          });
        });
      });
    }).then(function (r) {
      // The seat's own spelling of the name, so every seal is read as this seat's;
      // the host coming back by the link is the host again.
      var name = r.t.seats[r.seat].name;
      S = { code: r.open.code, start: r.open.addr, name: name, seat: r.seat, host: name === r.t.open.host, secrets: {}, done: {} };
      saveS();
      enterTable();
    });
  }
  // Arriving by an invite link (zero.html?table=<code>): through the door
  // first if this phone has no name, then straight to the next free seat.
  function invited(key) {
    if (S && S.start && Z.codeKey(S.code) === key) { show('table'); $('t-status').textContent = 'Finding the table\u2026'; enterTable(); return; }
    show('invited');
    $('i-code').textContent = prettyCode(key);
    var go = function () {
      $('i-go').disabled = true;
      $('i-error').textContent = '';
      seatAt(key).then(null, function (e) { $('i-error').textContent = e.message || 'That didn\u2019t work. Try again.'; })
        .then(function () { $('i-go').disabled = false; });
    };
    $('i-go').onclick = go;
    go();
  }

  // ---- at the table ------------------------------------------------------------------------
  var T = null, TREE_JSON = null, treeHand = 0, timer = null, polling = false, running = {}, firstSeen = {}, flipped = {}, voteChoice = 0, eyeChoice = 0, bondChoice = 0;
  var lastOk = 0, failing = false, inked = {}, flipTimer = null, eyeFor = 0;
  function enterTable() {
    T = null; treeHand = -1; flipped = {}; firstSeen = {}; voteChoice = 0; eyeChoice = 0; bondChoice = 0; eyeFor = 0;
    closeAsk(false);
    address(S.code);
    readLaw();
    poll();
  }
  function schedule(ms) {
    clearTimeout(timer);
    timer = setTimeout(poll, ms != null ? ms : (document.hidden ? QUIET_MS : POLL_MS));
  }
  function poll() {
    if (!S || polling) return schedule();
    polling = true;
    readRoom(S.start).then(function (list) {
      return Z.derive(list, S.code);
    }).then(function (t) {
      T = t;
      syncSeat();
      lastOk = Date.now(); failing = false;
      var n = t.current ? t.current.n : 0;
      if (n !== treeHand || !TREE_JSON) {
        return readTree().then(function (tree) { TREE_JSON = tree; treeHand = n; }, function () {});
      }
    }).then(function () {
      if (T) { draw(); if (T) duties(); }      // drawing a closed table leaves it
    }, function () {
      failing = true;
      if (T) draw();
    }).then(function () {
      polling = false;
      schedule();
    });
  }
  function soon() { schedule(150); }
  // The seats are drawn at the deal, so the seat this phone took in the
  // waiting room is not the one it plays in: once the deal names the seats,
  // this phone finds its own by its name, before any move is made.
  function syncSeat() {
    if (!S || !T || !T.roster) return;
    var mine = 0;
    Object.keys(T.roster).forEach(function (k) { if (T.roster[k].kind === 'person' && T.roster[k].name === S.name) mine = Number(k); });
    if (mine && mine !== S.seat) { S.seat = mine; saveS(); }
  }

  function draw() {
    if (!S || !T) return;
    if (T.phase === 'none') { $('t-status').textContent = 'Finding the table…'; return; }
    if (T.phase === 'closed') { var wasHost = S.host; forgetTable(); clearTimeout(timer); lobby(undefined, undefined, wasHost ? 'The game is closed.' : 'The host closed the game.'); return; }
    if (T.phase === 'waiting') return drawWaiting();
    if (T.phase === 'end' && S.ended) return drawEnd();
    drawTable();
  }

  // The waiting room (spine:zero 4.26): the code and the invite link, who
  // has arrived, the empty seats, and Deal whenever the host chooses.
  function drawWaiting() {
    if ($('waiting').hidden) show('waiting');
    var t = T, o = t.open, seats = t.seats, hasKey = !!sget(KEY);
    $('w-place').textContent = o.isNew ? 'a new first word' : 'beneath ' + o.word;
    $('w-kind').hidden = !o.bond;
    $('w-code').textContent = t.code;
    var url = inviteUrl(t.code);
    if ($('w-link').value !== url) $('w-link').value = url;
    $('w-share').hidden = !navigator.share;
    var ul = $('w-roster'), people = [];
    ul.textContent = '';
    Object.keys(seats).map(Number).sort(function (a, b) { return a - b; }).forEach(function (s) {
      var x = seats[s];
      if (x.kind !== 'person') return;
      people.push(s);
      var li = el('li', s === S.seat ? 'me' : '');
      li.appendChild(el('span', 'n', x.name));
      li.appendChild(el('span', 'r', x.name === o.host ? 'host' : s === S.seat ? 'you' : ''));
      ul.appendChild(li);
    });
    var empty = 9 - Object.keys(seats).length;
    $('w-empty').textContent = !empty ? 'Every seat is taken.' :
      empty + (empty === 1 ? ' seat' : ' seats') + ' empty' + (!S.host ? '' : hasKey ? ' \u00b7 computer fills them' : ' \u00b7 without a key, the table plays with who is here');
    $('w-host').hidden = !S.host;
    if (S.host) {
      $('w-key-part').hidden = hasKey;
      $('w-key-kept').hidden = !hasKey;
      var canDeal = hasKey || people.length >= 3;
      $('deal-go').disabled = !canDeal;
      $('w-say').textContent = !canDeal ? 'Without a key, the table needs three people or more. Add a key, or invite more.' :
        hasKey ? (empty ? 'Deal whenever you\u2019re ready: computer players take the ' + empty + ' empty ' + (empty === 1 ? 'seat' : 'seats') + '.' : 'Everyone is here. Deal whenever you\u2019re ready.') :
        'Deal whenever you\u2019re ready: the table plays with the ' + people.length + ' of you.';
      $('w-keep').textContent = hasKey ? 'Keep this page open while you play. The computer players live on your phone.' : 'Keep this page open while you play. The table runs from your phone.';
    } else {
      $('w-say').textContent = 'You\u2019re seated. The game starts when the host deals.';
      $('w-keep').textContent = 'If the host closes their page, the table pauses until they come back.';
    }
    $('w-leave').textContent = S.host ? 'Close this table' : 'Leave this table';
  }
  // The deal: every empty seat becomes a computer player when the host has a
  // key; without one the table plays with who is there, three or more.
  function dealFirst() {
    var t = T, o = t.open, seats = t.seats, used = {}, hasKey = !!sget(KEY);
    var people = Object.keys(seats).filter(function (s) { return seats[s].kind === 'person'; }).length;
    if (!hasKey && people < 3) { $('w-error').textContent = 'Without a key, the table needs three people or more.'; return; }
    Object.keys(seats).forEach(function (s) { used[seats[s].name] = true; });
    var spare = shuffle(Z.PERSONAS.filter(function (p) { return !used[p]; }));
    // The seats are drawn afresh at every deal, people and computer players
    // alike, so nobody keeps a place from game to game: the host is not always
    // first, and a word's seat in the tree says nothing of who wrote it.
    var sitters = [];
    for (var s = 1; s <= 9; s++) if (seats[s]) sitters.push(seats[s]);
    if (hasKey) spare.slice(0, 9 - sitters.length).forEach(function (p) { sitters.push({ name: p, kind: 'computer' }); });
    var drawn = shuffle([1, 2, 3, 4, 5, 6, 7, 8, 9]);
    var roster = { _: o.word };
    sitters.forEach(function (x, i) { roster[String(drawn[i])] = { _: x.name, 1: x.kind }; });
    $('deal-go').disabled = true;
    $('w-error').textContent = '';
    readTree().then(function (tree) {
      TREE_JSON = tree;
      var node = Z.nodeAt(tree, o.place);
      if (o.isNew) {
        if (node != null) throw new Error('Someone has just written a first word in that seat. Close this table and open another.');
        return write(TREE, { spindle: Z.at(o.place), content: o.word + ' \u00b7 ' + S.name }).then(function (r) { if (!r.ok) throw new Error(refusal(r)); });
      }
      if (node == null || Z.played(node)) throw new Error('This place has been played since the table opened. Close this table and open another.');
    }).then(function () {
      return post('deal', { who: S.name, at: Z.at(o.place), code: t.code, hand: 1, text: t.code + ' \u00b7 hand one at ' + o.word, data: roster });
    }).then(function (r) {
      if (r && !r.ok) throw new Error(refusal(r));
      soon();
    }).catch(function (e) {
      $('w-error').textContent = e.message || 'The deal didn\u2019t reach the beach. Try again.';
      $('deal-go').disabled = false;
    });
  }
  function copyLink() {
    var url = $('w-link').value, said = $('w-copied');
    var done = function () { said.textContent = 'The link is copied. Send it to whoever you\u2019d like at the table.'; };
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(url).then(done, function () { $('w-link').select(); said.textContent = 'Select the link to copy it.'; });
    } else {
      $('w-link').select();
      try { document.execCommand('copy'); done(); } catch (e) { said.textContent = 'Select the link to copy it.'; }
    }
  }
  function shareLink() {
    if (!navigator.share) return;
    navigator.share({ title: 'Zero', text: 'Come and play Zero with me: nine seats, one word.', url: $('w-link').value }).then(null, function () {});
  }
  function addKey() {
    var k = String($('w-key').value || '').trim();
    if (!k) { $('w-key').focus(); return; }
    sset(KEY, k);
    $('w-key').value = '';
    plainCall = false;
    keyBlocked = false;
    drawWaiting();
  }
  // Leaving from the waiting room: the host closes the table for everyone;
  // anyone else frees their seat for the next to arrive.
  function leave(after) {
    var wasHost = S && S.host;
    if (S && T && !T.over) {
      post(wasHost ? 'close' : 'leave', { who: S.name, at: T.open ? Z.at(T.open.place) : '', code: S.code,
        text: S.code + ' · ' + S.name + (wasHost ? ' closed the table' : ' leaves the table') });
    }
    forgetTable();
    clearTimeout(timer);
    lobby(undefined, undefined, wasHost ? 'You closed the table.' : 'You left the table. Your seat is free.');
    if (typeof after === 'function') after();
  }
  // "Close the game", at the foot of every game screen: asked once, then the
  // host ends the table for everyone, and anyone else frees their seat.
  function closeAsk(on) {
    $('t-close-ask').hidden = !on;
    $('t-close-go').hidden = on;
    if (!on) return;
    if (footFor) footAsk('');
    $('t-close-say').textContent = S && S.host ? 'This ends the game for everyone at the table.' : 'This frees your seat. The table plays on without you.';
    $('t-close-yes').textContent = S && S.host ? 'Close it for everyone' : 'Leave the table';
  }
  function closeGame(after) {
    if (!S) return;
    var wasHost = S.host, yes = footFor ? $('f-ask-yes') : $('t-close-yes');
    yes.disabled = true;
    post(wasHost ? 'close' : 'leave', { who: S.name, at: T && T.current ? Z.at(T.current.place) : '', code: S.code,
      text: S.code + ' · ' + S.name + (wasHost ? ' closed the game' : ' leaves the table') }).then(function (r) {
      if (!r.ok) throw new Error(refusal(r));
      forgetTable();
      clearTimeout(timer);
      closeAsk(false);
      lobby(undefined, undefined, wasHost ? 'You closed the game. Everyone at the table has been told.' : 'You left the table. Your seat is free.');
      if (typeof after === 'function') after();
    }).catch(function (e) { $('f-error').textContent = e.message; }).then(function () { yes.disabled = false; });
  }

  // ---- the foot of every screen (spine:zero 4.24) ---------------------------------------------
  // In this order: who is at this phone, with 'not you?'; Back to the lobby;
  // Close the game on game screens; then the credits (in the page itself).
  var DEVICE = /Mobi|Android|iPhone|iPad|iPod/.test(navigator.userAgent) ? 'phone' : 'computer';
  var footFor = '';    // 'back' or 'out' while the foot asks before leaving a game
  function screenOn() {
    var on = '';
    SCREENS.forEach(function (s) { if (!$(s).hidden) on = s; });
    return on;
  }
  // In a game: seated and the game not over. The waiting room counts, since
  // leaving it frees the seat too.
  function inGame() {
    var on = screenOn();
    return !!S && (on === 'waiting' || on === 'table') && !(T && T.over);
  }
  function drawFoot() {
    var on = screenOn();
    $('f-back-part').hidden = on === 'lobby' && !mode;
    $('t-close').hidden = !(on === 'table' && S && !(T && T.over));
    footAsk('');
    closeAsk(false);
    $('f-error').textContent = '';
    drawWho();
  }
  function drawWho() {
    var box = $('f-who'), D = window.Door, m = D ? D.me() : null;
    box.textContent = '';
    if (!D) return;
    if (m) {
      box.appendChild(document.createTextNode('You are '));
      box.appendChild(el('strong', null, m.name));
      box.appendChild(document.createTextNode(' on this ' + DEVICE + ' · '));
      var b = el('button', 'door-link', 'not you?');
      b.type = 'button';
      b.id = 'f-notyou';
      b.addEventListener('click', notYou);
      box.appendChild(b);
    } else {
      var n = el('button', 'door-link', 'I’m new'), c = el('button', 'door-link', 'I’ve been here');
      n.type = c.type = 'button';
      n.addEventListener('click', function () { D.sheet('new').then(null, function () {}); });
      c.addEventListener('click', function () { D.sheet('back').then(null, function () {}); });
      box.appendChild(n);
      box.appendChild(document.createTextNode(' · '));
      box.appendChild(c);
    }
  }
  // Asked first when leaving a game, whether back to the lobby or signing out.
  function footAsk(why) {
    footFor = why;
    $('f-ask').hidden = !why;
    $('f-back').hidden = !!why;
    if (!why) return;
    closeAsk(false);
    $('f-ask-say').textContent = S && S.host ? 'Leave this game? You host it, so it ends for everyone at the table.' : 'Leave this game? Your seat will be freed.';
  }
  function backToLobby() {
    if (inGame()) { footAsk('back'); return; }
    if (S) { forgetTable(); clearTimeout(timer); }
    lobby();
  }
  // Not you? Signs out and returns to the door; from a game, asked first, and the seat freed.
  function notYou() {
    if (inGame()) { footAsk('out'); return; }
    // the end card is the last person's: it goes with them
    if (S) { forgetTable(); clearTimeout(timer); lobby(); }
    signOut();
  }
  // Anywhere else (Look around, a trail, an invite) the screen stays, with the door open over it.
  function signOut() {
    window.Door.forget();
    drawWho();
    window.Door.sheet().then(null, function () {});
  }
  function leaveGame() {
    var then = footFor === 'out' ? signOut : null;
    if (screenOn() === 'table') closeGame(then);
    else { footAsk(''); leave(then); }
  }

  // ---- the table, drawn ----------------------------------------------------------------------
  function stageWord(t) {
    var h = t.current;
    if (!h) return '';
    if (t.over) return 'the voice';
    if (needsTurn(h)) return 'the flop';
    return { word: 'seats', eye: 'the flop', bond: 'the join', line: 'the turn', vote: 'the showdown', voice: 'the voice', done: 'the voice' }[h.stage] || '';
  }
  // ---- the flip ------------------------------------------------------------------------------
  // When every word is in, the cards are turned one at a time, in the order
  // of their seals (which nobody can choose), each with a moment of its own;
  // a match is struck the moment its second card turns. Every phone that has
  // the words in time turns them together, by the beach's clock; one that
  // comes late turns them by itself, from when it arrives. flipped[n] is
  // {at} while hand n's cards are turning (at: this device's time of the
  // first card), then true.
  function flipDue(h) {
    return h.steps.word.shown && (h.stage === 'eye' || (h.stage === 'done' && h.noRing && !h.steps.eye));
  }
  function flipLength(h) { return FLIP_LEAD + Z.flipOrder(h).length * FLIP_STEP + FLIP_REST; }
  function flipOf(h) {
    if (flipped[h.n]) return flipped[h.n];
    var seen = Date.now(), shared = ms(h.steps.word.shownAt);
    shared = shared ? shared - offset + FLIP_LEAD : 0;
    var at = shared > seen - 500 && shared < seen + FLIP_LEAD + 1500 ? shared : seen + Math.min(FLIP_LEAD, 700);
    return (flipped[h.n] = { at: at });
  }
  function needsTurn(h) {
    if (!flipDue(h) || flipped[h.n] === true) return false;
    // someone who has already answered the table's eye has seen these cards: a page opened again does not turn them twice
    var eye = h.steps.eye;
    if (!flipped[h.n] && eye && S && (eye.seals[S.seat] || eye.skipSeal[S.seat])) { flipped[h.n] = true; return false; }
    var f = flipOf(h);
    if (Date.now() >= f.at + Z.flipOrder(h).length * FLIP_STEP + FLIP_REST) { flipped[h.n] = true; return false; }
    return true;
  }
  // The cards face up so far: {seat: ms since it turned, from 1}.
  function cardsUp(h) {
    var f = flipOf(h), at = Date.now(), up = {};
    Z.flipOrder(h).forEach(function (s, i) { if (at >= f.at + i * FLIP_STEP) up[s] = at - (f.at + i * FLIP_STEP) + 1; });
    return up;
  }
  // A word already matched by another card face up.
  function matchedSoFar(h, s, up) {
    return !h.words[s] || Object.keys(up).some(function (o) { return Number(o) !== s && h.words[o] && Z.same(h.words[o], h.words[s]); });
  }
  // Draw again as each card turns, and once more when the last has had its moment.
  function flipTick(h) {
    clearTimeout(flipTimer);
    if (!needsTurn(h)) return;
    var f = flipOf(h), n = Z.flipOrder(h).length, at = Date.now();
    var k = at < f.at ? 0 : Math.floor((at - f.at) / FLIP_STEP) + 1;
    var next = k < n ? f.at + k * FLIP_STEP : f.at + n * FLIP_STEP + FLIP_REST;
    flipTimer = setTimeout(function () { if (S && T && T.current && !$('table').hidden) drawTable(); }, Math.max(30, next - at + 15));
  }
  // May this phone still mark a word for the table's eye?
  function mayMark(h) {
    var eye = h.steps.eye;
    return !!(h.stage === 'eye' && eye && eye.need.indexOf(S.seat) >= 0 && !eye.seals[S.seat] && !eye.skipSeal[S.seat]);
  }
  function wordsShown(h) { return h.steps.word.shown && !needsTurn(h); }
  function mySeats() {
    var out = [S.seat];
    if (S.host && T && T.roster) Object.keys(T.roster).forEach(function (s) { if (T.roster[s].kind === 'computer') out.push(Number(s)); });
    return out;
  }
  function computersWaiting(st) {
    return st.need.filter(function (s) { return Z.isComputer(T, s) && !st.seals[s] && !st.skipSeal[s]; });
  }
  function names(list) {
    var n = list.map(function (s) { return Z.nameOf(T, s); });
    return n.length <= 1 ? n.join('') : n.slice(0, -1).join(', ') + ' and ' + n[n.length - 1];
  }

  function drawTable() {
    if ($('table').hidden) show('table');
    var t = T, h = t.current;
    $('t-phase').textContent = h ? 'Hand ' + HAND_WORDS[h.n] + ' · ' + stageWord(t) : '';
    // The trail: the words above this place in the tree, then the zero.
    var trail = $('t-trail');
    trail.textContent = '';
    var words = trailWords(h).map(cap);
    words.forEach(function (w, i) {
      if (i) trail.appendChild(document.createTextNode(' › '));
      trail.appendChild(i === words.length - 1 ? el('b', null, w) : document.createTextNode(w));
    });
    if (!t.over) trail.appendChild(document.createTextNode(' › …'));
    if (eyeFor !== h.n) { eyeFor = h.n; eyeChoice = 0; bondChoice = 0; }
    drawRing(t, h);
    drawSays(t, h);
    drawMoves(t, h);
    flipTick(h);
    $('t-close').hidden = !!t.over;
    $('t-status').textContent = failing ? 'The beach is out of reach just now. Trying again…' :
      'Live from the beach · checked ' + new Date(lastOk).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
  }

  // Every word and name round the table is set as large as its card allows,
  // on one line: a long word is made smaller, never broken or cut off.
  function fitRing(ring) {
    Array.prototype.forEach.call(ring.querySelectorAll('.seat'), function (seat) {
      var card = seat.querySelector('.card'), room = card.clientWidth - 6;
      if (room <= 0) return;                        // not on screen: nothing to measure
      [seat.querySelector('.card .w'), seat.querySelector('.who')].forEach(function (node) {
        if (!node) return;
        var name = node.classList.contains('who'), size = parseFloat(getComputedStyle(node).fontSize);
        // a name may reach a little past its card on either side; a word stays inside it
        var over = function () { return name ? node.scrollWidth > node.clientWidth : node.offsetWidth > room; };
        while (over() && size > 9) { size -= 0.5; node.style.fontSize = size + 'px'; }
      });
    });
  }
  // Where the nine seats sit round the zero, clockwise from the top, as a
  // share of the table's width and height: three across the top, two down
  // each side, two along the bottom. Set in rows, so that on a phone the
  // cards can be wide enough to read and no name runs into the next card.
  var SEAT_AT = [null, [50, 10], [83, 13.5], [86, 38.5], [86, 63.5], [68, 89.5], [32, 89.5], [14, 63.5], [14, 38.5], [17, 13.5]];
  function drawRing(t, h) {
    var ring = $('t-ring');
    Array.prototype.slice.call(ring.querySelectorAll('.seat')).forEach(function (n) { n.remove(); });
    var st = Z.stepFor(h), turning = needsTurn(h), shown = wordsShown(h);
    var up = turning ? cardsUp(h) : {}, order = turning ? Z.flipOrder(h) : [];
    var live = 0;         // the card turned last: the moment is its own
    order.forEach(function (x) { if (up[x]) live = x; });
    var marking = mayMark(h), joining = mayJoin(h);
    if (turning && eyeChoice && (!up[eyeChoice] || matchedSoFar(h, eyeChoice, up))) eyeChoice = 0;
    ring.style.setProperty('--flip-step', FLIP_STEP + 'ms');
    for (var s = 1; s <= 9; s++) {
      var seat = el('div', 'seat');
      seat.style.left = SEAT_AT[s][0] + '%';
      seat.style.top = SEAT_AT[s][1] + '%';
      var card = el('div', 'card');
      var x = t.seats[s];
      if (!x) { seat.classList.add('empty'); }
      if (s === S.seat) seat.classList.add('me');
      var inHand = h.active.indexOf(s) >= 0;
      if (!inHand) seat.classList.add('out');
      if ((shown || up[s]) && inHand) {
        var w = h.words[s];
        var wd = el('span', 'w', w || '—');
        card.appendChild(wd);
        var struck = shown ? !!h.out[s] : matchedSoFar(h, s, up);
        if (struck) seat.classList.add('struck', 'out');
        if (h.eyeOut[s]) seat.title = 'the table sent it out';
        if (shown && h.voice && h.ring.indexOf(s) >= 0) {
          // a bond hand, settled: how many joined this word, and its other half if the two chose each other
          if (h.joined[s]) card.appendChild(el('span', 'earn', 'joined by ' + h.joined[s]));
          h.pairs.forEach(function (pr) {
            if (pr.indexOf(s) < 0) return;
            seat.classList.add('paired');
            card.appendChild(el('span', 'earn pair', 'with ' + h.words[pr[0] === s ? pr[1] : pr[0]]));
          });
        } else if (shown && h.wordChips[s]) {
          var earn = el('span', 'earn', s === h.pick && h.chosenChips ? '+2 \u00b7 chosen' : h.wordChips[s] === 2 ? '+2 \u00b7 new' : '+1');
          if (h.wordChips[s] === 2) earn.title = 'never played before, anywhere in the tree';
          card.appendChild(earn);
        }
        if (up[s] && up[s] <= 700) { seat.classList.add('turning'); card.style.animationDelay = '-' + (up[s] - 1) + 'ms'; }
        if (s === live) { seat.classList.add('live'); card.style.setProperty('--since', '-' + (up[s] - 1) + 'ms'); }
        // the table's eye rides the flip: a tap on a word face up marks it, a second tap lets it go
        if (marking && s !== S.seat && w && !struck && (turning || h.survivors.indexOf(s) >= 0)) markable(seat, card, s, w);
        // the join: a tap on a standing word chooses it, as its tile beneath does
        if (joining && shown && s !== S.seat && h.ring.indexOf(s) >= 0) markable(seat, card, s, w, 'bond');
      } else if (h.stage === 'word' || turning) {
        var wst = h.steps.word;
        if (wst.seals[s]) card.appendChild(el('span', 'sealed', 'sealed'));
        else if (wst.skipSeal[s]) card.appendChild(el('span', 'w soft', '—'));
      }
      if (st && st.name !== 'word' && st.seals[s] && !turning) card.style.boxShadow = 'inset 0 -2px 0 var(--crimson)';
      if (h.winners.indexOf(s) >= 0 && (h.stage === 'voice' || h.stage === 'done')) seat.classList.add('win');
      if (t.roster) card.appendChild(el('span', 'chips', String(t.chips[s] != null ? t.chips[s] : '')));
      seat.appendChild(card);
      if (t.gone[s]) seat.classList.add('out');
      seat.appendChild(el('span', 'who', x ? x.name + (t.gone[s] ? ' \u00b7 left' : '') : 'open'));
      ring.appendChild(seat);
    }
    fitRing(ring);
    var z = $('t-zero');
    z.textContent = h.zero;
    z.style.fontSize = h.zero.length > 11 ? '1.25rem' : h.zero.length > 8 ? '1.55rem' : '';
    var voice = $('t-voice'), pot = $('t-pot');
    voice.textContent = '';
    voice.classList.remove('inked');
    pot.textContent = '';
    if (h.winners.length && (h.stage === 'voice' || h.stage === 'done')) {
      voice.textContent = Z.said(h).join(' / ');
      if (!inked[h.n]) { inked[h.n] = true; voice.classList.add('inked'); }
      pot.textContent = h.voice ? cap(h.words[h.voice.seat]) + ' goes deeper' : h.winners.length === 1 ? Z.nameOf(t, h.winners[0]) + ' takes ' + h.pot : 'the pot of ' + h.pot + ' is split';
    } else if (h.stage === 'vote') {
      pot.textContent = 'pot ' + h.pot;
    }
  }

  // May this phone still join (a bond hand)?
  function mayJoin(h) {
    var st = h.steps.bond;
    return !!(h.stage === 'bond' && st && st.need.indexOf(S.seat) >= 0 && !st.seals[S.seat] && !st.skipSeal[S.seat]);
  }
  // A card that can be tapped, or chosen from the keys: marked for the table's eye, or (a bond hand) joined.
  function markable(seat, card, s, word, what) {
    var join = what === 'bond', on = (join ? bondChoice : eyeChoice) === s;
    seat.classList.add('markable');
    if (on) seat.classList.add('marked');
    card.setAttribute('role', 'button');
    card.setAttribute('tabindex', '0');
    card.setAttribute('aria-pressed', String(on));
    card.setAttribute('aria-label', word + (join ? (on ? ': chosen' : ': choose') : on ? ': marked as not belonging' : ': mark as not belonging'));
    var toggle = function () {
      if (join) bondChoice = bondChoice === s ? 0 : s; else eyeChoice = eyeChoice === s ? 0 : s;
      drawTable();
    };
    card.addEventListener('click', toggle);
    card.addEventListener('keydown', function (ev) { if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); toggle(); } });
  }
  // A computer player's remark (zero-law.js, say): after the flip, what one
  // said when the cards were turned; after the vote, what one said of it.
  function drawSays(t, h) {
    var box = $('t-says'), say = null, says = h.says || {};
    if (says.vote && (h.stage === 'voice' || h.stage === 'done')) say = says.vote;
    else if (says.flop && wordsShown(h) && (h.stage === 'eye' || h.stage === 'line')) say = says.flop;
    var sig = say ? h.n + '|' + say.seat + '|' + say.text : '';
    if (box.dataset.sig === sig) return;
    box.dataset.sig = sig;
    box.textContent = '';
    box.hidden = !say;
    if (!say) return;
    box.appendChild(el('span', 'says-l', '“' + say.text + '”'));
    box.appendChild(el('span', 'says-by', ' · ' + Z.nameOf(t, say.seat)));
  }

  function drawMoves(t, h) {
    var box = $('t-moves');
    var keep = document.activeElement && box.contains(document.activeElement) ? document.activeElement.id : '';
    var sig = movesSig(t, h);
    if (box.dataset.sig === sig) { drawGoOn(t, h); tickClock(); return; }
    // Keep what someone is typing when the panel is redrawn.
    var typed = { word: ($('m-word') || {}).value, line: ($('m-line') || {}).value, stake: ($('m-stake') || {}).value };
    box.dataset.sig = sig;
    box.textContent = '';
    var st = Z.stepFor(h), mine = S.seat;
    if (h.stage === 'word') {
      if (h.active.indexOf(mine) < 0) {
        box.appendChild(el('p', 'note', 'You have no chips left, so you write no more words. You keep your vote.'));
      } else if (computersWaiting(st).length) {
        box.appendChild(el('p', 'note', 'The computer players are writing first…'));
      } else if (!st.seals[mine] && !st.skipSeal[mine]) {
        var ask = el('p', 'ask');
        ask.appendChild(document.createTextNode('One word that belongs under '));
        ask.appendChild(el('em', null, h.zero));
        ask.appendChild(document.createTextNode('. Nobody else should think of it.'));
        box.appendChild(ask);
        var f = el('form');
        f.noValidate = true;
        var inp = el('input');
        inp.type = 'text'; inp.id = 'm-word'; inp.maxLength = 32; inp.autocomplete = 'off'; inp.spellcheck = false;
        inp.setAttribute('autocapitalize', 'off');
        inp.setAttribute('aria-label', 'Your word');
        if (typed.word) inp.value = typed.word;
        var b = el('button', null, 'Seal it');
        b.type = 'submit';
        var err = el('p', 'error');
        f.appendChild(inp); f.appendChild(b); f.appendChild(err);
        f.addEventListener('submit', function (ev) {
          ev.preventDefault();
          var w = Z.oneWord(inp.value);
          if (!w.ok) { err.textContent = w.why; inp.focus(); return; }
          if (Z.same(w.word, h.zero)) { err.textContent = 'A word under ' + h.zero + ', not ' + h.zero + ' itself.'; return; }
          b.disabled = true;
          sealMine(h, 'word', w.word).catch(function (e) { err.textContent = e.message; b.disabled = false; });
        });
        box.appendChild(f);
        box.appendChild(mineClock());
      } else {
        box.appendChild(waitNote(st));
      }
    } else if (needsTurn(h)) {
      // the flip: the cards turn by themselves, one at a time
      box.appendChild(el('p', 'ask', h.noRing ? 'Every word is in.' : 'All the words are in.'));
      box.appendChild(el('p', 'note', 'The cards are turning, one at a time.'));
      if (mayMark(h)) {
        var fl = el('p', 'note');
        fl.appendChild(document.createTextNode('If a word does not belong under '));
        fl.appendChild(el('em', null, h.zero));
        fl.appendChild(document.createTextNode(', tap it as it turns. You can change your mind before you seal.'));
        box.appendChild(fl);
      }
    } else if (h.stage === 'eye') {
      // The table's eye (spine:zero 4.23): mark one word that does not belong, never your own, or skip.
      var canMark = st.need.indexOf(mine) >= 0 && !st.seals[mine] && !st.skipSeal[mine] && !computersWaiting(st).length;
      var eask = el('p', 'ask');
      eask.appendChild(document.createTextNode('Does any word not belong under '));
      eask.appendChild(el('em', null, h.zero));
      eask.appendChild(document.createTextNode('? Tap one, or tap Skip.'));
      box.appendChild(eask);
      if (computersWaiting(st).length) {
        box.appendChild(el('p', 'note', 'The computer players are looking first…'));
      } else if (canMark) {
        var tiles = el('div', 'picks eye');
        h.survivors.forEach(function (s) {
          var tb2 = el('button', null, h.words[s]);
          tb2.type = 'button';
          tb2.disabled = s === mine;
          if (s === mine) tb2.title = 'your own word';
          tb2.setAttribute('aria-pressed', String(eyeChoice === s));
          tb2.addEventListener('click', function () { eyeChoice = s; box.dataset.sig = ''; drawMoves(t, h); });
          tiles.appendChild(tb2);
        });
        box.appendChild(tiles);
        var erow = el('div', 'picks');
        var chosenOk = eyeChoice && eyeChoice !== mine && h.survivors.indexOf(eyeChoice) >= 0;
        var mark = el('button', null, 'Seal it');
        mark.type = 'button';
        mark.disabled = !chosenOk;
        var skip = el('button', null, 'Skip');
        skip.type = 'button';
        var eerr = el('p', 'error');
        mark.addEventListener('click', function () {
          mark.disabled = skip.disabled = true;
          sealMine(h, 'eye', String(eyeChoice)).catch(function (e) { eerr.textContent = e.message; mark.disabled = skip.disabled = false; });
        });
        skip.addEventListener('click', function () {
          mark.disabled = skip.disabled = true;
          sealMine(h, 'eye', '0').catch(function (e) { eerr.textContent = e.message; mark.disabled = skip.disabled = false; });
        });
        erow.appendChild(mark); erow.appendChild(skip);
        box.appendChild(erow);
        box.appendChild(eerr);
        box.appendChild(mineClock());
      } else {
        box.appendChild(waitNote(st));
      }
    } else if (h.stage === 'bond') {
      // The join (a bond table's first three hands): every seat names one standing word, never its own.
      box.appendChild(wordsLeft(h));
      var goneB = sentOut(h);
      if (goneB) box.appendChild(goneB);
      var own = h.ring.indexOf(mine) >= 0 ? h.words[mine] : '';
      var canJoin = st.need.indexOf(mine) >= 0 && !st.seals[mine] && !st.skipSeal[mine] && !computersWaiting(st).length;
      var bask = el('p', 'ask');
      if (own) {
        bask.appendChild(document.createTextNode('Join your word, '));
        bask.appendChild(el('em', null, own));
        bask.appendChild(document.createTextNode(', to one other word.'));
      } else {
        bask.textContent = (h.active.indexOf(mine) < 0 ? 'You wrote no word this hand.' : 'Your word is out this hand.') + ' Choose one word still standing: it counts as a join.';
      }
      box.appendChild(bask);
      box.appendChild(el('p', 'note chips-note', 'Each join a word receives pays its writer 1 chip. Two who join to each other are a pair: 2 more each. The word joined most goes one level deeper.'));
      if (computersWaiting(st).length) {
        box.appendChild(el('p', 'note', 'The computer players are joining first…'));
      } else if (canJoin) {
        var jt = el('div', 'picks join');
        h.ring.forEach(function (s) {
          var jb = el('button', null, h.words[s]);
          jb.type = 'button';
          jb.disabled = s === mine;
          if (s === mine) jb.title = 'your own word';
          jb.setAttribute('aria-pressed', String(bondChoice === s));
          jb.addEventListener('click', function () { bondChoice = s; drawTable(); });
          jt.appendChild(jb);
        });
        box.appendChild(jt);
        var jrow = el('div', 'picks');
        var js = el('button', null, 'Seal it');
        js.type = 'button';
        js.disabled = !(bondChoice && bondChoice !== mine && h.ring.indexOf(bondChoice) >= 0);
        var jerr = el('p', 'error');
        js.addEventListener('click', function () {
          js.disabled = true;
          sealMine(h, 'bond', String(bondChoice)).catch(function (e) { jerr.textContent = e.message; js.disabled = false; });
        });
        jrow.appendChild(js);
        box.appendChild(jrow);
        box.appendChild(jerr);
        box.appendChild(mineClock());
      } else {
        box.appendChild(waitNote(st));
      }
    } else if (h.stage === 'line') {
      box.appendChild(wordsLeft(h));
      var gone = sentOut(h);
      if (gone) box.appendChild(gone);
      if (t.open.chips && h.banked) box.appendChild(el('p', 'note chips-note', 'Word chips: +1 for a word still standing, +2 if it is new to the tree.'));
      var sofar = t.open.thread ? poemSoFar(t, h) : [];
      if (sofar.length) {
        var so = el('div', 'sofar');
        so.appendChild(el('p', 'poem-head', 'the poem so far'));
        sofar.forEach(function (l) { so.appendChild(el('p', 'sofar-line', l)); });
        so.appendChild(el('p', 'note chips-note', 'The thread: pick up a word from the poem so far and earn 1 more chip.'));
        box.appendChild(so);
      }
      if (h.ring.indexOf(mine) < 0) {
        box.appendChild(el('p', 'note', h.active.indexOf(mine) < 0 ? 'You have no chips left. You keep your vote.' :
          h.eyeOut[mine] ? 'The table sent your word out, so you sit out this hand. You still vote.' : 'Your word was matched, so you sit out this hand. You still vote.'));
        if (st.need.length) box.appendChild(waitNote(st));
      } else if (t.open.chips && !h.banked) {
        box.appendChild(el('p', 'note', 'Paying the word chips…'));
      } else if (computersWaiting(st).length) {
        box.appendChild(el('p', 'note', 'The computer players are writing their sentences first…'));
      } else if (!st.seals[mine] && !st.skipSeal[mine]) {
        var chips = Z.stakeable(h, mine);
        var lf = el('form');
        lf.noValidate = true;
        var lab = el('label', 'ask', 'Write a short sentence that brings all these words together.');
        lab.htmlFor = 'm-line';
        var ta = el('textarea');
        ta.id = 'm-line'; ta.rows = 2; ta.maxLength = 160;
        if (typed.line) ta.value = typed.line;
        var row = el('div', 'stake');
        var sl = el('label', null, 'Stake');
        sl.htmlFor = 'm-stake';
        var rng = el('input');
        rng.type = 'range'; rng.id = 'm-stake'; rng.min = '0'; rng.max = String(chips); rng.step = '1';
        rng.value = typed.stake != null && typed.stake !== '' ? typed.stake : String(Math.min(3, chips));
        var out = el('output', null, '');
        var say = function () { out.textContent = rng.value + ' of ' + chips; };
        rng.addEventListener('input', say); say();
        row.appendChild(sl); row.appendChild(rng); row.appendChild(out);
        var lb = el('button', null, 'Seal it');
        lb.type = 'submit';
        var lerr = el('p', 'error');
        lf.appendChild(lab); lf.appendChild(ta); lf.appendChild(row); lf.appendChild(lb); lf.appendChild(lerr);
        lf.addEventListener('submit', function (ev) {
          ev.preventDefault();
          var l = Z.oneLine(ta.value);
          if (!l.ok) { lerr.textContent = l.why; ta.focus(); return; }
          lb.disabled = true;
          sealMine(h, 'line', l.line, Number(rng.value)).catch(function (e) { lerr.textContent = e.message; lb.disabled = false; });
        });
        box.appendChild(lf);
        box.appendChild(mineClock());
      } else {
        box.appendChild(waitNote(st));
      }
    } else if (h.stage === 'vote') {
      var canVote = st.need.indexOf(mine) >= 0 && !st.seals[mine] && !st.skipSeal[mine] && !computersWaiting(st).length;
      box.appendChild(el('p', 'ask', canVote ? 'Vote for the sentence that brings the words together best. Not your own.' : 'The sentences'));
      box.appendChild(el('p', 'note unsigned', 'Unsigned: names and stakes are shown once every vote is in.'));
      // in the order of their seals, which nobody can read a seat from
      var lst = h.steps.line;
      Object.keys(h.lines).map(Number).sort(function (a, b) {
        var x = lst.seals[a].hash, y = lst.seals[b].hash;
        return x < y ? -1 : x > y ? 1 : a - b;
      }).forEach(function (s) {
        var b = el('button', 'slip');
        b.type = 'button';
        b.appendChild(el('span', 'l', h.lines[s].line));
        if (s === mine) b.appendChild(el('span', 'by', 'your sentence'));
        b.disabled = s === mine || !canVote;
        b.setAttribute('aria-pressed', String(voteChoice === s));
        b.addEventListener('click', function () { voteChoice = s; box.dataset.sig = ''; drawMoves(t, h); });
        box.appendChild(b);
      });
      if (canVote) {
        var vb = el('button', null, 'Seal vote');
        vb.type = 'button';
        vb.disabled = !(voteChoice && h.lines[voteChoice] && voteChoice !== mine);
        var verr = el('p', 'error');
        vb.addEventListener('click', function () {
          vb.disabled = true;
          sealMine(h, 'vote', String(voteChoice)).catch(function (e) { verr.textContent = e.message; vb.disabled = false; });
        });
        box.appendChild(vb);
        box.appendChild(verr);
        box.appendChild(mineClock());
      } else if (computersWaiting(st).length) {
        box.appendChild(el('p', 'note', 'The computer players are voting first…'));
      } else if (st.need.indexOf(mine) < 0) {
        box.appendChild(el('p', 'note', 'There is no sentence for you to vote for but your own.'));
        box.appendChild(waitNote(st));
      } else {
        box.appendChild(waitNote(st));
      }
    } else {
      drawVoice(box, t, h);
    }
    drawGoOn(t, h);
    tickClock();
    if (keep && $(keep)) $(keep).focus();
  }
  function movesSig(t, h) {
    var st = Z.stepFor(h);
    return [h.n, h.stage, needsTurn(h), st ? Object.keys(st.seals).join(',') + '/' + Object.keys(st.shows).join(',') + '/' + Object.keys(st.skipSeal).join(',') : '',
      h.pick, t.over, voteChoice, eyeChoice, bondChoice, S.ended ? 1 : 0, h.banked ? 1 : 0,
      // the host may choose for a winner who has left, or whose two minutes are up
      h.stage === 'voice' && S.host && !Z.isComputer(t, h.picker) ? (t.gone[h.picker] ? 'gone' : pickLeft(h) <= 0 ? 'up' : '') : ''].join('|');
  }
  // The words still in, shown above the sentence box; and any the table sent out.
  function wordsLeft(h) {
    var p = el('p', 'ringwords');
    p.setAttribute('aria-label', 'The words');
    h.ring.forEach(function (s) { p.appendChild(el('span', null, h.words[s])); });
    return p;
  }
  function sentOut(h) {
    var out = Object.keys(h.eyeOut).map(Number);
    if (!out.length) return null;
    var p = el('p', 'note');
    out.forEach(function (s, i) {
      if (i) p.appendChild(document.createTextNode(', '));
      p.appendChild(el('s', null, h.words[s]));
    });
    p.appendChild(document.createTextNode(out.length === 1 ? ' \u00b7 the table sent it out' : ' \u00b7 the table sent them out'));
    return p;
  }
  // ---- the clock (spine:zero 4.28) -------------------------------------------------------------
  // Each sealed move has two minutes, counted by the beach's clock from the
  // entry that opened it, so every phone shows the same time. At nought the
  // host is offered 'Go on without …', as before; the clock itself decides nothing.
  function isPerson(s) { return !Z.isComputer(T, s); }
  // Time left of the two minutes since a beach stamp; where the stamp is
  // missing, since this phone first saw the wait.
  function leftSince(key, since) {
    if (!firstSeen[key]) firstSeen[key] = Date.now();
    var gone = since ? now() - since : Date.now() - firstSeen[key];
    return WAIT_BEFORE_GO_ON - Math.max(0, gone);
  }
  // What the table waits on from people: {st, phase: 'seal' or 'show', who, left}, or null when no person's move is open.
  function waitOn(t, h) {
    var st = Z.stepFor(h);
    if (!st || computersWaiting(st).length) return null;
    if (st.name === 'line' && t.open.chips && !h.banked) return null;
    var a = Z.waitingSeal(st).filter(isPerson), b = Z.waitingShow(st).filter(isPerson);
    var phase = a.length ? 'seal' : b.length ? 'show' : '';
    if (!phase) return null;
    var since = ms(st.sealedAt);
    if (phase === 'seal') {
      // a move opens for people once the cards have turned, the word chips are paid and the computer players have sealed
      var base = ms(st.opened);
      since = !base ? 0 : Math.max(base + (st.name === 'eye' ? flipLength(h) : 0), ms(st.computersAt), st.name === 'line' ? ms(h.bankedAt) : 0);
    }
    return { st: st, phase: phase, who: phase === 'seal' ? a : b, left: leftSince(h.n + st.name + phase, since) };
  }
  // The winner's two minutes to choose the next word.
  function pickLeft(h) { return leftSince('pickwait:' + h.n, h.steps.vote ? ms(h.steps.vote.shownAt) : 0); }
  function clockWords(left) {
    if (left <= 0) return 'time is up';
    var sec = Math.ceil(left / 1000);
    return Math.floor(sec / 60) + ':' + ('0' + (sec % 60)).slice(-2);
  }
  // A clock is a small span the page fills each second; the panel round it is not drawn again.
  function clockSpan(kind, end) {
    var c = el('span', 'clock');
    c.dataset.clock = kind;
    c.dataset.end = end || '';
    return c;
  }
  function mineClock(kind) {
    var p = el('p', 'note');
    p.appendChild(clockSpan(kind || 'mine'));
    return p;
  }
  // 'Sealed. Waiting for Bia · 1:20'
  function waitNote(st) {
    var open = Z.waitingSeal(st).length > 0, line = waitingLine(st);
    var p = el('p', 'note', open ? line.slice(0, -1) : line);
    p.appendChild(clockSpan('wait', open ? '.' : ''));
    return p;
  }
  function tickClock() {
    if (!S || !T || !T.current) return;
    var h = T.current, w = waitOn(T, h);
    Array.prototype.forEach.call($('t-moves').querySelectorAll('.clock'), function (n) {
      var kind = n.dataset.clock, pick = kind === 'pick' || kind === 'pickmine';
      if (!pick && !w) { n.textContent = n.dataset.end; return; }
      var left = pick ? pickLeft(h) : w.left;
      if (kind === 'mine' || kind === 'pickmine') {
        n.textContent = left > 0 ? 'You have ' + clockWords(left) + '.' : kind === 'pickmine' ? (S.host ? 'Time is up.' : 'Time is up. The host can choose for you.')
          : S.host ? 'Time is up. The table waits for you.' : 'Time is up. The table goes on without you in a moment.';
      } else if (!pick && w.phase === 'show' && left > WAIT_BEFORE_GO_ON - 10000) {
        n.textContent = n.dataset.end;          // a reveal takes a moment: no clock until it has dragged
      } else {
        n.textContent = ' · ' + clockWords(left);
      }
    });
  }
  // Once a second: the clocks, and whatever the passing of time alone changes on the panel.
  function everySecond() {
    if (!S || !T || !T.current || $('table').hidden) return;
    if ($('t-moves').dataset.sig !== movesSig(T, T.current)) drawTable();
    else { drawGoOn(T, T.current); tickClock(); }
  }
  function waitingLine(st) {
    var a = Z.waitingSeal(st), b = Z.waitingShow(st);
    if (a.length) return 'Sealed. Waiting for ' + names(a) + '.';
    if (b.length) return 'Turning over ' + names(b) + '’s ' + (b.length === 1 ? 'move' : 'moves') + '…';
    return 'Everyone has sealed. Turning the cards…';
  }
  // A bond hand, settled: the word joined most, the pairs that chose each other, and every standing
  // word with who joined it and why. Nothing is left to choose, so the next hand is dealt after a moment.
  function drawJoined(box, t, h) {
    var v = h.voice, top = cap(h.words[v.seat]);
    // on a tie the page says how it was settled: a word in a pair comes first, then the card turned first
    var inPair = function (x) { return h.pairs.some(function (pr) { return pr.indexOf(x) >= 0; }); };
    var level = v.m ? h.ring.filter(function (x) { return x !== v.seat && (h.joined[x] || 0) === v.n; }) : [];
    var head = !v.m ? top + ' stands alone, and goes one level deeper.'
      : !level.length ? top + ' was joined most, by ' + v.n + ' of ' + v.m + '. It goes one level deeper.'
        : cap(names2([h.words[v.seat]].concat(level.map(function (x) { return h.words[x]; })))) + ' were each joined by ' + v.n + ' of ' + v.m + '. ' +
          top + (inPair(v.seat) && !level.some(inPair) ? ' is one of a pair' : ' was the card turned first') + ', so it goes one level deeper.';
    box.appendChild(el('p', 'ask', head));
    h.pairs.forEach(function (pr) {
      box.appendChild(el('p', 'note pair-note', cap(h.words[pr[0]]) + ' and ' + h.words[pr[1]] + ' chose each other: ' + names(pr) + ', 2 more chips each.'));
    });
    var res = el('div', 'results');
    h.ring.slice().sort(function (a, b) { return ((h.joined[b] || 0) - (h.joined[a] || 0)) || (a - b); }).forEach(function (s) {
      var from = Object.keys(h.bonds).map(Number).filter(function (x) { return h.bonds[x] === s; }).sort(function (a, b) { return a - b; });
      var won = s === v.seat, more = from.length > 0, n = h.joined[s] || 0;
      var row = el(more ? 'details' : 'div', 'result' + (won ? ' won' : '') + (s === S.seat ? ' mine' : ''));
      row.setAttribute('data-seat', String(s));
      if (more && (won || s === S.seat)) row.open = true;
      var sum = el(more ? 'summary' : 'div', 'result-sum');
      sum.appendChild(el('span', 'l', h.words[s]));
      sum.appendChild(el('span', 'by', Z.nameOf(t, s) + ' · joined by ' + n + (h.bonds[s] ? ' · joined to ' + h.words[h.bonds[s]] : '') + (h.bondChips[s] ? ' · +' + h.bondChips[s] : '')));
      row.appendChild(sum);
      if (more) {
        var whys = el('ul', 'whys');
        from.forEach(function (x) {
          var li = el('li');
          li.appendChild(el('b', null, Z.nameOf(t, x)));
          li.appendChild(document.createTextNode((h.ring.indexOf(x) >= 0 ? ', with ' + h.words[x] : '') + (h.whys[x] ? ': ' + plainWhy(h.whys[x]) : '')));
          whys.appendChild(li);
        });
        row.appendChild(whys);
      }
      res.appendChild(row);
    });
    box.appendChild(res);
    box.appendChild(el('p', 'poem-head', 'the poem so far'));
    box.appendChild(poemSheet(t, false));
    box.appendChild(el('p', 'note', 'Dealing the next hand…'));
  }
  function drawVoice(box, t, h) {
    if (h.voice) return drawJoined(box, t, h);
    if (h.noRing) {
      box.appendChild(el('p', 'ask', 'Every word went out, so there are no sentences this hand.'));
      box.appendChild(el('p', 'note', t.over ? 'That was the last hand.' : 'The next hand is dealt again at ' + h.zero + '.'));
    } else {
      box.appendChild(el('p', 'note', h.winners.length === 1
        ? Z.nameOf(t, h.winners[0]) + ' takes the pot of ' + h.pot + '.'
        : 'Tied: ' + names(h.winners) + ' split the pot of ' + h.pot + '.'));
      // Most votes first. The winner's row and your own stand open; any row
      // with a vote or the thread opens on a tap, to show who and why.
      var res = el('div', 'results');
      Object.keys(h.lines).map(Number).sort(function (a, b) { return (h.tally[b] - h.tally[a]) || (a - b); }).forEach(function (s) {
        var voters = Object.keys(h.votes).map(Number).filter(function (v) { return h.votes[v] === s; }).sort(function (a, b) { return a - b; });
        var won = h.winners.indexOf(s) >= 0, more = voters.length > 0 || !!h.thread[s];
        var row = el(more ? 'details' : 'div', 'result' + (won ? ' won' : '') + (s === S.seat ? ' mine' : ''));
        row.setAttribute('data-seat', String(s));
        if (more && (won || s === S.seat)) row.open = true;
        var sum = el(more ? 'summary' : 'div', 'result-sum');
        sum.appendChild(el('span', 'l', h.lines[s].line));
        sum.appendChild(el('span', 'by', Z.nameOf(t, s) + ' · staked ' + h.lines[s].stake + ' · ' + (h.tally[s] || 0) + (h.tally[s] === 1 ? ' vote' : ' votes') + (h.thread[s] ? ' · +1 the thread' : '')));
        row.appendChild(sum);
        if (more) {
          var whys = el('ul', 'whys');
          voters.forEach(function (v) {
            var li = el('li');
            li.appendChild(el('b', null, Z.nameOf(t, v)));
            li.appendChild(document.createTextNode(h.whys[v] ? ': ' + plainWhy(h.whys[v]) : ' voted for it.'));
            whys.appendChild(li);
          });
          if (h.thread[s]) whys.appendChild(el('li', 'thread-li', 'Picked up “' + h.thread[s] + '” from the poem so far: 1 chip from the bank.'));
          row.appendChild(whys);
        }
        res.appendChild(row);
      });
      box.appendChild(res);
      box.appendChild(el('p', 'poem-head', 'the poem so far'));
      box.appendChild(poemSheet(t, false));
    }
    if (t.over) {
      var e = el('button', null, 'The poem');
      e.type = 'button';
      e.addEventListener('click', function () { S.ended = true; saveS(); drawEnd(); });
      box.appendChild(e);
      return;
    }
    if (h.stage === 'voice') {
      var picker = h.picker;
      if (picker === S.seat) {
        box.appendChild(el('p', 'ask', 'Your sentence won. Choose the next word. The table goes one level deeper.'));
        var row = el('div', 'picks');
        h.ring.forEach(function (s) {
          var b = el('button', null, h.words[s]);
          b.type = 'button';
          b.addEventListener('click', function () {
            Array.prototype.forEach.call(row.querySelectorAll('button'), function (x) { x.disabled = true; });
            post('pick', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · ' + S.name + ' picks ' + h.words[s] + ' as the next zero', data: { _: String(s) } })
              .then(function (r) { if (!r.ok) throw new Error(refusal(r)); soon(); })
              .catch(function (er) { $('t-error').textContent = er.message; Array.prototype.forEach.call(row.querySelectorAll('button'), function (x) { x.disabled = false; }); });
          });
          row.appendChild(b);
        });
        box.appendChild(row);
        box.appendChild(mineClock('pickmine'));
      } else {
        box.appendChild(el('p', 'note', t.gone[picker] ? Z.nameOf(t, picker) + ' has left the table, so the host chooses the next word.' : Z.nameOf(t, picker) + ' is choosing the next zero…'));
        if (!t.gone[picker] && !Z.isComputer(t, picker)) box.lastChild.appendChild(clockSpan('pick'));
        if (S.host && !Z.isComputer(t, picker) && (t.gone[picker] || pickLeft(h) <= 0)) {
          var row2 = el('div', 'picks');
          row2.appendChild(el('p', 'note', 'Choose for ' + Z.nameOf(t, picker) + ':'));
          h.ring.forEach(function (s) {
            var b2 = el('button', 'quiet', h.words[s]);
            b2.type = 'button';
            b2.addEventListener('click', function () {
              b2.disabled = true;
              post('pick', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · the host picks ' + h.words[s] + ' for ' + Z.nameOf(t, picker), data: { _: String(s) } }).then(function () { soon(); });
            });
            row2.appendChild(b2);
          });
          box.appendChild(row2);
        }
      }
    } else if (h.pick) {
      box.appendChild(el('p', 'note', Z.nameOf(t, h.picker) + ' picked ' + h.words[h.pick] + '. Dealing the next hand…'));
    } else if (h.noRing) {
      box.appendChild(el('p', 'note', 'Dealing…'));
    }
  }
  // Going on without someone out of time (spine:zero 4.28): they sit out that
  // move only. The host is offered it the moment the two minutes are up, by
  // the same clock everyone sees; a little after, the host's page does it by
  // itself, so a table never stalls on someone who has stepped away. Never
  // the host: the table is theirs, and waits for them.
  function goOn(h, st, phase, who) {
    return post('go', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · the table goes on without ' + names(who), data: { _: st.name, 1: phase, 2: who.join(',') } });
  }
  // The host's button. Left as it stands while nothing about it changes.
  function drawGoOn(t, h) {
    var old = $('m-goon');
    var w = S.host ? waitOn(t, h) : null;
    var who = w ? w.who.filter(function (s) { return s !== S.seat; }) : [];
    var id = w && who.length && w.left <= 0 ? h.n + w.st.name + w.phase + ':' + who.join(',') : '';
    if (old && old.dataset.k === id) return;
    if (old) old.remove();
    if (!id) return;
    var st = w.st, phase = w.phase;
    var b = el('button', 'quiet', 'Go on without ' + names(who));
    b.id = 'm-goon';
    b.dataset.k = id;
    b.type = 'button';
    b.addEventListener('click', function () {
      b.disabled = true;
      goOn(h, st, phase, who).then(function () { soon(); });
    });
    $('t-moves').appendChild(b);
  }
  // By itself, once the grace has passed: written once for those it names.
  // Someone whose move reached the beach first keeps it; the beach's own
  // order decides, not this page.
  function autoGoOn(t, h) {
    var w = waitOn(t, h);
    if (!w || w.left > -GRACE_MS) return;
    var who = w.who.filter(function (s) { return s !== S.seat; });
    if (!who.length) return;
    var st = w.st, phase = w.phase;
    once('go:' + h.n + st.name + phase + ':' + who.join(','), function () { return goOn(h, st, phase, who); });
  }

  // ---- moves: seal, then show ---------------------------------------------------------------
  function secretKey(h, step, seat) { return 'h' + h.n + ':' + step + ':' + seat; }
  function keep(h, step, seat, move, stake) {
    var s = Z.salt();
    S.secrets[secretKey(h, step, seat)] = { move: String(move), stake: stake, salt: s };
    saveS();
    return Z.seal(S.code, h.n, step, seat, String(move), stake, s);
  }
  // A device seals a step once. The panel can be drawn again from an older
  // read just after a tap, with its button live again; a second seal sent
  // then would carry a new salt, and the first (the one the beach keeps)
  // could no longer be shown true: the move would be void. So: a seal on its
  // way, or sent, is never sent again; and a try after a send that failed
  // first reads the room, in case that seal reached the beach after all.
  function sealMine(h, step, move, stake) {
    var k = secretKey(h, step, S.seat), sent = 'seal:' + k;
    if (S.done[sent] || running[sent]) return Promise.resolve();
    running[sent] = true;
    var landed = !S.secrets[k] ? Promise.resolve(false) : readRoom(S.start).then(function (list) { return Z.derive(list, S.code); }).then(function (t) {
      var was = t.hands[h.n - 1], st = was && was.steps[step];
      return !!(st && st.seals[S.seat]);
    });
    return landed.then(function (there) {
      if (there) return { ok: true };            // it did reach the beach: that seal stands, with the move and salt kept here
      return keep(h, step, S.seat, move, stake).then(function (hash) {
        var data = { _: step };
        data[String(S.seat)] = hash;
        return post('seal', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · ' + S.name + ' seals ' + ({ word: 'a word', eye: 'a mark', bond: 'a join', line: 'a sentence and a stake', vote: 'a vote' })[step], data: data });
      });
    }).then(function (r) {
      if (!r.ok) throw new Error(refusal(r));
      S.done[sent] = true;
      saveS();
      voteChoice = 0;
      eyeChoice = 0;
      bondChoice = 0;
      soon();
    }).then(function () { delete running[sent]; }, function (e) { delete running[sent]; throw e; });
  }
  // Show every move this device sealed once the step's seals are all in.
  function showMine(h, st) {
    var data = { _: st.name }, any = false, said = [];
    mySeats().forEach(function (s) {
      if (!st.seals[s] || st.shows[s] || st.skipShow[s]) return;
      var x = S.secrets[secretKey(h, st.name, s)];
      if (!x) return;
      var m = { _: x.move, 1: x.salt };
      if (st.name === 'line') m['2'] = String(x.stake || 0);
      if ((st.name === 'vote' || st.name === 'bond') && x.why) m['3'] = x.why;         // said with the vote or the join, shown with its result
      data[String(s)] = m;
      any = true;
      said.push(Z.nameOf(T, s) + ': ' + (st.name === 'vote' ? 'votes ' + Z.nameOf(T, Number(x.move)) + (x.why ? ' (' + x.why + ')' : '') : st.name === 'eye' ? (x.move === '0' ? 'skips' : 'marks ' + h.words[Number(x.move)]) : st.name === 'bond' ? (x.move === '0' ? 'joins nothing' : (h.ring.indexOf(s) >= 0 ? 'joins ' + h.words[s] + ' to ' : 'names ') + h.words[Number(x.move)]) : st.name === 'line' ? x.move + ' (stake ' + (x.stake || 0) + ')' : x.move));
    });
    if (!any) return Promise.resolve();
    return post('show', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · ' + ({ word: 'words', eye: 'marks', bond: 'joins', line: 'sentences', vote: 'votes' })[st.name] + ' at ' + h.zero + ': ' + said.join(' | '), data: data });
  }

  // ---- what this device does on each read ------------------------------------------------
  var keyBlocked = false;     // Claude refused the key: wait for another
  // A duty whose key is marked once (S.done) never runs again on this device,
  // whatever a later read shows: a move is never written twice.
  function once(key, fn) {
    if (S.done[key]) return;
    duty(key, function () {
      return Promise.resolve().then(fn).then(function (r) {
        if (r && r.ok === false) throw new Error(refusal(r));
        S.done[key] = true;
        saveS();
      });
    });
  }
  var failed = {};
  function duty(key, fn) {
    if (running[key]) return;
    running[key] = true;
    Promise.resolve().then(fn).then(function () {
      delete running[key];
      if (!keyBlocked) $('t-error').textContent = '';
      soon();
    }, function (e) {
      $('t-error').textContent = e && e.message === 'again' ? 'A computer player’s answer could not be used. Asking again in a moment.' : (e && e.message) || 'Something went wrong. Trying again.';
      if (e && (e.status === 401 || e.status === 403)) { keyBlocked = true; drawKeyBox(); }
      // an answer that cannot be used is asked for again slowly, and more slowly each time: it is the host's key that pays
      failed[key] = (failed[key] || 0) + 1;
      var wait = e && e.status === 0 ? 4000 : e && e.message === 'again' ? Math.min(120000, 15000 * failed[key]) : 6000;
      setTimeout(function () { delete running[key]; }, wait);
    });
  }
  function duties() {
    var t = T, h = t.current;
    if (!h || t.phase === 'end' && S.ended) return hostEnd(t, h);
    var st = Z.stepFor(h);
    if (st && st.sealed && !st.shown) once('show:' + h.n + st.name, function () { return showMine(h, st); });
    if (!S.host) return;
    chatter(t, h);
    autoGoOn(t, h);
    var key = sget(KEY);
    if (owesWords(t, h)) { once('bank:' + h.n, function () { return payWords(h); }); return; }
    if (st && !st.closed) {
      var comp = computersWaiting(st);
      if (comp.length) {
        if (keyBlocked) return hostEnd(t, h);
        if (!key) { $('t-error').textContent = 'The computer players need your Anthropic key on this device.'; keyBlocked = true; drawKeyBox(); return; }
        once('cmp:' + h.n + st.name, function () { return computerMoves(key, t, h, st, comp); });
      }
    }
    hostEnd(t, h);
  }
  // Word chips (function:zero 2.1), paid from the bank once the eye has spoken:
  // the host's page reads the tree at that moment and puts the award in the
  // table's record, so every phone reads the same payment for good.
  function owesWords(t, h) {
    return !!(t.open && t.open.chips && h && h.steps.word.shown && !h.banked && h.ring.length && !h.noRing &&
      ['bond', 'line', 'vote', 'voice', 'done'].indexOf(h.stage) >= 0);
  }
  function payWords(h) {
    return readTree().then(function (tree) {
      TREE_JSON = tree;
      var data = { _: 'words' }, said = [];
      h.ring.forEach(function (s) {
        var fresh = !Z.playedBefore(tree, h.words[s]);
        data[String(s)] = fresh ? '2' : '1';
        said.push(h.words[s] + (fresh ? ' +2 (never played before)' : ' +1'));
      });
      return post('bank', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' \u00b7 word chips at ' + h.zero + ': ' + said.join(', '), data: data });
    });
  }
  function hostEnd(t, h) {
    if (!S.host || !h) return;
    var resolved = h.winners.length && (h.stage === 'voice' || h.stage === 'done');
    var treeKey = 'tree:' + h.n;
    if (resolved && !S.done[treeKey]) duty(treeKey, function () { return writePlace(t, h); });
    var treeOk = !resolved || S.done[treeKey];
    if (h.stage === 'voice' && Z.isComputer(t, h.picker) && treeOk && !keyBlocked) {
      var key = sget(KEY);
      if (key) once('pick:' + h.n, function () {
        return askPick(key, t, h, h.picker).then(function (s) {
          return post('pick', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · ' + Z.nameOf(t, h.picker) + ' picks ' + h.words[s] + ' as the next zero', data: { _: String(s) } });
        });
      });
    }
    if (h.stage === 'done' && !t.over && treeOk) {
      var k = 'deal:' + (h.n + 1);
      if (!firstSeen[k]) firstSeen[k] = Date.now();
      var pause = PAUSE_BEFORE_DEAL + (h.noRing && !h.steps.eye ? flipLength(h) : 0) + (h.voice ? BOND_READ_MS : 0);     // the cards are still turning; a bond hand's result is still being read
      if (Date.now() - firstSeen[k] >= pause) once(k, function () { return dealNext(t, h); });
      else schedule(Math.min(POLL_MS, pause - (Date.now() - firstSeen[k]) + 50));
    }
    if (t.over && treeOk) once('closed', function () {
      return post('close', { who: S.name, at: Z.at(h.place), code: S.code, text: S.code + ' · game over: ' + finalLine(t) });
    });
  }
  function computerMoves(key, t, h, st, seats) {
    var ask = st.name === 'word' ? askWord : st.name === 'eye' ? askEye : st.name === 'bond' ? askBond : st.name === 'line' ? askLine : askVote;
    $('t-error').textContent = '';
    return Promise.all(seats.map(function (s) {
      var have = S.secrets[secretKey(h, st.name, s)];
      if (have) return Z.seal(S.code, h.n, st.name, s, have.move, have.stake, have.salt).then(function (hash) { return { s: s, hash: hash }; });
      return ask(key, t, h, s).then(function (mv) {
        return keep(h, st.name, s, mv.move, mv.stake).then(function (hash) {
          if (mv.why) { S.secrets[secretKey(h, st.name, s)].why = mv.why; saveS(); }
          return { s: s, hash: hash };
        });
      });
    })).then(function (sealed) {
      var data = { _: st.name };
      sealed.forEach(function (x) { data[String(x.s)] = x.hash; });
      return post('seal', { who: S.name, at: Z.at(h.place), code: S.code, hand: h.n, text: S.code + ' · the computer players seal ' + ({ word: 'their words', eye: 'their marks', bond: 'their joins', line: 'their sentences and stakes', vote: 'their votes' })[st.name], data: data });
    }).then(function (r) { if (!r.ok) throw new Error(refusal(r)); return r; });
  }
  // The played place goes into the tree: its voice, signed, and each
  // surviving word in its seat. Never over a seat or a voice already there.
  // Another table writing elsewhere in the tree at the same moment could
  // be lost under it, so the write is read back, and sent again if missing.
  function writePlace(t, h, attempt) {
    attempt = attempt || 1;
    var nameOf = function (s) { return Z.nameOf(t, s); };
    var content = Z.placeAfter(h, nameOf);
    return readTree().then(function (tree) {
      TREE_JSON = tree;
      var node = Z.nodeAt(tree, h.place);
      if (node != null && Z.played(node)) {
        if (Z.textOf(node) !== content._) $('t-error').textContent = 'This place already had a voice in the tree, so this hand stays in the room only.';
        return { ok: true, stood: true };
      }
      return write(TREE, { spindle: Z.at(h.place), content: content });
    }).then(function (r) {
      if (!r.ok) throw new Error(refusal(r));
      if (r.stood) return true;
      return readTree().then(function (tree) {
        TREE_JSON = tree;
        return Z.textOf(Z.nodeAt(tree, h.place)) === content._;
      });
    }).then(function (landed) {
      if (!landed) {
        if (attempt >= 4) throw new Error('The tree didn\u2019t keep this place. Trying again.');
        return new Promise(function (r) { setTimeout(r, 700 * attempt); }).then(function () { return writePlace(t, h, attempt + 1); });
      }
      S.done['tree:' + h.n] = true;
      saveS();
    });
  }
  function dealNext(t, h) {
    var place = Z.nextPlace(h);
    if (!place) return Promise.resolve();
    var word = h.noRing ? h.zero : h.words[h.pick];
    return post('deal', { who: S.name, at: Z.at(place), code: S.code, hand: h.n + 1, text: S.code + ' · hand ' + HAND_WORDS[h.n + 1] + ' at ' + word, data: { _: word } });
  }
  function drawKeyBox() {
    if ($('m-key')) return;
    var f = el('form');
    f.noValidate = true;
    var inp = el('input');
    inp.type = 'password'; inp.id = 'm-key'; inp.autocomplete = 'off';
    inp.setAttribute('aria-label', 'Your Anthropic key');
    var b = el('button', null, 'Use this key');
    b.type = 'submit';
    f.appendChild(inp); f.appendChild(b);
    f.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var k = inp.value.trim();
      if (!k) return;
      sset(KEY, k);
      plainCall = false;
      keyBlocked = false;
      f.remove();
      $('t-error').textContent = '';
      soon();
    });
    $('t-error').appendChild(f);
  }

  // ---- the end: the poem card (spine:zero 4.6.1) ---------------------------------------------
  function finalLine(t) {
    var w = t.final || [];
    if (!w.length) return '';
    var c = t.chips[w[0]];
    return w.length === 1 ? Z.nameOf(t, w[0]) + ' wins, with ' + c + ' chips.' : names(w) + ' share the win, with ' + c + ' chips each.';
  }
  function dateWords(stamp) {
    var d = new Date(stamp || now());
    if (isNaN(d)) d = new Date();
    return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric' });
  }
  function poemPlaces(t) {
    return Z.poem(t);
  }
  function signed(n) { return n < 0 ? '\u2212' + (-n) : String(n); }
  function bookLines(t) {
    var book = Z.chipsBook(t);
    return Object.keys(t.seats).map(Number).sort(function (a, b) { return a - b; }).map(function (s) {
      var b = book[s] || { words: 0, bonds: 0, sentences: 0, total: t.chips[s] };
      return { name: t.seats[s].name, words: b.words, bonds: b.bonds || 0, sentences: b.sentences, total: b.total };
    });
  }
  // Everyone who sat, each with chips from words beside chips from sentences.
  // A small table, a line a player: names down the side, the figures across.
  function chipsList(t) {
    var table = el('table', 'look-table book'), head = el('tr'), thead = el('thead'), body = el('tbody');
    var bonded = !!(t.open && t.open.bond);       // a bond table also lists each player's chips from joins
    (bonded ? ['', 'words', 'joins', 'sentences', 'chips'] : ['', 'words', 'sentences', 'chips']).forEach(function (h) { var th = el('th', null, h); th.setAttribute('scope', 'col'); head.appendChild(th); });
    thead.appendChild(head);
    bookLines(t).forEach(function (r) {
      var tr = el('tr'), name = el('th', 'bn', r.name);
      name.setAttribute('scope', 'row');
      tr.appendChild(name);
      tr.appendChild(el('td', null, String(r.words)));
      if (bonded) tr.appendChild(el('td', null, String(r.bonds)));
      tr.appendChild(el('td', null, signed(r.sentences)));
      tr.appendChild(el('td', 'bt', String(r.total)));
      body.appendChild(tr);
    });
    table.appendChild(thead);
    table.appendChild(body);
    return table;
  }
  function sittersLine(t) {
    return Object.keys(t.seats).sort(function (a, b) { return a - b; }).map(function (s) { return t.seats[s].name; }).join(' · ');
  }
  function poemSheet(t, full) {
    var box = el('div', 'poem');
    box.appendChild(el('p', 'top', 'a game of Zero · ' + dateWords(t.open && t.open.stamp)));
    box.appendChild(el('p', 'path', t.hands.map(function (h) { return cap(h.zero); }).filter(function (w, i, a) { return a.indexOf(w) === i; }).join(' · ')));
    poemPlaces(t).forEach(function (p) {
      p.lines.forEach(function (l, i) {
        var d = el('div', 'place');
        if (!i) d.appendChild(el('div', 'pword', p.word));
        var pl = el('div', 'pline'), at = l.thread ? l.line.indexOf(l.thread) : -1;
        if (at < 0) pl.textContent = l.line;
        else {
          // the word this sentence picked up from the poem before it
          pl.appendChild(document.createTextNode(l.line.slice(0, at)));
          var th = el('em', 'thread', l.thread);
          th.title = 'picked up from the poem so far';
          pl.appendChild(th);
          pl.appendChild(document.createTextNode(l.line.slice(at + l.thread.length)));
        }
        d.appendChild(pl);
        d.appendChild(el('div', 'pby', l.name));
        box.appendChild(d);
      });
    });
    if (full && t.open && t.open.chips) box.appendChild(chipsList(t));
    else if (full) box.appendChild(el('p', 'sat', sittersLine(t)));
    if (full && t.over) {
      var tl = Z.titles(t);
      if (tl.length) {
        var ul = el('ul', 'titles');
        tl.forEach(function (x) {
          var li = el('li');
          li.appendChild(el('span', 'tt', x.title));
          li.appendChild(el('span', 'tn', names2(x.names)));
          li.appendChild(el('span', 'tw', x.note));
          ul.appendChild(li);
        });
        box.appendChild(ul);
      }
    }
    return box;
  }
  function names2(list) { return list.length <= 1 ? list.join('') : list.slice(0, -1).join(', ') + ' and ' + list[list.length - 1]; }
  function lastPlace(t) {
    var played = t.hands.filter(function (h) { return h.winners.length; });
    return played.length ? played[played.length - 1].place : (t.current ? t.current.place : '');
  }
  function trailUrl(t) {
    return location.origin + location.pathname + '?trail=' + lastPlace(t);
  }
  function drawEnd() {
    if ($('end').hidden) show('end');
    var t = T;
    $('e-winner').textContent = finalLine(t);
    var box = $('e-poem');
    box.replaceWith(poemSheet(t, true));
    var fresh = document.querySelector('#end .poem');
    fresh.id = 'e-poem';
    $('e-trail').href = trailUrl(t);
    // What this game shows, beneath the poem card, open by default (spine:zero 4.62, 4.91);
    // drawn once a game, so a fold or a lit name stays while the page keeps reading.
    var shows = $('e-shows'), sig = t.code + '|' + t.hands.length + '|' + (t.over ? 1 : 0);
    if (shows.dataset.sig !== sig && window.ZeroLook) {
      shows.dataset.sig = sig;
      shows.textContent = '';
      try {
        var game = window.ZeroLook.tableGame(t);
        var panel = window.ZeroLook.showsPanel(shows, game);
        // Words new to the tree need the tree and the other games, read once,
        // exactly as Look around reads them, so both say the same.
        Promise.all([readTree(), readRoom('0', 25000)]).then(function (r) {
          return window.ZeroLook.games(r[0], r[1]);
        }).then(function (gs) {
          var mine = gs.filter(function (x) { return x.kind === 'table' && Z.codeKey(x.code) === Z.codeKey(t.code) && x.stamp === game.stamp; })[0];
          game.fresh = mine ? mine.fresh : null;
        }).catch(function () { game.fresh = null; }).then(function () {
          if (shows.dataset.sig === sig) window.ZeroLook.setFresh(panel, game);
        });
      } catch (e) { shows.dataset.sig = ''; }
    }
    var notes = $('e-notes');
    notes.textContent = '';
    t.notes.forEach(function (n) {
      var d = el('div', 'n');
      d.appendChild(el('b', null, n.who));
      d.appendChild(el('p', null, n.text));
      notes.appendChild(d);
    });
  }

  // The card as a picture: one printed sheet, drawn like door.js draws its card.
  function fontsReady() {
    if (!document.fonts || !document.fonts.load) return Promise.resolve();
    var loads = Promise.all(['italic 400 40px', 'italic 500 60px', '400 30px'].map(function (f) { return document.fonts.load(f + ' "Cormorant Garamond"'); }));
    return Promise.race([loads, new Promise(function (r) { setTimeout(r, 2500); })]).catch(function () {});
  }
  function cardPicture(t) {
    return fontsReady().then(function () {
      var W = 1080, FACE = '"Cormorant Garamond", Garamond, Georgia, serif';
      var c = document.createElement('canvas');
      var g = c.getContext('2d');
      function wrap(text, font, max) {
        g.font = font;
        var words = String(text).split(/\s+/), lines = [], cur = '';
        words.forEach(function (w) {
          var tryLine = cur ? cur + ' ' + w : w;
          if (g.measureText(tryLine).width > max && cur) { lines.push(cur); cur = w; } else cur = tryLine;
        });
        if (cur) lines.push(cur);
        return lines;
      }
      var parts = [];
      var inner = W - 260;
      parts.push({ t: 'a game of Zero · ' + dateWords(t.open && t.open.stamp), f: 'italic 400 34px ' + FACE, c: '#6d6158', lh: 46 });
      var path = t.hands.map(function (h) { return cap(h.zero); }).filter(function (w, i, a) { return a.indexOf(w) === i; }).join(' · ');
      wrap(path, 'italic 500 46px ' + FACE, inner).forEach(function (l) { parts.push({ t: l, f: 'italic 500 46px ' + FACE, c: '#8e1b1b', lh: 58 }); });
      parts.push({ gap: 40 });
      poemPlaces(t).forEach(function (p) {
        p.lines.forEach(function (l, i) {
          if (!i) parts.push({ t: p.word, f: 'italic 400 32px ' + FACE, c: '#8e1b1b', lh: 44 });
          wrap(l.line, 'italic 400 50px ' + FACE, inner).forEach(function (x) { parts.push({ t: x, f: 'italic 400 50px ' + FACE, c: '#2a2420', lh: 62 }); });
          parts.push({ t: l.name, f: 'italic 400 30px ' + FACE, c: '#6d6158', lh: 42 });
          parts.push({ gap: 30 });
        });
      });
      parts.push({ rule: true });
      if (t.open && t.open.chips) bookLines(t).forEach(function (r) {
        parts.push({ t: r.name + ' \u00b7 ' + r.words + ' from words \u00b7 ' + (t.open.bond ? r.bonds + ' from joins · ' : '') + signed(r.sentences) + ' from sentences \u00b7 ' + r.total, f: 'italic 400 30px ' + FACE, c: '#6d6158', lh: 42 });
      });
      else wrap(sittersLine(t), 'italic 400 30px ' + FACE, inner).forEach(function (l) { parts.push({ t: l, f: 'italic 400 30px ' + FACE, c: '#6d6158', lh: 42 }); });
      var tl = t.over ? Z.titles(t) : [];
      if (tl.length) parts.push({ gap: 18 });
      tl.forEach(function (x) {
        wrap(x.title + ' \u00b7 ' + names2(x.names) + ' \u00b7 ' + x.note, 'italic 400 30px ' + FACE, inner).forEach(function (l) { parts.push({ t: l, f: 'italic 400 30px ' + FACE, c: '#8e1b1b', lh: 42 }); });
      });
      parts.push({ gap: 24 });
      parts.push({ t: 'Zero · made by Matthew Bushell, on David Pinto’s beach', f: 'italic 400 26px ' + FACE, c: '#8a7f74', lh: 36 });
      var H = 170 + parts.reduce(function (a, p) { return a + (p.gap || (p.rule ? 50 : p.lh)); }, 0) + 110;
      c.width = W; c.height = H;
      g.fillStyle = '#f4ecdc'; g.fillRect(0, 0, W, H);
      g.fillStyle = '#faf5ea'; g.fillRect(70, 70, W - 140, H - 140);
      g.strokeStyle = '#b9a98c'; g.lineWidth = 2;
      g.strokeRect(70, 70, W - 140, H - 140);
      g.strokeRect(56, 56, W - 112, H - 112);
      g.textAlign = 'center'; g.textBaseline = 'alphabetic';
      var y = 170;
      parts.forEach(function (p) {
        if (p.gap) { y += p.gap; return; }
        if (p.rule) { g.beginPath(); g.moveTo(W / 2 - 120, y + 10); g.lineTo(W / 2 + 120, y + 10); g.stroke(); y += 50; return; }
        g.font = p.f; g.fillStyle = p.c;
        g.fillText(p.t, W / 2, y);
        y += p.lh;
      });
      return new Promise(function (resolve) { c.toBlob(function (b) { resolve(b); }, 'image/png'); });
    });
  }
  function cardName(t) { return 'zero-' + t.hands.map(function (h) { return h.zero; }).filter(function (w, i, a) { return a.indexOf(w) === i; }).join('-').toLowerCase().replace(/[^a-z0-9-]+/g, '') + '.png'; }
  function keepCard() {
    var said = $('e-said');
    said.textContent = 'Making the card…';
    cardPicture(T).then(function (blob) {
      var a = el('a');
      a.href = URL.createObjectURL(blob);
      a.download = cardName(T);
      document.body.appendChild(a);
      a.click();
      setTimeout(function () { URL.revokeObjectURL(a.href); a.remove(); }, 4000);
      said.textContent = 'The card is in your downloads.';
    }, function () { said.textContent = 'The card couldn’t be made on this device.'; });
  }
  function shareCard() {
    var said = $('e-said'), t = T, url = trailUrl(t);
    var text = 'A game of Zero: ' + poemPlaces(t).map(function (p) { return p.lines[0].line; }).join(' / ');
    cardPicture(t).then(function (blob) {
      var file = blob && window.File ? new File([blob], cardName(t), { type: 'image/png' }) : null;
      if (file && navigator.canShare && navigator.canShare({ files: [file] })) return navigator.share({ files: [file], title: 'Zero', text: text + ' ' + url });
      if (navigator.share) return navigator.share({ title: 'Zero', text: text, url: url });
      if (navigator.clipboard) return navigator.clipboard.writeText(url).then(function () { said.textContent = 'The link to this trail is copied.'; });
      said.textContent = url;
    }).catch(function () {});
  }
  function leaveNote(ev) {
    ev.preventDefault();
    var text = String($('note-text').value || '').trim();
    if (!text || !T) return;
    $('note-go').disabled = true;
    post('note', { who: S.name, at: Z.at(lastPlace(T)), code: S.code, text: text }).then(function (r) {
      if (!r.ok) throw new Error(refusal(r));
      $('note-text').value = '';
      $('note-error').textContent = 'Thank you. Your word is on the beach.';
      soon();
    }).catch(function (e) { $('note-error').textContent = e.message; }).then(function () { $('note-go').disabled = false; });
  }

  // ---- Vote again: a check, never a game (zero.html?revote=1) ----------------------------
  // The computer players vote again on the sentences of games already played,
  // by the law as it stands now and with every sentence unsigned, to show how
  // their judgement has changed since. It counts their votes for people, in
  // the hands where a person had a sentence on the table. Nothing is written.
  function openRevote() {
    show('revote');
    try { var u = new URL(inviteUrl('')); u.searchParams.set('revote', '1'); history.replaceState(null, '', u.href); } catch (e) {}
    $('rv-key-part').hidden = !!sget(KEY);
    $('rv-out').textContent = '';
    $('rv-say').textContent = '';
    readLaw().then(function (law) {
      $('rv-law').textContent = String(law).split('\n').filter(function (l) { return /^The craft:/.test(l); })[0] || '';
    }, function () {});
  }
  function runRevote() {
    var typed = String($('rv-key').value || '').trim();
    if (typed) { sset(KEY, typed); $('rv-key').value = ''; }
    var key = sget(KEY);
    if (!key) { $('rv-key-part').hidden = false; $('rv-key').focus(); return; }
    $('rv-key-part').hidden = true;
    var go = $('rv-go'), say = $('rv-say'), out = $('rv-out');
    go.disabled = true;
    out.textContent = '';
    say.textContent = 'Reading the games…';
    plainCall = false;
    Promise.all([readLaw(), readRoom('0', 25000)]).then(function (r) {
      $('rv-law').textContent = String(r[0]).split('\n').filter(function (l) { return /^The craft:/.test(l); })[0] || '';
      return window.ZeroLook.tables(r[1]);
    }).then(function (tables) {
      var jobs = [];
      tables.forEach(function (t) {
        t.hands.forEach(function (h) {
          if (!h.winners.length) return;
          if (!Object.keys(h.lines).some(function (s) { return !Z.isComputer(t, Number(s)); })) return;
          Object.keys(h.votes).map(Number).forEach(function (s) { if (Z.isComputer(t, s)) jobs.push({ t: t, h: h, s: s, then: h.votes[s] }); });
        });
      });
      if (!jobs.length) { say.textContent = 'No game yet where a person and computer players wrote sentences at the same table.'; return; }
      var done = 0, next = 0, failed = null;
      var worker = function () {
        if (failed || next >= jobs.length) return Promise.resolve();
        var j = jobs[next++];
        return askVote(key, j.t, j.h, j.s).then(function (v) {
          j.now = Number(v.move);
          j.why = v.why;
          done++;
          say.textContent = 'Voting again… ' + done + ' of ' + jobs.length;
        }, function (e) { failed = e; }).then(worker);
      };
      say.textContent = 'Voting again… 0 of ' + jobs.length;
      return Promise.all([worker(), worker(), worker(), worker()]).then(function () {
        if (failed) throw failed;
        drawRevote(jobs);
        say.textContent = 'Nothing was written to the beach.';
      });
    }).catch(function (e) {
      if (e && (e.status === 401 || e.status === 403)) { sset(KEY, null); $('rv-key-part').hidden = false; }
      say.textContent = e && e.status != null ? e.message : 'The beach is out of reach just now. Try again.';
    }).then(function () { go.disabled = false; });
  }
  function drawRevote(jobs) {
    var out = $('rv-out');
    out.textContent = '';
    var person = function (j, seat) { return !Z.isComputer(j.t, seat); };
    var count = function (list, when) { return list.filter(function (j) { return person(j, j[when]); }).length; };
    var total = el('p', 'rv-total');
    total.appendChild(document.createTextNode('Computer players gave people '));
    total.appendChild(el('b', null, count(jobs, 'then') + ' of ' + jobs.length));
    total.appendChild(document.createTextNode(' votes when these games were played, and '));
    total.appendChild(el('b', null, count(jobs, 'now') + ' of ' + jobs.length));
    total.appendChild(document.createTextNode(' voting again now.'));
    out.appendChild(total);
    // game by game
    var tables = [];
    jobs.forEach(function (j) { if (tables.indexOf(j.t) < 0) tables.push(j.t); });
    var ul = el('ul', 'look-list rv-games');
    tables.forEach(function (t) {
      var mine = jobs.filter(function (j) { return j.t === t; });
      var li = el('li');
      li.appendChild(el('span', 'lw', cap(t.hands[0].zero)));
      li.appendChild(document.createTextNode(' \u00b7 ' + count(mine, 'then') + ' of ' + mine.length + ' then \u00b7 ' + count(mine, 'now') + ' of ' + mine.length + ' now'));
      ul.appendChild(li);
    });
    out.appendChild(ul);
    // every vote that goes to a person now, with its reason
    var won = jobs.filter(function (j) { return person(j, j.now); });
    if (won.length) {
      out.appendChild(el('p', 'poem-head', 'votes for a person now, and why'));
      var wl = el('div', 'results');
      won.forEach(function (j) {
        var row = el('div', 'result');
        var sum = el('div', 'result-sum');
        sum.appendChild(el('span', 'l', j.h.lines[j.now].line));
        sum.appendChild(el('span', 'by', Z.nameOf(j.t, j.now) + ' \u00b7 at ' + j.h.zero));
        row.appendChild(sum);
        var whys = el('ul', 'whys'), li = el('li');
        li.appendChild(el('b', null, Z.nameOf(j.t, j.s)));
        li.appendChild(document.createTextNode(j.why ? ': ' + j.why : ' voted for it.'));
        whys.appendChild(li);
        row.appendChild(whys);
        wl.appendChild(row);
      });
      out.appendChild(wl);
    }
  }

  // ---- Look around (spine:zero 4.9) ----------------------------------------------------------
  // The tree, every game played as its poem card, and what each game shows,
  // read live from the tree and the whole room; nothing is written.
  function openLook() {
    show('look');
    try { var u = new URL(inviteUrl('')); u.searchParams.set('look', '1'); history.replaceState(null, '', u.href); } catch (e) {}
    var box = $('look-body');
    box.textContent = '';
    box.appendChild(el('p', 'look-note', 'Reading the tree\u2026'));
    Promise.all([readTree(), readRoom('0', 25000)]).then(function (r) {
      return window.ZeroLook.games(r[0], r[1]).then(function (gs) { window.ZeroLook.render(box, r[0], gs); });
    }).catch(function () {
      box.textContent = '';
      box.appendChild(el('p', 'error', 'The tree is out of reach just now. Try again in a moment.'));
    });
  }

  // ---- a trail read on its own --------------------------------------------------------------
  function trailView(digits) {
    show('trailview');
    var box = $('v-poem');
    box.textContent = 'Reading the tree…';
    readTree().then(function (tree) {
      var tr = Z.trail(tree, digits).filter(function (x) { return x.word; });
      box.textContent = '';
      box.appendChild(el('p', 'top', 'a trail of Zero'));
      box.appendChild(el('p', 'path', tr.map(function (x) { return cap(x.word); }).join(' · ')));
      tr.forEach(function (x) {
        if (!x.voice) return;
        voiceParts(x.voice).forEach(function (v, i) {
          var d = el('div', 'place');
          if (!i) d.appendChild(el('div', 'pword', x.word));
          d.appendChild(el('div', 'pline', v.line));
          if (v.by) d.appendChild(el('div', 'pby', v.by));
          box.appendChild(d);
        });
      });
      if (!tr.length) box.appendChild(el('p', 'soft it', 'This trail isn’t in the tree.'));
    }, function () { box.textContent = 'The tree is out of reach just now.'; });
  }
  // "line (Name, 3 votes of 7)" or 'tied, …: "a" (A) and "b" (B)' → [{line, by}].
  function voiceParts(v) {
    var tie = /^tied,[^:]*:\s*(.*)$/.exec(v);
    if (tie) {
      var out = [], re = /[“"]([^”"]+)[”"]\s*\(([^)]+)\)/g, m;
      while ((m = re.exec(tie[1]))) out.push({ line: m[1], by: m[2] });
      if (out.length) return out;
    }
    var one = /^(.*)\s\(([^,()]+),[^()]*\)\s*$/.exec(v);
    return one ? [{ line: one[1], by: one[2] }] : [{ line: v, by: '' }];
  }

  // ---- wiring ------------------------------------------------------------------------------------
  $('door-host').addEventListener('click', function () { setMode('host'); });
  $('door-join').addEventListener('click', function () { setMode('join'); });
  $('door-look').addEventListener('click', openLook);
  $('w-copy').addEventListener('click', copyLink);
  $('w-share').addEventListener('click', shareLink);
  $('w-link').addEventListener('focus', function () { $('w-link').select(); });
  $('w-key-go').addEventListener('click', addKey);
  $('w-key').addEventListener('keydown', function (ev) { if (ev.key === 'Enter') { ev.preventDefault(); addKey(); } });
  $('w-key-forget').addEventListener('click', function () { sset(KEY, null); drawWaiting(); });
  $('places-more').addEventListener('click', function () {
    if (deeper) { deeper = ''; loadPlaces(); return; }
    moreShown = true; drawPlaces();
  });
  $('lobby-form').addEventListener('submit', function (ev) {
    ev.preventDefault();
    if (mode === 'host') openTable(); else if (mode === 'join') joinTable();
  });
  setKind(kind);
  $('kind-line').addEventListener('click', function () { setKind('line'); });
  $('kind-bond').addEventListener('click', function () { setKind('bond'); });
  $('deal-go').addEventListener('click', dealFirst);
  $('w-leave').addEventListener('click', leave);
  $('t-close-go').addEventListener('click', function () { closeAsk(true); });
  $('t-close-no').addEventListener('click', function () { closeAsk(false); });
  $('t-close-yes').addEventListener('click', closeGame);
  $('e-keep').addEventListener('click', keepCard);
  $('e-share').addEventListener('click', shareCard);
  $('e-deeper').addEventListener('click', function () {
    var lp = T ? lastPlace(T) : '';
    forgetTable();
    clearTimeout(timer);
    lobby(true, lp);
  });
  $('rv-go').addEventListener('click', runRevote);
  $('rv-key').addEventListener('keydown', function (ev) { if (ev.key === 'Enter') { ev.preventDefault(); runRevote(); } });
  $('f-back').addEventListener('click', backToLobby);
  $('f-ask-yes').addEventListener('click', leaveGame);
  $('f-ask-no').addEventListener('click', function () { footAsk(''); });
  $('note-form').addEventListener('submit', leaveNote);
  document.addEventListener('visibilitychange', function () { if (!document.hidden && S) soon(); });
  setInterval(everySecond, 1000);

  if (window.Door) window.Door.onNamed(drawWho);
  drawFoot();
  var invite = Z.codeKey(params.get('table') || params.get('code') || '');
  if (params.get('trail')) trailView(Z.digitsOf(params.get('trail')));
  else if (params.get('look')) openLook();
  else if (params.get('revote')) openRevote();
  else if (/^[A-Z]+[0-9]+$/.test(invite)) invited(invite);
  else if (S && S.code && S.start) { show('table'); $('t-status').textContent = 'Finding the table…'; enterTable(); }
  else lobby();
})();
