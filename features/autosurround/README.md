# Surround

Surrounds you in blast-resistant blocks to blunt crystal damage.

Mirrors Meteor's `Surround` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/Surround.java).

## Port status

Works: fills the four side cells of your feet block (plus the cells above them with double-height) with the obsidian family from the hotbar, clicked against a solid neighbour with server-side rotations at high priority, honoring delay, blocks-per-tick, only-on-ground, toggle-on-Y-change and toggle-on-complete; protect attacks nearby end crystals that threaten an unfilled cell.
Gaps: Meteor's block list is a fixed obsidian family (no list settings), centering is not ported (needs the packet-place hook, P-26), the render and module-toggle groups are dropped, block safety classes use hardness instead of explosion resistance (P-29), and protect ranks damage without armor (P-25).

## Testing

Join a server, enable Surround, and jump next to a hole: obsidian should appear around your feet. Drop an anvil chain or place a crystal next to you to check protect.
