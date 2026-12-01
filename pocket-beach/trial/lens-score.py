"""
Scores the part 6 lens test (FINDINGS-rings-lenses.md, 3): each saved reply
(replies-p6.json, replies-recovery-capital.json, written by Lens14.kt) read
for the places she named, by name, address, or a line beneath a place,
leaving out any she named only to say no.

    python3 -I trial/lens-score.py <the trial's out dir>
"""
import json, re, sys
out = sys.argv[1]
NOT = re.compile(r"\b(do(es)? not|doesn't|don't|not (plainly )?(touched|mentioned|present|addressed|relevant|in it)|no (mention|reference|direct|entry)|isn't|is not|none)\b", re.I)
LENSES = {
  "p6": ["Facts", "Outcomes", "Fictions", "Decision", "Purpose", "Feelings"],
  "recovery-capital": ["Staying well with drink and drugs", "My mind", "My body", "Being part of my community", "People around me",
                       "Things that matter to me", "A safe place to live", "Keeping myself safe", "Coping day to day", "My recovery journey"],
}
ADDR = {"p6": [str(i) for i in range(1, 7)], "recovery-capital": ["01","02","03","04","05","06","07","08","09","11"]}
DAYS = ["2026-10-22","2026-10-23","2026-10-25","2026-10-26","2026-10-29","2026-10-30","2026-11-03","2026-11-04","2026-11-15"]
RUNS = ["likeliest", "seed 0", "seed 2"]
def norm(s): return re.sub(r"[\s_.\-/]+", " ", s.lower())
START = re.compile(r"^[\s>*#\-]*(?:place\s*\d+\s*:\s*)?(?:\d+\.\s+(?=\*|[A-Za-z]))?[\s*]*(\d+(?:\.\d+)?)?")
def item_head(lens, line):
    """(place index or None, beneath?, is_item?) for a line that may open an item."""
    names = LENSES[lens]
    stripped = re.sub(r"^[\s>*#\-]*(place\s*\d+\s*:\s*)?(\d+\.\s+)?[\s*]*", "", line, flags=re.I)
    m = re.match(r"(\d+(?:\.\d+)?)\b", stripped)
    tok = m.group(1) if m else None
    first = norm(line)[:120]
    for i, n in enumerate(names):
        if norm(n) in first:
            beneath = bool(tok and ("." in tok or len(tok) == 3))
            return i, beneath, True
    if tok:
        base = tok.split(".")[0]
        if lens == "p6" and base in ADDR[lens]: return ADDR[lens].index(base), ("." in tok), True
        if lens != "p6":
            if base in ADDR[lens]: return ADDR[lens].index(base), ("." in tok), True
            if len(base) == 3 and base[:2] in ADDR[lens]: return ADDR[lens].index(base[:2]), True, True
        return None, False, True
    if re.match(r"^[\s>*#\-]*\d+\.\s+\*\*", line): return None, False, True  # a numbered item naming no place of the lens
    return None, False, False
def score(lens, reply):
    items = []
    for raw in reply.splitlines():
        line = raw.strip()
        if not line or line.startswith("(It is") or line.lower().startswith("here "): continue
        if re.match(r"^\*?\s*(address|why|reason)\b", line.strip("* _"), re.I) and items:
            items[-1][3] += " " + line; continue
        place, beneath, is_item = item_head(lens, line)
        if is_item: items.append([place, beneath, line, line])
        elif items: items[-1][3] += " " + line
    placed, below, invented, said_no = set(), 0, 0, set()
    for place, beneath, head, text in items:
        if place is None: invented += 1; continue
        if NOT.search(text): said_no.add(place); continue
        if beneath: below += 1
        placed.add(place)
    return sorted(placed), below, invented, sorted(said_no - placed)
res = {}
for lens in LENSES:
    rep = json.load(open(f"{out}/replies-{lens}.json"))
    res[lens] = {(d, r): score(lens, rep[f"{d} {r}"]) for d in DAYS for r in RUNS}
for lens, names in LENSES.items():
    print(f"\n== {lens}")
    tot = [0]*len(names)
    for d in DAYS:
        cells = []
        for r in RUNS:
            p, b, inv, n = res[lens][(d, r)]
            if r == "likeliest":
                for i in p: tot[i] += 1
            cells.append(f"{r}: [{' '.join(ADDR[lens][i] for i in p)}]" + (f" b{b}" if b else "") + (f" x{inv}" if inv else ""))
        print(d, " | ".join(cells))
    print("likeliest totals:", "; ".join(f"{ADDR[lens][i]} {names[i]} {t}" for i, t in enumerate(tot)))
    sizes = [len(res[lens][(d, r)][0]) for d in DAYS for r in RUNS]
    print("places per placing: mean", round(sum(sizes)/len(sizes), 1), "; likeliest mean", round(sum(len(res[lens][(d,'likeliest')][0]) for d in DAYS)/9, 1))
    print("days all three runs agree:", sum(1 for d in DAYS if res[lens][(d,"likeliest")][0] == res[lens][(d,"seed 0")][0] == res[lens][(d,"seed 2")][0]), "of 9")
    print("placings pointing at a line beneath a place:", sum(1 for k in res[lens] if res[lens][k][1] > 0), "of 27;",
          "placings naming things not of the lens:", sum(1 for k in res[lens] if res[lens][k][2] > 0), "of 27")
json.dump({l: {f"{d} {r}": v for (d, r), v in m.items()} for l, m in res.items()}, open(f"{out}/scored.json", "w"))
