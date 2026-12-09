# The empty replies, looked into (9 December 2026)

Matthew: "Yes" to looking into the empty replies. The first small read
(`trial/walk-bsp-small`) had 3 empty replies in 21. Its "3.321" and "where"
questions were run again here at seeds 2 and 3, the seeds of its empties, with
the same read, window and settings. This time the harness also asked the
engine what she wrote. Every call and reply is in `raw.md`.

| Conversation | First run | This run | Tokens she wrote each round |
|---|---|---|---|
| 3.321, seed 2 | empty | empty | 29, 1 |
| 3.321, seed 3 | empty | empty | 29, 1 |
| where, seed 2 | answered 3.34 | the same text | 35, 68 |
| where, seed 3 | empty | empty | 35, 1 |

- **They replay exactly.** With the app's sampling, a seed decides the reply.
- **She ends her turn.** In each empty round, the engine says she wrote one
  token, which is the end of her turn. Before trimming, the text was 0
  characters, and no other channel held anything. The engine lost nothing: she
  stopped straight after the tool's answer.
- The second version's run (`trial/walk-bsp-small2/findings.md`) had 3 more,
  each the same: one token.

Run with:

    gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.WalkBspKt \
      --args="<gemma-4-E4B-it.litertlm> trial/walk-bsp-small-empty 2,3 small deepest,where"
