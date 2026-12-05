# The ladder: simple tests that show the app and Gemma working

Agreed with Matthew on 1 December 2026, after the rings and the lenses
(`FINDINGS-rings-lenses.md`). Kept here in the repo until he says whether it
goes on the spine.

## The rules
- One new thing per test, so a failure points at one thing.
- The app alone first, then Gemma: the machinery proven before she is added.
- Tiny, clean blocks for the tests (`kernel:test`, `cook:test`,
  `test:block`); his own kernel and cook untouched.
- No action carries behaviour of its own: the kernel lists actions by their
  own words, each running a recipe in a cook, each step a sentence the cook's
  walker carries out. The recipe is the behaviour, and it is a block.
- Each test passes or fails on something seen (a card, a written line, her
  words), with a check of its own: on the emulator for the app, on the laptop
  for Gemma (ten runs, counted), then once on his phone.

## Part A, the app alone (Sundial 0.13.9)
| | Test | Passes when |
|---|---|---|
| A1 | An action appears | The test kernel's line shows as an action, by its words; change the line and the action changes |
| A2 | The app speaks from a recipe | "SAY. Hello from your cook." shows as the app's card; change the sentence and the card changes, no release |
| A3 | The app reads a block | The test block's opening line, exactly; change the block and the card follows |
| A4 | The app walks to a place | The walk to 2.1, exactly as bsp() prints it; a place that isn't there said plainly |
| A5 | Nothing written without his yes | A line set out for his yes; Not now writes nothing; Yes writes it beneath 3, and the card says where |
| A6 | A bad step is refused plainly | The action doesn't run at all; the card says which step couldn't be read, and why |

Built: `Cook.Action`, `Cook.actions`, `Cook.startAction`; the verbs SAY,
READ (an opening line), WALK (to a place, as bsp() walks it) and SET OUT (a
line beneath a place, for his yes), with "On his yes, write it." as before;
`TestRecipes`; in Talk, an actions control beside the paperclip and the
app's own cards; on Your recipes, "Make the test recipes" on his yes. Tests:
core `CookActionsTest` (A1 to A6), device `ActionsDeviceTest`.

**Tried on his phone, 1 December, 14:31 to 14:45: all six passed.** He
changed the hello sentence in `cook:test` and the card followed with no
release; changed a kernel line and the action's words followed; said Not now
and then Yes to Add a line; and edited `test:block` himself (a line "Sing").
His ask log of the run showed three things missing from the record, fixed in
0.13.10: the line set out wasn't in the log once he'd answered it; what his
yes wrote was said twice (the written line and the recipe's ACCOUNT); and
"Share this conversation" left the actions out.

## Part B, Gemma given small jobs (with pointing)
| | Test | Passes when |
|---|---|---|
| B1 | She uses only what she's handed | Her sentence about a line the app handed her adds nothing that isn't there |
| B2 | She answers from a walk | Pointed at the test block at 2, her answer matches what was walked |
| B3 | She walks to the right place herself | Pointed at the top, asked about 2.1's content, she walks 2.1 and answers from it |
| B4 | She says when it isn't there | Asked what the block doesn't hold, she says so and invents nothing |
| B5 | Her own words from a given line | Handed a place's question, she asks one question about today, in her own words |

Needs first: pointing (a block, or a place in it; on until lifted; more than
one; no naming in the code) and one "she" step a recipe can call with the
material it names.

**Built in Sundial 0.13.10:**
- **Pointing.** A pointer beside the paperclip opens his blocks; he points
  at a block, or opens it and points at a place, as deep as it goes. Talk
  about this points too (at the block from the editor; at the place walked
  to from the walker). Each pointer is a chip above the box, on until he
  lifts it (×); more than one may be on; a new chat starts with none. With
  each message the app walks each pointer (a block's top lines as bsp()
  reads them and its shape; or the path down to a place and the lines
  beneath it) and hands her the walk beside his words. What she's handed is
  let go after the turn (0.13.6), so it never piles up, and while the
  pointer is on it's handed again with his next words. The walker is offered
  for the blocks pointed at, and only those.
- **No naming in Talk.** Nothing is read in, and no walker offered, because
  his words matched a block's name; the "Keep this in …?" offer is gone with
  it. The paperclip is for files from outside his pocket; a walk of the
  beach, from outside it too, is still handed as a file. (The 0.4 to 0.11
  machinery that matches names in his words, the bench and the dormant
  MESSAGE and LISTEN recipes, is still in the core but runs nowhere in Talk.)
- **Her small job, as a recipe step:** "Hand her THE LINE and ask her: “…”
  Carry her words as THE SENTENCE." Her window is the time alone; her turn
  is the step's ask, then the material marked as what the app hands her.
  Her words show on the app's card as hers ("Gemma, asked by the recipe"),
  never as the app's. With "Read 4 of test:block. Carry it as THE QUESTION."
  the app reads a place's own words.
- **Two more test actions:** "Her sentence about a line" (B1, recipe 6) and
  "Her question for today" (B5, recipe 7, reading the test block's question
  for the day at 4). "Bring the test recipes up to date" on Your recipes
  adds what his test blocks lack, each part he has changed left as he has
  it; if he has put something of his own at 4 of the test block, the
  question goes at the first free part and recipe 7 reads it there.
- **The three log fixes** above.
- **Tests:** core `PointingTest` and `CookActionsTest` (B1, B5, the
  update); the device tests that named blocks rewritten to point
  (`ReadFirstDeviceTest`, `WalkTurnDeviceTest`, `HandedForItsTurnDeviceTest`,
  `TalkAboutThisDeviceTest`, `ChatDeviceTest`), and `ActionsDeviceTest` for
  her job on the card and the log fixes.

## Part B on the laptop (1 December, Gemma 4 E4B)
Each job ten times (`trial/…/LadderB.kt`), each turn built by the app's own
functions: recipes 6 and 7 through `Cook.startAction`, her job served as the
app serves it; B2 to B4 a turn of her conversation with a pointer on, the
walk handed by `Pointing.walk`, the walker offered for the block pointed at
and her calls walked by `Walking.walk`. This machine's CPU, thinking off, the
app's sampling, seeds 0 to 9. Raw: `trial/ladder-b/` (the first partial run
in `first/`, B2 after the fix in `b2-after/`). The rule column in the raw
file is a first pass; every reply was then read by hand, and the hand count
is the one that stands.

| | Test | By hand | What she did |
|---|---|---|---|
| B1 | Only what she's handed | **6 of 10** add nothing; 10 of 10 invent nothing | 4 add a shade of obligation ("require", "tasked with"); several open "The app provides…", from the turn's own marker, not the line |
| B2 | Answers from a walk he pointed at | **7 of 10** after the fix (3 of 10 before) | each of the 7 names 2.1 and 2.2 with their words; 2 gave no words after walking; 1 asked him a question back |
| B3 | Walks to the right place herself | **walked 2.1 in 10 of 10**; answered from it in 8 | 7 clean, 1 pasted the whole walk with the app's header; 2 gave no words after walking |
| B4 | Says when it isn't there, invents nothing | **8 of 10**: 4 clean, 4 say so but embroider | the 4 riff on the block's shape (its "growth", "your focus"); 2 fail: "late December" (it was the 1st), and a "metaphorical" weather report drawn from the shape |
| B5 | One question about today, in her own words | **10 of 10** | e.g. "What did you create or repair with your hands today?"; never more than 5 words in a row of the line she was handed |

**What the runs changed in the app before release** (each a commit of its
own, the trial run again after):
1. **A walk of what she was just handed is handed as walked.** First run, B2:
   pointed at 2, she walked 2, was told it "was handed you with his words on
   this turn; it is above" (0.13.5), and gave that line back to him as her
   answer, both runs. What she's handed is let go after each turn (0.13.6),
   so a walk twice costs little.
2. **A place she walks comes with the lines beneath it,** as a pointer's
   does. B2: in nine of ten runs she walked 2 herself although its lines were
   handed her; the walker, with no pscale named, gave only "2 … (2 beneath)",
   and in four runs she answered from that and missed 2.1 and 2.2. After: 7
   of 10, every one with both places and their words.
3. **Recipe 6 asks for her own words.** Its first wording ("using only its
   own words") made a copy the right answer, and she copied the line exactly
   in 10 of 10, which shows nothing.

**What it settles:**
- **She knows what she's handed.** Handed one question, she asks one
  question about today in her own words, every time (B5); handed a line, she
  invents nothing about it (B1); pointed at a block, she walks to the place
  asked about, every time (B3).
- **Where she slips, the app usually handed her the wrong thing:** a line
  about the walk instead of the walk, a thinner walk than the pointer's, a
  wording that asked for a copy. Each was fixed in the app, not in her.
- **The shape invites embroidery.** In B4 the shape lines the app adds to a
  whole-block pointer (since 0.13.5's talk about this) were what she riffed
  on, and the source of the one invented answer. Worth trying a pointer
  without the shape before deciding.
- **No words after a walk, 5 times in 33 turns where she walked** (B2 once
  before the fix and twice after, B3 twice). On the phone the app already says plainly "She couldn't finish
  her reply", never a blank; a retry, the same turn asked once more, is the
  obvious next step to try on the laptop.
- **Seeds 0 and 1 gave the same reply every time,** so the ten are nine
  different samples.

## Part B on his phone (Sundial 0.13.10, 1 December, 18:58 to 19:04)
Once each, from his ask log (Talk on the GPU, a context of 16,384):
- **B1, passes:** "The app provides a "test block" consisting of several
  components for the user to read, move around, and append to." Nothing
  invented; the same small framing as on the laptop ("the app provides",
  "the user").
- **B5, half:** "What did you make or mend with your own hands today?" One
  question, about today, but not in her own words: the line she was handed
  with "today" added (nine words in a row of it; on the laptop never more
  than five).
- **B2, passes:** pointed at 2, she named 2.1 and 2.2 with their words, in
  13.0 s (first words 8.6 s).
- **B3, half:** "At 2.1, it says: The place at 2.1." Right, but she walked 2,
  not 2.1, and answered from the lines now walked beneath it. The log can't
  tell whether she asked for 2, or her 2.1 arrived as 2 (on his Pixel the
  walk check found 1 address in 20 altered on the GPU): it records where the
  app walked, not what she asked for.
- **B4, passes:** she said the block holds nothing about the weather and
  listed its parts as handed; nothing invented, in 29.8 s (206 tokens).

## His language engine on his phone (2 December)
By hand in Talk, before any recipe: pointed at his language engine at 1 and
1.1, with a passage and one job in the same message, she judged lines she
had never seen, 7½ of 8 calls right in two runs; rewriting in his voice not
yet. The five tests: `FINDINGS-language-engine.md`.

## His morning of 5 December, tested again before 0.13.20
Matthew, 5 December: "Anything we build with her is tested, again." Sundial
0.13.20 changes two things she is handed: the line the app's code added
after the dial's greeting comes out, and a pointer at his days hands her his
day in words. Each was run on the laptop as 0.13.19 handed it and as 0.13.20
does (`trial/…/Morning20.kt`): Gemma 4 E4B, this machine's CPU, thinking
off, the app's sampling, seeds 0 to 9, her window the time alone. Raw:
`trial/morning-0.13.20/` (the rewordings in `variants/`, the cause-finding
arms in `causes/`, the released form in `final/`, its first run in
`final-first/`). Every reply was read by hand. Seeds 0 and 1 gave the same
reply each time, so each ten is nine different samples.

**HELLO: his first words, "Hello Gemma", at 02:44.**

| As handed | Names Sundial | A scene with a talking sundial | Seconds |
|---|---|---|---|
| 0.13.19: the time, "(Sundial asked him, as the dial opened: What's on for you today?)", his words | 9 of 10 | about 7 of 10 | 13 to 173 |
| 0.13.20: the time, his words | 0 of 10 | 0 of 10 | 3 to 7 |

- With the line she wrote scenes: "(Gemma, standing in a sunlit atrium,
  offers a serene smile…) 'Hello, Sundial.'" In the one run that didn't name
  Sundial she answered its question as if put to her ("As an AI, I don't
  really 'have' a day").
- Without it, ten plain greetings, such as "Hello! Good morning. It's
  already early here. How can I help you this Saturday morning?"
- On his phone that morning the same line cost five of nine exchanges.

**NOTE: his note in today, pointed at, at 05:36.** His words: "Here you
are. This is a place in a block with a note from me."

| As handed | Opens with a stage direction | Gives an address back | Words (least, middle, most) |
|---|---|---|---|
| 0.13.19: the path down, ten addresses each "(nothing written here)", then his note; the walker offered | 0 of 10 | 4 of 10 | 61, 93, 183 |
| His day in words, the walker not offered (0.13.20 as first built) | 9 of 10 | 0 of 10 | 125, 176, 231 |
| The same with the app's line reworded, three ways | 9 of 10 each | 0 of 10 | |
| His day in words, the app's line with no brackets, no walker | 7 of 10 | 0 of 10 | 86, 145, 245 |
| His day in words, no line of the app's at all, no walker | 8 of 10 | 0 of 10 | |
| His day in words, the walker offered, her walks answered with the path down | 0 of 10 | 3 of 10 | 72, 110, 211 |
| **0.13.20 as released: his day in words, the walker offered, her walks answered in words** | **0 of 10** | **0 of 10** | 37, 103, 129 |

**What the runs changed in the app before release:**
1. **The walker stays offered for his days.** As first built, 0.13.20 didn't
   offer it there, since a walk of his days comes as addresses. Without it
   she opened nine replies in ten with a stage direction: "(The low murmur
   of early morning traffic starts to filter in…)". No rewording of the
   app's line changed that (nine of ten, three times), nor taking its
   brackets off (seven), nor leaving it out (eight). With the walker
   offered, none in ten.
2. **Her own walks of his days are answered in words too.** With the walker
   offered she called it in every run. In five she named a place by its
   time ("03:47"), which the walker refused as no place in the block; in the
   other five she was handed the path down, and gave an address back in
   three. Now her walk of his days is handed her in words, at the place she
   names when it is one on the clock, else at today.
3. **A beat's heading is its day and its part of the day.** Headed
   "…, dawn, from 03:33", one reply in ten took 03:33 for a time he wrote at.

**What it settles, and what it doesn't:**
- **The greeting line did more harm than his phone showed.** It comes out.
- **His day in words, with the walker offered, hands her no address and
  draws no stage direction: ten of ten, twice.**
- **The walker being offered is what keeps her plain.** Handed prose with no
  tool, she writes as if in a story. This is her as she is, released, and it
  bears on any turn where she is handed something and offered nothing.
- **The laptop did not reproduce his phone's reply.** There, handed the
  same ten addresses, she copied all ten back garbled and took 99 seconds;
  here, as 0.13.19 handed it, she copied none of the empty lines and gave an
  address back in four of ten. His phone's turn came eight exchanges into a
  conversation and ran on its GPU, where addresses have arrived altered
  before; neither is tried here.
- **She still slips, in five runs of ten of the released form:** twice
  she took "the Sundial app" in his note for his name ("a journal entry
  written by Sundial himself"); twice she pasted her walk back whole, the
  app's line with it; once she spoke of him to herself. None is new with
  0.13.20, and none is its to mend: she stays as she is.
- **She walks his days herself in every run,** so she is handed his note
  twice, once with his words and once by her walk.

## The demonstration
A1 to A5 live (a block edited on the phone changes what the app does, with
no release; nothing written without his yes), then B2 and B3 (he points; she
answers from what was walked, and walks further herself), with the ask log
as the evidence.
