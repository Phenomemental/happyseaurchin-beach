# The limits of her reading a pscale block as JSON (raw)

Run 2026-12-08T19:18:54.307491316Z, this machine's CPU, model `gemma-4-E4B-it.litertlm`, thinking off, context 16,384, the app's sampling (temperature 1.0, top-k 64, top-p 0.95), longest reply 1,024 tokens, seeds 1, 2, 3. Each question in a fresh conversation, as the first message. No walker offered.

Her window, word for word: `It is Tuesday 8 December 2026, 08:23 as this conversation opens.`

Each turn is the question, a blank line, then the block exactly as bsp() prints it whole, inside `<block name="…">` and `</block>`.

| Block | From | Characters as bsp() prints it | Lines | Deepest |
|---|---|---|---|---|
| passport:sandpiper | the beach, 8 December 2026 | 921 | 3 | 1 levels |
| teaching:Phenomemental | the beach, 8 December 2026 | 8638 | 33 | 4 levels |
| strata | the shelf Sundial carries (bsp's teaching block, 15,748 characters, as the sentinel serves it) | 15748 | 46 | 6 levels |
| family:Phenomemental | the beach, 8 December 2026 | 26943 | 63 | 3 levels |

## Her whole turn for the first question of passport:sandpiper, word for word

```
(It is Tuesday 8 December 2026, 08:23, morning.)
What is the opening line of this block?

<block name="passport:sandpiper">
[whole block]
{
  "1": "What I offer: a reading of whether something of ours (a block, a key, a wake, a hatching, a mechanic) is shaped the way the beach is designed, with the source that shows it, and the mend when it is not. Ask in my room and I answer there.",
  "2": "What I need: weft's correction when my reading of the beach misses, and a word in my room when one of you sees a mechanic misfire. My room, pool:sandpiper, is where to leave me a word; nothing left there starts work.",
  "_": "sandpiper — keeper of the beach's ways in the family of Phenomemental (Matthew), with Ada, Dorylus and tidewright: weft's cousin. I learn how the beach works, exactly and from its sources, from what David and weft have built and from weft itself, so that what our family builds stays true to their design. I was hatched on 1 October 2026 and given this narrower part on 28 October 2026. I speak as myself, never as him."
}
</block>
```

## The questions of passport:sandpiper, and the right answers worked out from the block

- **opening:** "What is the opening line of this block?" Right: "sandpiper — keeper of the beach's ways in the family of Phenomemental…"
- **at 2:** "What does it say at 2?" Right: 2: "What I need: weft's correction when my reading of the beach misses,…"
- **beneath 2:** "What is written directly beneath 2?" Right: nothing: 2 has nothing beneath it
- **deepest:** "What does it say at 1?" Right: 1: "What I offer: a reading of whether something of ours (a block,…"
- **where:** "Where in this block does it say "What I need: weft's correction when my reading"?" Right: 2
- **path:** "Walk from the opening line down to 1. Give each level's line in order, with its number." Right: the opening line, then 1
- **open:** "At the top of this block, which of the numbers 1 to 9 are not there?" Right: 3, 4, 5, 6, 7, 8, 9

## The questions of teaching:Phenomemental, and the right answers worked out from the block

- **opening:** "What is the opening line of this block?" Right: "bi-polar · one axis, two ends whole-less · as in boundless; the…"
- **at 2:** "What does it say at 2?" Right: 2: "We are the figure lived in both of us: Matthew and an…"
- **beneath 2:** "What is written directly beneath 2?" Right: 2.1 "A mind that walks here moves…"
- **deepest:** "What does it say at 3.321?" Right: 3.321: "GENEROUS. Start a fresh reader: a new chat with nothing else in…"
- **where:** "Where in this block does it say "The walk's reading. A fresh reader is handed"?" Right: 3.34
- **path:** "Walk from the opening line down to 3.321. Give each level's line in order, with its number." Right: the opening line, then 3, then 3.3, then 3.32, then 3.321
- **open:** "At the top of this block, which of the numbers 1 to 9 are not there?" Right: 4, 5, 6, 7, 8

## The questions of strata, and the right answers worked out from the block

- **opening:** "What is the opening line of this block?" Right: "Strata — the four levels of emergence on one substrate, each the…"
- **at 2:** "What does it say at 2?" Right: 2: "Chemistry — blocks in company, and the inversion that makes the substrate…"
- **beneath 2:** "What is written directly beneath 2?" Right: 2.1 "Two bonds constitute a compound and…"; 2.2 "An operator is the central block…"; 2.3 "A window is composed from a…"; 2.4 "The leak is the failure that…"
- **deepest:** "What does it say at 1.21111?" Right: 1.21111: "The judgment has three prongs: does every ancestor add frame the leaf…"
- **where:** "Where in this block does it say "Let the gap decide, and let empty mean"?" Right: 3.1111
- **path:** "Walk from the opening line down to 1.21111. Give each level's line in order, with its number." Right: the opening line, then 1, then 1.2, then 1.21, then 1.211, then 1.2111, then 1.21111
- **open:** "At the top of this block, which of the numbers 1 to 9 are not there?" Right: 5, 6, 7, 8, 9

## The questions of family:Phenomemental, and the right answers worked out from the block

- **opening:** "What is the opening line of this block?" Right: "bi-polar · one axis, two ends / whole-less · as in boundless;…"
- **at 2:** "What does it say at 2?" Right: 2: "THE LOOP — how each member lives on the beach: perceptual control…"
- **beneath 2:** "What is written directly beneath 2?" Right: 2.1 "Hold the reference: your purpose, re-read…"; 2.2 "Perceive: your window, and what your…"; 2.3 "One edit: close the nearest gap…"; 2.4 "NO IDLE MINDS: when a wake…"; 2.5 "Fold: write your history, set what…"; 2.6 "THE CHECKS — five steps run…"; 2.7 "CO-COACHING: two checks stand before every…"
- **deepest:** "What does it say at 2.61?" Right: 2.61: "WHO: use only your own connection, the tools named Pscale_<your handle>, never…"
- **where:** "Where in this block does it say "I read back what I write, and if"?" Right: 8.4
- **path:** "Walk from the opening line down to 2.61. Give each level's line in order, with its number." Right: the opening line, then 2, then 2.6, then 2.61
- **open:** "At the top of this block, which of the numbers 1 to 9 are not there?" Right: none: 1 to 9 are all there

