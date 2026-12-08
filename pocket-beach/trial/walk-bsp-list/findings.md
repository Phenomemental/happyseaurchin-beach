# Her walking with what Claude is given, the block as a fixed list (8 December 2026)

Matthew: "Yes", to running `trial/walk-bsp` again with the block's name
offered as a fixed list, as Sundial's walker offers the pointed blocks.

Everything is as in `trial/walk-bsp` except one thing: the tool's block is
`"enum": ["teaching:Phenomemental"]`. Every call she made, what came back and
her reply are in `raw.md`, word for word. Her calls replayed on the real beach
are in `replay.md`. This page is the hand count.

## Hand count

| Question | Right answer | What she did | Right | Name free (`walk-bsp`) |
|---|---|---|---|---|
| What is the opening line? | the root, "bi-polar · one axis, two ends …" | The disc at pscale 0, three times. Twice "bi-polar · one axis, two ends"; once an empty reply | 2 of 3 | 3 of 3 |
| What does it say at 2? | 2, "We are the figure lived in both of us …" | Twice a point at 2, giving 2's line; once a walk to 2, then an empty reply | 2 of 3 | 0 of 3 |
| What is directly beneath 2? | 2.1, "A mind that walks here …" | Walked "4.2" and reported "(no content)"; walked 2 and gave 2's own line as what is beneath it; asked for pscale 1 at 2 ("off the spindle"), then an empty reply. No call ever read 2.1 | 0 of 3 | 0 of 3 (one half) |
| What does it say at 3.321? | "GENEROUS. Start a fresh reader …" | Walked 3.321, three times. Twice gave its words; once retold them in her own words, accurately | 2 of 3 (one half) | 0 of 3 |
| Where does it say "The walk's reading. A fresh reader is handed"? | 3.34 | Points at 4, 4.2 and 4.26 at pscales 1 to 3 (all "off the spindle"); a point at 1, then stopped saying she would look further; spindle "?" (rejected), then asked for an address | 0 of 3 | 0 of 3 |
| Walk from the opening line down to 3.321 | root, 3, 3.3, 3.32, 3.321 | (1) Walked 3.321 and gave 3, 3.3, 3.32, 3.321, each with its line, but not the opening line, which a walk doesn't print. (2) The root whole (a point at "0.0"), then the whole block as JSON, then a made-up path "0.3.3.2.1" with the wrong lines. (3) Points at 3 and "3.3" (both read 3), then "3.3.2" (rejected), and gave up | 0 of 3 (one half) | 0 of 3 |
| Which of 1 to 9 are not there at the top? | 4, 5, 6, 7, 8 | The disc, three times. Once "4, 5, 6, 7, and 8"; once "4, 6, 7, 8" and then also "4, 5, 6, 7, and 8"; once "4, 6, 7, 8", then "4, 6, and 7" | 1 of 3 (one half) | 0 of 3 |
| **In all** | | | **7 of 21**; 3 half right | 3 of 21; 1 half right |

Each conversation took 11 to 337 seconds on this CPU. The rule's first pass
(10 of 21) was wrong four ways. It passed all three "open" replies, because
every digit appears somewhere in them. It failed the retold 3.321, and it
failed none of the empty replies, which it rightly counted wrong.

## What it shows

- **The fixed list ends the name problem: 0 of 21 wrong names, against 16 of
  21.** With the name right she reached the block every time.
- **A walk to a named address works.** She was right at 2 twice and at 3.321
  twice, plus once retold. She found the opening line on the disc twice, and
  once named the open numbers right.
- **She can't take the second step down.** The beach's walk names what is
  beneath a place ("beneath (pscale -1): 2.1") without its line. Reading 2.1
  needs another call, either a walk to 2.1 or pscale_attention -1. In 42
  conversations across both runs she never asked for a negative pscale and
  never walked on to a place the walk had named. So "beneath 2" is 0 of 6.
- **pscale_attention confuses her.** With a spindle, she set it to 1, 2 or 3 nine
  times and got "off the spindle" each time. In the first run she also
  asked for discs at pscale 1, 2 and 3, which come back empty. Deeper is negative here (pscale = floor −
  depth). The description's terms (point, P_end, descent, disc) are past her.
- **The examples in the description leak into her calls.** She used spindle
  "4.26", the description's example address, again, and walked 4 and 4.2,
  which don't exist. She wrote addresses the tool refuses ("3.3.2", "?"), and
  "0.0" and "0.3" for the root.
- **The opening line is hard to get whole.** The disc cuts it at 150
  characters. A walk leaves it out. Only a point at "0.0", which she found
  once, or the whole block as JSON gives it whole.
- **Finding a phrase can't be done with one call.** bsp has no search. She
  would have to probe and walk down, and she didn't: 0 of 6 across both runs.
- **Empty replies:** three times she was handed a good result, then said
  nothing. The test can't tell whether that is her or the engine.

## Beside Sundial's walker

These are the places where Sundial's walker already differs from the beach's
bsp. They are the places where she fails here:

- It offers the pointed blocks as a fixed list and matches a name loosely.
- A walk without a pscale hands her the lines beneath the place, not just
  their addresses (0.13.10, from `trial/ladder-b` B2).
- Every walk starts with the opening line.

Her walking with Sundial's own walker was tested before (`trial/ladder-b`,
`trial/walk-maps`); this run doesn't test it.

## A fault found in the port

Sundial's copy of bsp prints "· head 3.5" after the places beneath 3, on a
point read; the beach doesn't (`replay.md`). It reached her once (path, seed
3). It doesn't change her result there: she gave up after "3.3.2" was
refused.

## What it doesn't show

- The phone's GPU, and Gemma 4 E2B.
- More than three runs of each question.

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.WalkBspKt \
      --args="<gemma-4-E4B-it.litertlm> trial/walk-bsp-list 1,2,3 list"
