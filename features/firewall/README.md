# Firewall

The packets you send under rules: allow, drop, delay, log. Status: FULL.

Mirrors UI Utils' MCFW (com.mrbreaknfix.ui_utils Mcfw) and, in its GUI-side cousins, DupersUnited's packet-pause machinery.

## What works

- Rules live in a setting: comma-separated `name=action` pairs keyed by MCFW's own packet names - the simple name without its `Serverbound`/`Clientbound` lead and `Packet` tail, nested kinds after a dot, lowercased: `chat=log, containerclick=delay, moveplayer.pos=log, all=drop`. `all` is the wildcard; family matching is the Packet Canceller's job, this module names kinds.
- Precedence is MCFW's: the packet's own rule wins over the wildcard, and `allow` is a rule like any other, so `all=drop, chat=allow` passes chat and drops the rest. What no rule names passes untouched.
- `drop` cancels the send; `delay` cancels it into a queue that `.firewall release` sends again in order (silently - the packets were already heard once); `log` prints MCFW's chat line, `[MCFW] Logged: <name>`, with the name the simple class name without its `C2SPacket` tail and nested kinds shown after a dot.
- The `.firewall` command drives it: `on`/`off` is the module toggle, `add <packet> <action>`, `remove <packet>`, `list`, `reset`, `release` (sends and reports `Released <n> delayed packets.`), `clear` (drops and reports `Cleared <n> delayed packets from the queue.`).

## Gaps

- MCFW's rule persistence is its own config file; the port keeps the rules in the profile config like every other setting.
- MCFW also filters received packets with the same rule table; the port's firewall is send-only (the Canceller covers the received side).

## Testing

Set `ServerboundChatPacket=log` and type in chat: each send prints `[MCFW] Logged: Chat`. Set `ServerboundContainerClickPacket=delay` and click a container slot: the click never arrives; `.firewall release` sends it and reports one released. Set `all=drop` and watch every outbound packet stall until you add `allow` rules or turn the module off.
