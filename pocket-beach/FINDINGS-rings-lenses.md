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
