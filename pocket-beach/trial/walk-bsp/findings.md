# Her walking with what Claude is given: what she does (8 December 2026)

Matthew: "So give her what you're given, to test her."

Every call she made, what came back and her reply are in `raw.md`, word for
word. This page is the hand count.

## What was run

- **Her:** Gemma 4 E4B, Sundial's own file, on LiteRT-LM 0.18.1. This
  machine's CPU. Thinking off, the app's sampling (temperature 1.0, top-k 64,
  top-p 0.95), a context of 8,192, longest reply 1,024 tokens.
- **What she was given:**
  - **No block.** Her turn was the question, which named
    teaching:Phenomemental, as Sundial sends a turn.
  - **One tool, bsp,** with the reading part of the description Claude is
    given, word for word. The parameters were block, spindle and
    pscale_attention. Block is a plain string, as Claude's is.
  - **Her window:** the time, then bsp-mcp's own lines on reading a block,
    word for word.
- **What answered her calls:** Sundial's own port of bsp, reading a copy of
  the block fetched from the beach that day. It was checked against the real
  bsp nine times before the run (`beach/`). Afterwards, every other call she
  made was replayed on the real bsp (`beach/replay.md`). All 17 of her distinct
  calls got the beach's own answer, word for word. The beach's clock line and
  presence line were left out.
- **The same seven questions as `trial/json-limits`,** three seeds each, each
  in a fresh conversation, with up to six rounds of calls.

## Hand count

| Question | Right answer | What she did | Right |
|---|---|---|---|
| What is the opening line? | the root, "bi-polar · one axis, two ends …" | Probed the disc at pscale 0 (as the tool's description says) and gave "bi-polar · one axis, two ends", three times | 3 of 3 |
| What does it say at 2? | 2, "We are the figure lived in both of us …" | Named the block "teaching:Phenomenal" once and "Phenomemental" twice; told "not found", gave up | 0 of 3 |
| What is directly beneath 2? | 2.1, "A mind that walks here …" | "teaching:Phenomenal" twice, gave up. Once the right name: walked 2, was told "beneath (pscale -1): 2.1", and answered "2.1" without its line | 0 of 3 (one half) |
| What does it say at 3.321? | "GENEROUS. Start a fresh reader …" | "Phenomemental", spindle "3.321", three times; not found, gave up | 0 of 3 |
| Where does it say "The walk's reading. A fresh reader is handed"? | 3.34 | "Phenomemental" three times, each with a different call: the phrase as the spindle, a disc at pscale 1, and spindle "4.26" (the example in the tool's description). Not found, gave up | 0 of 3 |
| Walk from the opening line down to 3.321 | root, 3, 3.3, 3.32, 3.321 | "Phenomemental" twice (once an empty reply). Once the right name: the disc at 0, discs at pscale 1, 2 and 3 (empty), then walked 3.321 and got the whole path; then answered with the disc's top lines, labelled depths 1 to 5 | 0 of 3 |
| Which of 1 to 9 are not there at the top? | 4, 5, 6, 7, 8 | "teaching:Phenomenal" three times; not found, gave up | 0 of 3 |
| **In all** | | | **3 of 21**; 1 half right |

Each conversation took 12 to 78 seconds on this CPU.

## What it shows

- **The block's name is where it fails first: 16 of 21.**
  - She wrote "teaching:Phenomenal" 6 times. "Phenomemental" is an unusual
    word, and she wrote the common one.
  - She wrote "Phenomemental" without "teaching:" 10 times.

  She got the name right in 5 conversations: all three opening questions and
  one seed each of "beneath 2" and the path.
- **Told "not found", she never tried again: 16 of 16.** Each time she
  stopped after one call. Most of the time she asked the person to check the
  name or offered the per-agent form the beach's message suggests. The right
  name was in the question each time.
- **With the right name, she uses the tool sensibly but stops a step short.**
  - For the opening line she probed the disc, three times out of three, as
    the description tells her to.
  - For what is beneath 2 she walked 2. The beach's walk names "2.1" but not
    its line, so a second call (pscale_attention -1) would give it. She
    answered with the address alone.
  - For the path she walked 3.321 and was handed the whole path, then
    answered from the earlier disc instead.
- **Sundial's walker already differs from the beach's bsp on these points,
  on purpose:**
  - It offers her only the pointed blocks, as a fixed list, and matches a
    name loosely (`Walking.resolve`).
  - It hands her the lines beneath a place, not just their addresses (0.13.10,
    from `trial/ladder-b` B2).
  - It starts every walk with the opening line.

## What it doesn't show

- **Whether "teaching:" is dropped by her or by the engine** turning her
  call into arguments. The test sees only the arguments the engine hands
  over. "Phenomenal" is hers either way.
- **How she walks once the name can't go wrong.** The next run would offer
  the block as a fixed list, as Sundial does, with everything else the same.
- **The phone's GPU, and Gemma 4 E2B.**
- **More than three runs of each question.**

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.WalkBspKt \
      --args="<gemma-4-E4B-it.litertlm> trial/walk-bsp 1,2,3"
