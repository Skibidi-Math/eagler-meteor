# Anti Bed

Stops bed bombing by filling your own cells with string.

Mirrors Meteor's `AntiBed` (src/main/java/meteordevelopment/meteorclient/systems/modules/combat/AntiBed.java).

## Port status

Works: fills the cells you pick (top/middle/bottom toggles) with string from the hotbar while you sit in a blast-resistant hole; a stringed cell cannot hold a bed; rotates onto every placement.
Gaps: breaking a bed that already appeared above your head needs the block-attack packet hook (P-27) and is guarded off; the hole check approximates blast resistance from hardness (P-29); no render.

## Testing

Stand in an obsidian hole and enable Anti Bed with string: string should fill the cells around your hitbox, and bed placements on you should fail on the server.
