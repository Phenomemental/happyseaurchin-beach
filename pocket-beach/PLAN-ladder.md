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

## The demonstration
A1 to A5 live (a block edited on the phone changes what the app does, with
no release; nothing written without his yes), then B2 and B3 (he points; she
answers from what was walked, and walks further herself), with the ask log
as the evidence.
