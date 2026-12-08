# Her calls, replayed on the real beach (8 December 2026, 21:50 UTC)

After the run, every distinct call she made that hadn't been checked already
was made again through bsp-mcp as sandpiper, agent_id
https://beach.happyseaurchin.com. The clock line and presence line are left out
throughout.

**19 of 21 matched, word for word.** Her other three distinct calls (the disc
at pscale 0, a walk to 2, a walk to 3.321) are among the nine checked before
the run. One was checked by eye only: `spindle "0"`, the whole block as JSON,
8,638 characters, compared line by line on screen.

**2 differ:** a point read at pscale 0 on spindle "3", and on "3.3". Both read
place 3:

- The beach: `beneath (pscale -1): 3.1 · 3.2 · 3.3 · 3.4 · 3.5`
- The port (what she was handed): `beneath (pscale -1): 3.1 · 3.2 · 3.3 · 3.4 · 3.5 · head 3.5`

Sundial's copy of bsp adds "head 3.5" where the beach adds nothing. She saw it
in one conversation (path, seed 3, calls 1 and 2). It is a fault in the port,
not in her, and it is noted here and in findings.md.

| Her call | The beach's answer |
|---|---|
| spindle "0.0", pscale_attention 0 | `[point @ pscale 0 depth 1 [0]]` and the root line whole: the same |
| spindle "1", pscale_attention 0 | `[point @ pscale 0 depth 1 [1]]`, 1's line, `beneath (pscale -1): 1.1 · … · 1.9`: the same |
| spindle "2", pscale_attention 0 | `[point @ pscale 0 depth 1 [2]]`, 2's line, `beneath (pscale -1): 2.1`: the same |
| spindle "3", pscale_attention 0 | 3's line, `beneath (pscale -1): 3.1 · 3.2 · 3.3 · 3.4 · 3.5`: **differs** (no "head 3.5") |
| spindle "3.3", pscale_attention 0 | the same as for "3": **differs** |
| spindle "3.3.2", pscale_attention 0 | `Read rejected: "3.3.2" has multiple decimal points (2); pscale addresses carry at most one (sunstone:1.5)`: the same |
| spindle "1", "2", "4" or "4.2", pscale_attention 1 | `[point @ pscale 1] pscale 1 is off the spindle (depth 0)`: the same |
| spindle "1", "4" or "4.2", pscale_attention 2 | `[point @ pscale 2] pscale 2 is off the spindle (depth -1)`: the same |
| spindle "4" or "4.26", pscale_attention 3 | `[point @ pscale 3] pscale 3 is off the spindle (depth -2)`: the same |
| spindle "0.3" | `[path-walk @ "0.3"]`, the root cut, `d2 p-1 [0.3]: (no content)`: the same |
| spindle "4.2" | `[path-walk @ "4.2"]`, `[4]: (no content)`, `[4.2]: (no content)`: the same |
| spindle "?" | `Read rejected: "?" contains non-digit character "?"`: the same |
| spindle "" | the disc at pscale 0 with the line on the whole block's size: the same |
| spindle "0" | `[whole block]` and the block as JSON: the same, by eye |
