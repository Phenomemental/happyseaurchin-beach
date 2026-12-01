# The rings and the lenses: the code read against the plan, and the test

The plan is spine:pocket-beach 1.111178719999891, THE RINGS AND THE LENSES,
and its nine parts (1 December 2026, 01:00 to 01:52), read with bsp at the
beach. The code read is main at `a2062ac` (0.13.7 merged; 0.13.6 the latest
release when the plan was written, 0.13.7's release under way while this was
read). Nothing here is written to the beach.

## 1. The code against parts 1 to 5

### Part 1, what the code holds now: it holds, word for word

- **Days beyond nine are kept, uncapped.** `Keep.days` returns every day in
  his now up to today; nothing caps the count.
- **One spiral, nine to a turn.** `DialMath.dayAt(n)` puts day *n* at
  −90 + 40(*n* − 1) degrees, 182 + 0.3(*n* − 1) out (`SPIRAL_IN`,
  `SPIRAL_STEP`), so a turn moves out 2.7 units and the 81st day lies at 206;
  `MarkTest.theSpiralOfDays` pins it. `DialMath.dotOf` draws every ninth an
  open circle, the latest nine full, earlier days fine and faint (radius 2,
  opacity 0.35). The turns lie almost on one another.
- **P6 is written into the code.** `Mark.POOLS` (six places: name, colour,
  phrase, P6 address, question) and `Mark.P6` (their order round the heart),
  placed 60 degrees apart at `POOL_RING` 128 by `DialMath.poolsAt`. Used in
  `Dial.kt`, `Today.kt` and `SundialScreens.kt` (app), and `Cook.kt`,
  `HerReply.kt` and `Waiting.kt` (core), as the plan says; also in `Mark.kt`
  itself, where a day's places are read from its last line by their P6
  phrases (`Mark.placesIn`).

### Part 2, the rings: it fits, and is built (section 2)

All of it sits in two places: `DialMath` (core, where the geometry is tested)
and `Dial.kt` (the drawing).

- *Each completed nine opens a clear ring outside the last.* The spiral's
  step per turn can widen without touching anything else that reads it: only
  `dayAt`, `spiralPoints` and `dotOf` know the spiral.
- *The current nine in full ink on the outermost, earlier rings softer the
  further back.* `dotOf` decides each dot from the day and the count; it can
  decide by ring instead of by the latest nine. Read here as: the current
  ring is the nine being kept now, from the day after the last completed
  nine. A ring stays current through its ninth day and until a tenth opens
  the next. That differs from today at the fold: on day 10 today, days 2 to
  10 are full; with the rings, day 10 alone is full on its new ring, and days
  1 to 9 a step softer.
- *The ninth's open circle kept as the fold.* `dotOf` already gives every
  ninth day its open circle; it stays, on every ring, softened with its ring.
- *The view eases back as rings are added, so the heart stays at the centre
  and the outer ring stays on the screen.* The dial is drawn in a 430-unit
  square with the heart's centre at its middle; a zoom about that centre,
  worked out from the outer ring's radius, keeps both. One thing the plan
  doesn't say: a tap on a pool at Hold is hit-tested in the dial's own units,
  so it must follow the same zoom, or a tap would miss its pool once the
  view eases back.
- *Unchanged: the heart, the light and shadow, the moments' ring, the pools
  at Hold, Your days.* None of them reads the spiral. They are drawn inside
  the same view, so as the view eases back they keep their shape and grow
  smaller with the whole dial.
- *The dial was ported from mark.js; the port may part from it, said in the
  code where it does.* Said at `DialMath.dayAt`, `dotOf` and `viewOf`, and in
  `Dial.kt`.

### Parts 3 to 5, the lenses: what fits, and where the plan doesn't fit the code

Not built, as asked. This reading is for the lenses' own release.

**What fits:**

- **A lens block's contents are what `Mark.Pool` already holds** (name,
  phrase, question, colour), and its order round the heart is what `Mark.P6`
  holds. So P6 can be written out as a lens block word for word (part 4), and
  read back to give `Mark.POOLS` and `Mark.P6` as they are now.
- **More or fewer places than six fit the geometry.** `poolsAt` places them
  60 degrees apart; 360 ÷ *n* places any number. `DialLabels.place` is
  already written for any list of pools.
- **Up to nine places at one level, a tenth nesting, fits pscale.** The
  flower's law is shaped that way already: its first nine wrapped into its
  opening when it grew past nine, its tenth at its 1. bsp writes those
  addresses `01` to `09` and `11` (its floor is 2).
- **Every day already kept stays P6's (part 4).** A day's places are its
  last line's P6 phrases, which still read as P6 under any lens.
- **A lens in his folder fits.** It is a block like any other, stored where
  his blocks are.

**Where it doesn't fit:**

1. **"Named from his cook as recipes are (1.111178719954)."** Recipes per
   project, named by an entry in his cook, are in the plan but not in the
   code. What the code has is his kernel naming which cook procedure each
   moment runs (`Cook.kernel`, the five events). A lens can be named that
   way (a kernel or cook entry naming the lens block), but there is no
   recipe naming to copy. This needs deciding before the lenses are built.
2. **"Keep today … read[s] their places from the lens worn."** The ring
   Keep today places a day in is written in his cook, at 6.2.11 to 6.2.16, as
   six phrases. It is not read from code, so the lens can't simply replace
   `Mark.POOLS` there. Cook 6.2 has to name the lens worn instead of listing
   a ring: a new sentence in the shipped cook, brought into his cook place by
   place, as each cook change is.
3. **"Her questions read their places from the lens worn."** Since 0.12,
   none of her turns carries the places. The message recipe that asked from
   an untouched place is no longer walked, and the greeting (cook 6.3) asks
   about the day, not a place. The places' own questions are shown by the
   app, on Today at Hold for a pool with nothing in it, not asked by her.
   There is no path today for her questions to read places from. This needs
   deciding: the greeting is the one place it could go without a standing
   line on every turn, which 0.13.7 showed takes over a conversation.
4. **"A day kept under another lens records which lens it was kept in."**
   The day's line records its places as P6 phrases, and nothing records a
   lens. It fits pscale to record it at the day's own node, beside the
   instant (3) and who kept it (4) that `Keep` already writes there. But
   `Mark.placesIn`, `HerReply` and `Waiting` count places as P6's six (their
   "all six" checks) and would read each lens's places by its own phrases.

**Part 5, a combination:** it fits once 3 and 4 do. The rings take the first
lens's colours from where `Mark.POOLS[...].hue` is read now; Hold showing
each worn lens's pools in turn is a loop over lenses round `drawPools`.

**Stopping there:** 1 to 4 above are decisions for the lenses' release, not
code to write now, and the lenses are not built in this release.

## 2. The rings, built: Sundial 0.13.8 (40)

Released from main at `17b97fe` (PR #296), release run 370:
https://github.com/Phenomemental/happyseaurchin-beach/releases/tag/sundial-v0.13.8

- **Each completed nine opens a clear ring outside the last,** at 182, then
  16 further out for each nine (`DialMath.RING_STEP`). A day's angle is
  mark.js's own, −90 + 40(*n* − 1) degrees, so each ring's nine stand where
  the first nine stood. The 81st day lies on the ninth ring at 310.
- **The line** runs along each ring between its days. Between a ring's ninth
  day and the next ring's first, it folds out to the next ring.
- **The current ring in full ink,** lit by each day's hour as before. Each
  ring further back is softer and finer: opacity 0.75, 0.6 and 0.45, down to
  0.25; radius 4, then 3, then 2.5. Every ninth keeps its open circle,
  softened with its ring.
- **The view eases back** about the heart's centre: 205 ÷ (the outer ring
  plus 8), capped at 1. It is unchanged for the first nine, 0.995 when a
  tenth day opens the second ring, and 0.64 at nine rings, easing over
  1.2 seconds.
- **A tap on a pool at Hold** is tested in the dial's own units with the
  same zoom (`DialMath.dialPoint`, `screenPoint`).
- **Tests:**
  - core `MarkTest.theSpiralOfDays`, rewritten for the rings: each ring 16
    outside the last, the fold, the dots by ring, the view inside the
    square, and a pool's drawn centre coming back to itself at any zoom;
  - device `RingsDeviceTest`: 81 days on nine rings, and at Hold a small
    pool picked where it is drawn, where a tap at its old place would miss
    it.

  359 core tests, the app's 21 and all 113 device tests passed on the PR and
  again in the release run. `BringAcrossDeviceTest` was made steadier too:
  0.13.7's first release run had failed on it, with one tick, tapped as the
  list settled after a search, not taking.

## 3. The test at part 6: the same kept days through two lenses

### 3a. What was run

- **The days.** Nine of his kept days, read with the app's own `Keep.days`
  from his two nows as pscale blocks: his now on the beach (22 to 30
  October) and Sundial's own now (3, 4 and 15 November). Each was handed
  her as his now holds it, at its address on the clock, with its places
  line taken off. Four of the nine had been kept with P6 places, by
  Sundial's own placing at the time; those four are a reference.
- **The lenses**, each a pscale block handed her as the app reads a block in:
  - **p6**, P6 written out as a lens block from `Mark.POOLS` and `Mark.P6`
    word for word (part 4). Its six places sit at 1 to 6 in their order
    round the heart, each with its name and phrase, its question at 1 and
    its colour at 2.
  - **recovery-capital**, `sundial-tests/recovery-capital.json` exactly as
    it stands. Its nine petals are wrapped into its opening (bsp writes
    them `01` to `09`), the tenth is at `11`, and how the flower is kept is
    at `21` to `24`.
- **The ask** is cook 6.2's own line made for any lens: name every place
  the day's words plainly touch, one or more, never ranked; a place counts
  only where his words are plainly in it. The lens's places were named by
  their addresses, as the app knows them from the lens's shape, and she
  gave a few words of why for each.
- **The runs.** Once at the likeliest word, the Write job's 8,192, as Keep
  today runs. Twice more at her Talk settings (temperature 1.0, seeds 0 and
  2) to see how firm each placing is. Gemma 4 E4B on this machine's CPU,
  thinking off, 20 to 65 seconds a placing; P6 read 490 to 770 tokens, the
  flower 1,110 to 1,400. Nothing was written to the beach.
- **Before this run.** A first run handed her P6 as Sundial ships it in its
  procedures, with its questions beneath each portal. She named the
  question lines (1.12, 2.21 …) as places, eleven of them on the first day.
  Part 6's run names the places' addresses for her.
- **Scoring.** Her replies came in many shapes: numbered lists, headings, an
  address alone, a line beneath a place, every place listed with "not
  touched" beside some. Each reply was scored by the places she named,
  leaving out any she named only to say no, and checked by hand against her
  words. The trial is `trial/src/main/kotlin/.../trial/Lens14.kt`; the scoring is
  `trial/lens-score.py`.

### 3b. What she did

**Through P6, nearly every place, every day.**
- At the likeliest word she placed 5.4 of the 6 places on an average day:
  Facts, Outcomes, Purpose and Feelings on all nine days, Fictions on
  seven, Decision on six.
- Her reasons are sometimes plain: "my sense of purpose has weakened" for
  Purpose; "ankles are sore" for Feelings. Often they are stretched. For
  the day before the water park, "Today you're heading to the water park"
  is "the chosen action for the day" (Decision), and a hope for "a sunny
  and fun day" is Purpose. That day had been kept with what you felt alone.
- Against the four days kept with places at the time:
  - kept with 1 place: she named 6;
  - kept with 6: she named 6;
  - kept with 5: she named 6;
  - kept with 6: she named 4.

**Through the flower's law, the same, and its rules not kept.**
- At the likeliest word she placed 5.9 of the 10 petals on an average day.
- Its own rules say:
  - kept days help only My mind, Coping day to day and My recovery journey,
    and only with his yes (its 23);
  - four petals are "filled only by what I choose to tell it, never by what
    I do".

  At the likeliest word she placed petals the law says kept days don't
  feed 31 times across the nine days, nine of them on the four told-only
  petals: "Your body feels ok" went to My body. She never left a petal out
  because of its rule. Only once, at seed 0 on 15 November, did she weigh
  one ("which are actions, not self-told") and leave My body out; in the
  same reply she placed A safe place to live and Keeping myself safe.
- Where she gave a reason, it was often the rule itself read back: "02 My
  mind: grows from learning I'm interested in or book, and from my kept
  days, only with my yes." The rules read to her as descriptions, not as
  rules.

**What lies beneath a place is taken for a place.**
- Through P6, 5 of the 27 placings pointed at a question or a colour line
  (1.1, 1.2) instead of, or as well as, the place.
- Through the flower, 6 of 27 pointed at a petal's sources (`02.2 now`,
  `04.2 passport`). On 30 October, at the likeliest word, she named only
  sources and no petal.

**Not firm away from the likeliest word.**
- All three runs agreed on 3 of the 9 days through P6, and on none through
  the flower.
- At temperature 1.0 she twice listed things from the day itself as the
  places of block p6: a hotel room, a bed, ankles, family; the Commons,
  the beach, Tenerife, David.

### 3c. What it settles

**She doesn't read sensibly through either lens, as the plan's mechanism
hands them to her.** P6 comes back nearly full every day, so nothing stays
quiet. The rings and pools would show a full ring, and nothing could lean
towards a quiet place, which is what a lens is for. The flower comes back
the same, with its law not kept and its structure misread.

By part 6's own rule, neither "build" (both read sensibly) nor "write what
a good lens block needs" (one does) applies cleanly, because neither does.
So **the lenses shouldn't be built on this mechanism yet.** What she did
points to what a lens, and the step that places a day in it, needs. It is
written here before anyone writes their own:

1. **Only the places in front of her.** Anything beneath a place is taken
   for one: P6's questions and colours, the flower's sources, and in the
   shipped P6 block, its questions. The app should hand her each place's
   own line, the lens's disc at the level of its places, and keep the
   questions, colours, sources and rules for itself.
2. **A place's line says what a day in it looks like, and what doesn't
   count.**
   - "Decision: a choice" let a plan for the day be a decision.
   - "Purpose: what matters" let a hope be a purpose.
   - The flower's lines are rules about what feeds a petal, not
     descriptions of a day, and she gave the rules back as reasons.
   - A lens block's place lines are written for reading a day by.
3. **A lens's rules are the app's to keep, not hers.** The flower's law was
   ignored every time it applied. A rule such as "kept days help only these
   three" has to be structure the app reads, so that a kept day is only
   ever offered the places the lens lets it touch.
4. **The ask is part of the lens.** "Every place … one or more, never
   ranked" brought nearly all of them back, every time. A narrower ask (the
   one to three places a day is most in, or yes or no for each) is the next
   thing to try. It is a change to cook 6.2, his recipe, so it is his to
   make.
5. **Placing stays at the likeliest word.** At her Talk settings the same
   day read differently each run, and once named the day's own objects as
   places. Keep today places on the Write job's likeliest word, as now.

**The next test, before the lens release:** the same nine days, through the
same two lenses, with 1 to 4 applied (the places alone, lines that describe
a day, the flower's rule kept by the app, a narrower ask). It counts how
many places she names, how many stay quiet across the nine, and whether she
keeps to what each lens allows. The rings needed no test (part 6) and are
built.
