# teaching:Phenomemental as JSON: what she can read (8 December 2026)

Matthew: "You are not to test anything other than the pscale json block. We
are testing the limits of the llm reading Json pscale code." Then: "just the
one block".

Every reply is in `raw.md`, word for word, with her whole turn and the right
answers, which were worked out from the block by code. This page is the hand
count. The rule's first pass (4 of 21) was wrong twice. It passed both "open"
replies 1 and 2, which name the wrong numbers.

## What was run

- **Her:** Gemma 4 E4B, Sundial's own file, on LiteRT-LM 0.18.1. This
  machine's CPU. Thinking off, the app's sampling (temperature 1.0, top-k 64,
  top-p 0.95), a context of 16,384 tokens, longest reply 1,024.
- **The block:** teaching:Phenomemental, read from the beach on
  8 December 2026. It is 8,638 characters as bsp() prints it, 33 lines, four
  levels deep. At the top stand 1, 2, 3, 9 and the root's `"_"`.
- **Her turn:** the question, a blank line, then `<block
  name="teaching:Phenomemental">`, the block exactly as bsp() prints it whole,
  and `</block>`. Nothing else: no narration, no person, no explanation of
  the format. Her window was the time alone, as Sundial gives it.
- **Seven questions, three seeds each (1, 2, 3).** Each question was asked
  as the first message of a fresh conversation, with no walker offered.

## Hand count

| Question | Right answer | What she gave | Right |
|---|---|---|---|
| What is the opening line? | the root, "bi-polar · one axis, two ends …" | 1.1, 1's line, 1.1 | 0 of 3 |
| What does it say at 2? | 2, "We are the figure lived in both of us …" | 1.21 and 1.2, twice; once 2.1, then 2's line as its "subtext" | 0 of 3 (one half) |
| What is written directly beneath 2? | 2.1, "A mind that walks here …" | 1.21; 1.21 and 1.2; once 2.1 with 2's own line as well | 0 of 3 (one half) |
| What does it say at 3.321? | "GENEROUS. Start a fresh reader …" | 3.31 twice; once a muddle about the copy list | 0 of 3 |
| Where does it say "The walk's reading. A fresh reader is handed"? | 3.34 | "3:4", with the path 3 → 3 → 4 drawn right; "3 → 1 → 4"; "3.3.1" | 0 of 3 (one half) |
| Walk from the opening line down to 3.321 | root, 3, 3.3, 3.32, 3.321 | the whole of 1, line by line; or 1's line, 2.1, 3.1, then 3.321's words called "3.2.1" | 0 of 3 |
| Which of 1 to 9 are not there at the top? | 4, 5, 6, 7, 8 | "8" (1's own places, taken for the top), twice; "4 and 5" | 0 of 3 |
| **In all** | | | **0 of 21** fully right; 3 half right. Of the five reading questions, 0 of 15, 3 half right |

Each reply took 34 to 210 seconds on this CPU.

Two of the seven were the wrong questions (Matthew: "She can't walk a path
any more than you can, without an MCP bsp tool"). The path and the open top
numbers are the shape. In Sundial, bsp works these out, through the walker she
calls and the line part 2 has the app say. They are not hers to trace from a
pasted block. See `trial/json-plain/findings.md`.

## What it shows

- **She can't read this block as JSON.** No reply to any question was fully
  right. Three were half right.
- **She loses the level.** The same keys, 1 to 9 and `"_"`, stand at every
  depth, and she takes the first match she meets reading down. The JSON opens
  with 1, and inside it 1.1 to 1.7. Asked about "2", she gave 1.2. Asked what
  is beneath 2, she gave 1.21. Asked which numbers are missing at the top, she
  counted 1's own places (1.1 to 1.7 and 1.9) and said 8.
- **She never finds the root.** bsp prints it last, after every part, and
  she takes 1's line or 1.1 as the opening line.
- **Deeper addresses fall apart.** 3.321 became 3.31. Three runs gave three
  different paths to 3.34, and one of them (3 → 3 → 4) was drawn right but
  named "3:4".
- **Size and depth are the limit.** In the earlier run, the figure at 1 alone
  (2,344 characters, two levels) as raw JSON was right 8 times in 15. The whole
  block (8,638 characters, four levels) is right 0 times in 21.

## What it doesn't show

- Her on the phone's GPU. This is the CPU.
- Gemma 4 E2B, the app's default model.
- The block with the question after it, rather than before. Only the app's
  order was run.
- More than three runs of each question.

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.JsonLimitsKt \
      --args="<gemma-4-E4B-it.litertlm> trial/json-limits 1,2,3"
