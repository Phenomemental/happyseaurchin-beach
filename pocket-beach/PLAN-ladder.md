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

## The demonstration
A1 to A5 live (a block edited on the phone changes what the app does, with
no release; nothing written without his yes), then B2 and B3 (he points; she
answers from what was walked, and walks further herself), with the ask log
as the evidence.
