# AntiHunger

Reduces hunger consumption.

Mirrors Meteor's `AntiHunger` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AntiHunger.java).

## What it does

Meteor spoofs the movement packets' ground flag so sprint-jumping looks like flying to the
server's hunger logic. In 26.x the ground flag travels in its own move-player status packet, so
the port cancels that packet instead: while you stand on ground with no fall distance and aren't
in water or lava, the "on ground" status is withheld; the tick you land, one status is let
through so the server still registers the landing and fall damage.

## Port status: PARTIAL

The status-packet cancel is a best-effort match on the packet's type name
(`ServerboundMovePlayerPacket$StatusOnly`, 26.3's ground-only kind); the full spoof Meteor does needs the move-status spoof
hook (docs/meteor/PATCHES.md, P-09). The sprint-spoof part cancels the start-sprinting command
packet, but the port's packet event carries only the type name, not its action field — the
`sprint` setting stands by for the packet-field hook (P-42) and says so when enabled.

## Testing

On your own server: sprint-jump with the module on and watch the hunger bar drain noticeably
slower than with the module off. Confirm fall damage still applies when you jump off a cliff,
and that swimming and lava don't desync (statuses pass through there).
