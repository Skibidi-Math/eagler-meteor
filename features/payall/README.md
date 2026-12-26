# Pay All

Scans the online players and pays each of them. Status: FULL.

Mirrors aurickk's Pay Everyone (pay.everyone.mod PayManager: TabScan, the pay queue, the amounts) and DupersUnited's PayAll (wtf.dupers.dupersunited PayAllManager: the command template, the queue messages, the double send).

## What works

- **The TabScan.** One command-completion request per interval on `/<pay-command> <prefix>` for every one-character prefix (blank, a-z, 0-9, `_`, `.`), sent by the port's suggestion fabrication, the answers matched by request id so the player's own tab completes never touch the queue. A reply of 1000 names is a truncated page: the prefix subdivides one letter deeper, to depth 3, exactly Pay Everyone's cap heuristic. Requests hanging past five seconds are dropped so the scan always finishes. `.scan` runs it alone; `.payall <amount>` runs it first when nothing has been scanned yet and resumes the payment when it's done (Pay Everyone's auto-scan chaining).
- **The pay queue.** What the scan found, minus yourself (the player standing exactly where you are), shuffled, one payment per delay through the mod's Command template (`/pay <p> <a>` as it ships: `<p>` the player, `<a>` the amount, whatever shape it writes) - "Added N players to the pay all queue." when it fills, then "Sent <name> <amount>." per payment, the mod's lines. `Double send` queues the same player again one delay later; `Auto divide` splits the amount by the queue's size before paying (on as the mod ships it), Pay Everyone's math, floor 1.
- **The amounts.** A number with a k, m, b or t tail (decimals allowed), or a `min-max` range paying each player a random value between the two, with Pay Everyone's exact validation messages: `Invalid range! Use: min-max`, `Invalid range format!`, `Invalid range! max >= min >= 1`, `Amount must be >= 1`, `Invalid amount!`, `No players to pay`, `Player not available`.
- **Names.** The scan's answers are cleaned of color codes and validated by Pay Everyone's rules: the selector words (`*`, `**`, `***`, `all`, `everyone`, `@a`, `@p`, `@r`, `@s`) never pass, Geyser names (a leading dot) are 4-17 characters, everything else 3-16, all `letter/digit/underscore`.
- **The feedback.** `Starting PayAll process...` (`.payall <amount>` or `.payall start`), `Added N players to the pay all queue.`, `Sent <name> <amount>.` per payment, `Payall stopped.` / `Stopped PayAll process.`, `Payall is already running.`, `Starting scan (39 prefixes, 50ms interval, subdivision: enabled, max depth 3)`, `Scan complete - found N players | C caps, S subdivisions`, `Scan cancelled`. The queue empties quietly at the end, the mod's way. Leaving the world force-resets everything, Pay Everyone's failsafe.
- **The plugin probe.** `.plugins` scans `ver ` through the same request path and reports the names the server offers, Pay Everyone's/DupersUnited's active detection without the command-tree half.

## Gaps

- Pay Everyone reads no chat: failed payments are invisible, and stale scanned names are paid blindly. Both mods behave the same; the port keeps that shape.
- The scan's file export/import (a native file dialog on desktop) has no counterpart in the browser client.
- The passive command-tree capture (UI Utils' and DupersUnited's first plugin source) needs the commands-packet hook, not taken yet: `.plugins` reports only what the probe's suggestions carry.
- The auto-confirm container click (servers whose pay opens a confirmation GUI) waits on a screen hook.

## Testing

`.scan` on a small server: the log counts to the online player count and `Scan complete` names them. `.payall 5k` after a scan: `Added N players to the pay all queue.`, then `Sent <name> 5000.` lines, one per delay. `.payall start` pays the Amount setting; `.payall stop` stops. `.payall abc` says `Invalid amount!`; `.payall 500-100` says `Invalid range! max >= min >= 1`.
