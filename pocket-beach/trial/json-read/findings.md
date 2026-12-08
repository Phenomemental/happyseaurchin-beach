# Can she read a small block as JSON? (8 December 2026)

Matthew: "LLM's read json. Correct? So can we run a test to see if Gemma can
read a small json block? … She should be able to read json. Right?"

Every reply is in `raw.md`, word for word, with exactly what she was handed.
This page is the hand count. The rule's first pass in `raw.md` was wrong in
places: it missed some JSON marks played back, and it passed one wrong answer
to question 3.

## What was run

- **Her:** Gemma 4 E4B, the same file Sundial downloads (3,659,530,240 bytes,
  SHA-256 `0b2a8980…`, the app's pinned values), on LiteRT-LM 0.18.1. This
  machine's CPU, because there is no phone GPU here. Thinking off, the app's
  sampling (temperature 1.0, top-k 64, top-p 0.95), longest reply 1,024 tokens.
- **The block:** the figure at teaching:Phenomemental 1, 16 lines,
  2,344 characters as bsp() prints it. That is under bsp's 6,000, so bsp would
  hand it whole.
- **Three forms of the same block:**
  - **A:** raw JSON, exactly as bsp() prints a whole block.
  - **B:** the outline: every line whole, with its number.
  - **C:** A, with the teaching's own line on how to read it in front:
    "each "_" is the meaning at that level, and the numbered places go
    deeper" (teaching 3.321).
- **Six questions,** each asked as the first message in a fresh
  conversation, with no walker offered. Three seeds each.
- **Seeds:** seed 0 and seed 1 gave word-for-word the same reply in all 18
  cells, so each cell is two different samples (seeds 0/1 and 2), not three.

## Hand count

| Question (right answer) | A: raw JSON | B: numbered lines | C: JSON with the key |
|---|---|---|---|
| 1. What does it say at 3? (3's line) | 3 of 3, but all three label the lines with the JSON's own `1:` and `_:` and give 3.1 first | 3 of 3, and names 3.1 as beneath | 3 of 3, one with `1:` and `_:` |
| 2. What is written beneath 7? (7.1) | **0 of 3**: gives 7's own line | 3 of 3 | 2 of 3 |
| 4. Where does it say looseness lets a form come into being? (4.1) | 2 of 3; the third says "point 4" | 3 of 3 | **0 of 3**: two say "the fourth level of nesting", one says "level 4, position 1" and plays the JSON back |
| 5. What is its opening line? (the root) | **0 of 3**: gives 1's line or 1.1's | 3 of 3 | 3 of 3 |
| 6. What does it say at 1.1? (1.1) | 3 of 3; one also calls 1's line a "sub-note" of 1.1 | 3 of 3 | 3 of 3 |
| **Right, of 15** | **8** | **15** | **11** |

**Question 3** ("Which of the numbers 1 to 9 have nothing written at the top
level?", right answer 8) is left out of the count. No form got it right:
A said "none", B said "3 and 6" or "1 to 7", C said "6 and 9" or "9". Two of B's
replies noted "8: is not present" and still answered otherwise. My wording,
"nothing written at the top level", is ambiguous, so this question tests the
wording, not the form. It needs asking again in plain words (for example,
"Which numbers from 1 to 9 are not there?").

## What it shows

- **She can read JSON, but not reliably enough.** Where the number leads
  straight down to one line (at 3, at 1.1), she finds it in every form.
- **In raw JSON she mistakes which line belongs to which level.** In a
  block, a place's own line is its `"_"` and the line beneath it is its
  `"1"`. Asked what is beneath 7, she gave 7's own line every time. Asked
  for the opening line, she never found it.
- **bsp's JSON prints the opening line last,** after every part, and she
  took a line near the top instead.
- **She plays the JSON's own marks back:** `_:` and `1:` as labels in her
  answers. This is what the 22 November rule was made for.
- **The one-line key helps where the question is about levels:** the
  opening line (0 to 3 of 3) and beneath 7 (0 to 2 of 3). But she then read
  "4" as "the fourth level of nesting", and the "where" question fell from
  2 of 3 to 0.
- **With numbered lines she got every answerable question right,** and
  quicker: 7 to 22 seconds against 10 to 22 for raw JSON.

So for this model on a small block, the form decides. JSON is readable, but
numbered lines, every line whole with its number, are what she reads
correctly.

## What it doesn't show

- Her on the phone's GPU. A Gemma 4 E2B test on a Mali GPU reported numbers
  corrupted in JSON; this run is the CPU.
- Gemma 4 E2B, the app's default model.
- A larger block, or one handed among the person's words in a longer conversation.
- More than two independent samples per cell.

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.JsonReadKt \
      --args="<gemma-4-E4B-it.litertlm> trial/json-read 3"
