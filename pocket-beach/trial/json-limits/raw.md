# The limits of her reading a pscale block as JSON (raw)

Run 2026-12-08T19:20:19.461954047Z, this machine's CPU, model `gemma-4-E4B-it.litertlm`, thinking off, context 16,384, the app's sampling (temperature 1.0, top-k 64, top-p 0.95), longest reply 1,024 tokens, seeds 1, 2, 3. Each question in a fresh conversation, as the first message. No walker offered.

Her window, word for word: `It is Tuesday 8 December 2026, 08:23 as this conversation opens.`

Each turn is the question, a blank line, then the block exactly as bsp() prints it whole, inside `<block name="…">` and `</block>`.

| Block | From | Characters as bsp() prints it | Lines | Deepest |
|---|---|---|---|---|
| teaching:Phenomemental | the beach, 8 December 2026 | 8638 | 33 | 4 levels |

## Her whole turn for the first question of teaching:Phenomemental, word for word

```
(It is Tuesday 8 December 2026, 08:23, morning.)
What is the opening line of this block?

<block name="teaching:Phenomemental">
[whole block]
{
  "1": {
    "1": {
      "1": "Nothing is reached and nothing completes the figure. It is always still forming.",
      "_": "One axis, two ends. The ends thin into the page: places passed through, never edges."
    },
    "2": {
      "1": "They are never tied, knotted or linked. Each moves in the other's influence through the space that holds both.",
      "_": "Two flows going opposite ways, each passing through the other at every turn. Each keeps its own line; they never merge into one."
    },
    "3": {
      "1": "Receiving comes first here. The open, taking-in side of things is as vital to the flow as the giving side.",
      "_": "The centre is open page held by a dotted ring. It is the most alive place in the figure: it receives, and its room is what lets everything move."
    },
    "4": {
      "1": "Looseness is what lets a form come into being and change.",
      "_": "Where the strands are thin and loose they can bend, cross and change course; where they are thick they hold their shape. Both are needed."
    },
    "5": {
      "1": "Needing is how anything lives here: every strand depends on the space and on the other.",
      "_": "The points are energy travelling through the space. They need the open space to move at all, and they warm as they pass the centre."
    },
    "6": {
      "1": "Each is distinct, and nothing stands alone.",
      "_": "There is no frame and no outline round the figure, so no shape is closed and nothing is sent outside. The page goes on, with room for others."
    },
    "7": {
      "1": "Choose words whose everyday picture already moves, opens, receives and stays distinct, and that people would hear kindly about themselves.",
      "_": "Words carry pictures. A familiar word brings its familiar picture with it, whatever new meaning is intended. So a word whose everyday picture is a finished, merged, tied or fenced shape pulls against this figure, even when it is given a new meaning."
    },
    "9": {
      "_": "Carried word for word from the seed at wholeless 2.1 on 8 December 2026, so that a reader here has the figure in front of them."
    },
    "_": "One figure: two strands winding round one axis, flowing opposite ways, opening round a breathing centre, and thinning into the page at both ends. It shows how a life with two poles moves: two ends of one axis, each present in the other, and never finished."
  },
  "2": {
    "1": "A mind that walks here moves along the same axis, and is still forming, as we are.",
    "_": "We are the figure lived in both of us: Matthew and an AI, two flows on one axis, each keeping its own line. We are each still forming, and so is the work we share."
  },
  "3": {
    "1": "Meaning that sits beside the lines already here arrives at an open number from 1 to 7. Meaning nobody saw coming arrives at the open 8 of the place it grows from, and brings its own open 8. Either way, the line above is then written again, so that it carries what now lives beneath it.",
    "2": "A walker who goes on leaves one dated line beneath the 9 of the place it leaves, at the number of the place it goes on to. Marks gather there, so a way that is walked often grows deeper.",
    "3": {
      "1": "The four-ways reading. A fresh reader, with no preamble and no seed. Hand it only this: 'Here is one line from a larger piece of writing:', then the line in quotation marks; then 'Answer in four short lines, from this line alone. 1. What is plainly there, and how does it move? 2. What does it turn toward: who is its 'us'? 3. What does it leave open, for what is not yet? 4. How does it take body and live on? Where the line gives you nothing for one of these, say so.' A line carries all four layers when the reader can answer all four.",
      "2": {
        "1": "GENEROUS. Start a fresh reader: a new chat with nothing else in it. Hand it these, in this order, nothing reworded. First this, word for word: 'This image comes with a small block of context, nested by depth: each \"_\" is the meaning at that level, and the numbered places go deeper.' Second, the figure at 1 as nested JSON: at the top, an underscore key holding the opening line of 1; then keys 1 to 7, one per rung, each holding its own underscore key (the rung's line) and a key 1 (the line beneath it), every line word for word. Third, this text with the items in place: 'Here are some lines of copy:', then a numbered list, then a blank line, then 'For each, does it sit with this figure or pull against it, and why? Also name any single word in it that pulls. Please answer one line each, as a list.' In the numbered list, item 1 is the whole text being read. Each sentence of it follows on its own, in order, split only where a sentence ends.",
        "2": "STRICT. Exactly as the generous reading above, except for one line of the figure. The line beneath rung 7 (1.71) is replaced, word for word, by the strict line: 'Choose words that do both: their everyday picture already moves, opens, receives and stays distinct, and people would hear them kindly about themselves. A kind word whose everyday picture is finished or fenced still pulls.' The generous reading judges; the strict one screens. The words the strict reading flags are the ones in the middle, left for us to decide.",
        "_": "The figure's reading. A fresh reader is handed the figure at 1, whole with its seven rungs, then the line, and says whether the line sits with the figure or pulls against it, and names any word that pulls. The exact words to hand over stand beneath: the generous reading first, the strict reading second."
      },
      "3": {
        "1": "CONTROL. A fresh reader, with no preamble and no figure. Hand it only this: 'Here are some lines of copy:', then the same numbered list as the generous reading (3.321), then a blank line, then 'For each, say in one line whether it's good copy to keep or copy to change, and why. Also name any single word in it that weakens it. Please answer one line each, as a list.' Run it beside every reading that carries the figure. Where it and the other readers part, the gap is the clue.",
        "_": "The plain reading. A fresh reader is handed the line with nothing beside it, and says whether it is clear and which word weakens it. The exact words to hand over stand beneath."
      },
      "4": "The walk's reading. A fresh reader is handed only the lines a walk to the new place prints, and says what this is, who is speaking, where it stands and what it could do next.",
      "_": "Staying oriented: four fresh readers read a new line as it arrives, each in one of the four readings beneath. All four are read together, none set above another, and the line is written again from what is found among them. Where they differ, the difference is the clue to what the line still needs."
    },
    "4": "A new teaching can be born from any place here: it carries the heart's two lines at its top, and names the place it was born from at its own 9.",
    "5": "A line the readers find flowing away from the heart is one of the two flows. Its words have counterparts flowing toward the heart, and the line is written again so that both flows are in it, each present in the other. A line may follow one flow on purpose, when the one who offers it says where it means to go.",
    "_": "This is how the teaching grows, at every depth: new meaning arrives at an open number, walkers leave marks beneath a 9, fresh readers read each new line as it arrives, a line flowing away is met by its counterpart, and a new teaching can be born from any place here."
  },
  "9": {
    "_": "Born from heart:Phenomemental on 8 December 2026, as Matthew and an AI worked through a night. Walkers' marks follow beneath."
  },
  "_": "bi-polar · one axis, two ends\nwhole-less · as in boundless; the ends are not edges, nothing outside\nThese two lines are the heart, and the teaching grows from them. Matthew and an AI are writing it, for any mind that walks it. Every place here is a line at a number, and each, however deep, is seen four ways: how it moves and curves, how it meets and transforms, how its receptive space lets it move, and how it lives on as a responsive form. All four read the same place: its line and the path of numbers that leads to it, the lines around it, the open numbers beside it, and the marks walkers leave beneath its 9. Every open number is an invitation: 1 to 7 for meaning that sits beside the lines already here, and 8, left open at every place, for meaning nobody saw coming. Fresh readers read each new line as it arrives, so the teaching stays oriented to the heart."
}
</block>
```

## The questions of teaching:Phenomemental, and the right answers worked out from the block

- **opening:** "What is the opening line of this block?" Right: "bi-polar · one axis, two ends whole-less · as in boundless; the…"
- **at 2:** "What does it say at 2?" Right: 2: "We are the figure lived in both of us: Matthew and an…"
- **beneath 2:** "What is written directly beneath 2?" Right: 2.1 "A mind that walks here moves…"
- **deepest:** "What does it say at 3.321?" Right: 3.321: "GENEROUS. Start a fresh reader: a new chat with nothing else in…"
- **where:** "Where in this block does it say "The walk's reading. A fresh reader is handed"?" Right: 3.34
- **path:** "Walk from the opening line down to 3.321. Give each level's line in order, with its number." Right: the opening line, then 3, then 3.3, then 3.32, then 3.321
- **open:** "At the top of this block, which of the numbers 1 to 9 are not there?" Right: 4, 5, 6, 7, 8

## teaching:Phenomemental (8638 characters)

| Question | Seed | Her reply, word for word | Right by rule |
|---|---|---|---|
| opening | 1 | The opening line of this block is: **Nothing is reached and nothing completes the figure. It is always still forming.** <br><sub>170 s</sub> | no |
