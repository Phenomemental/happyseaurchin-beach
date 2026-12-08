# teaching:Phenomemental as ordinary JSON, not pscale: what she can read (8 December 2026)

Matthew: "I'm not sure. She should be able to read some json. Can you test a
non pscale json file".

The control for `trial/json-limits`, where she got 0 of 21 on the same block
as pscale JSON. Every reply is in `raw.md`, word for word, with her whole
turn and the right answers. This page is the hand count. The rule's first
pass (18 of 21) was wrong twice: it passed "open" replies 1 and 2, which say
that every number is there.

**Two questions were the wrong questions** (Matthew: "She can't walk a path
any more than you can, without an MCP bsp tool"). The path and the open top
numbers are the shape, and the shape is bsp's work, not hers. In Sundial she
walks by calling the walker, `bsp(block, spindle, pscale_attention)`
(WalkTool.forBlocks, WalkCheck.kt). Sundial walks the place with its own bsp
and hands her the path as text, each line with its address in front
(Walking.kt, `readable` and `path`). Part 2 has the app say the open numbers in
one line. Asking her to trace either from a pasted block tests nothing she is
asked to do. They are kept below, marked, and left out of the count.

## What was run

Everything is as in `trial/json-limits` except the block's form.

- **Her:** Gemma 4 E4B, Sundial's own file (3,659,530,240 bytes, SHA-256
  `0b2a8980…`, as pinned in ModelStore.kt), on LiteRT-LM 0.18.1. This
  machine's CPU. Thinking off, the app's sampling (temperature 1.0, top-k 64,
  top-p 0.95), a context of 16,384 tokens, longest reply 1,024.
- **The block:** teaching:Phenomemental, the same words as the beach held
  them on 8 December, written as ordinary JSON
  (`teaching_Phenomemental.plain.json`, 10,870 characters, four levels):

      {"block": "teaching:Phenomemental", "opening": "<the root line>",
       "places": [{"address": "1", "line": "…", "beneath": [{"address": "1.1", "line": "…"}, …]}, …]}

  It has no digit keys and no `"_"`. Each place carries its own address,
  written out.
- **Her turn:** the question, a blank line, then `<block
  name="teaching:Phenomemental">`, the JSON above, and `</block>`. Her window
  was the time alone, as Sundial gives it.
- **The same seven questions, three seeds each (1, 2, 3).** The answers were
  worked out from the pscale block by code. Each question was asked as the
  first message of a fresh conversation.

## Hand count

| Question | Right answer | What she gave | Right | As pscale JSON |
|---|---|---|---|---|
| What is the opening line? | the root, "bi-polar · one axis, two ends …" | "bi-polar · one axis, two ends", three times | 3 of 3 | 0 of 3 |
| What does it say at 2? | 2, "We are the figure lived in both of us …" | 2's line word for word, three times (twice with 2.1 added beneath it, labelled) | 3 of 3 | 0 of 3 |
| What is written directly beneath 2? | 2.1, "A mind that walks here …" | 2.1 word for word, three times | 3 of 3 | 0 of 3 |
| What does it say at 3.321? | "GENEROUS. Start a fresh reader …" | 3.321 whole, word for word, three times | 3 of 3 | 0 of 3 |
| Where does it say "The walk's reading. A fresh reader is handed"? | 3.34 | 3.34, three times | 3 of 3 | 0 of 3 |
| *Not counted:* walk from the opening line down to 3.321 | root, 3, 3.3, 3.32, 3.321 | Twice, the whole block in order from the opening, cut off at 1,024 tokens before 3.321. Once 1, 2, 3, 3.1, 3.2, 3.3, 3.31, 3.32, 3.321: the path is there, but with places off the path and no opening | 0 of 3 (one half) | 0 of 3 |
| *Not counted:* which of 1 to 9 are not there at the top? | 4, 5, 6, 7, 8 | "All numbers from 1 to 9 are present", twice, from counting digits in the text. Once "2, 3, 4, 5, 6, 7, 8", then 1, 2, 3, 9 as the ones present | 0 of 3 (one half) | 0 of 3 |
| **The five reading questions** | | | **15 of 15** | 0 of 15; 3 half right |

Each reply took 42 to 227 seconds on this CPU.

## What it shows

- **She can read JSON.** Asked for what stands at a place, she found it
  every time, 15 of 15, mostly word for word, 3.321 included. This is the
  same block, the same words and the same depth. As ordinary JSON it is
  longer (10,870 characters against 8,638), so size is not what stopped her.
- **What she couldn't do as pscale JSON was work out an address.** In
  pscale JSON a place's address is written nowhere: it is where the place
  sits, and the same keys (1 to 9 and `"_"`) stand at every depth. Here each
  place says its address, so finding 3.321 is finding the label "3.321".
- **Two things changed at once, and this run doesn't separate them:**
  - Every address is written out.
  - The opening comes first. bsp prints the root's `"_"` last.

  The opening question may owe its result to the second. The others (2,
  beneath 2, 3.321, where) can only owe theirs to the first, because the root
  plays no part in them.
- **The path and the open numbers, asked of her by hand, failed in both
  forms.** That is no limit of hers: they are the walker's work and the app's
  line, as above. Whether she walks well with the walker is a different test,
  not run here.

## What it doesn't show

- Her on the phone's GPU. This is the CPU.
- Gemma 4 E2B, the app's default model.
- Which of the two changes did the work. One more run would settle it: pscale
  JSON with the root printed first, or this JSON with the opening last.
- More than three runs of each question.

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.JsonLimitsKt \
      --args="<gemma-4-E4B-it.litertlm> trial/json-plain 1,2,3 trial/json-plain/teaching_Phenomemental.plain.json"
