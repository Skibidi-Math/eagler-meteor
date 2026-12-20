# AutoTool

Automatically switches to the most effective tool.

Mirrors Meteor's `AutoTool` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/AutoTool.java).

## What it does

While you mine, the port reads the block under the break and picks the hotbar slot whose tool
family fits it (pickaxe, shovel, axe, hoe or shears, mapped by the block id's words), scored by
material, the efficiency enchantment and the anti-break durability floor, then selects it. With
`switch-back` the old slot comes back a few ticks after the last break. Breaking with a tool
under the anti-break percentage is cancelled while `anti-break` is on.

## Port status: PARTIAL

The family pick, scoring, switching and the anti-break cancel work through `Events.BLOCK_BREAK`
and the slot views. Gaps: the port can't ask the game how fast an item mines a block (item data,
docs/meteor/PATCHES.md, P-28), so the fit is a block-family and material heuristic — close but
not Meteor's exact destroy-speed scoring; and the switch fires from the block-break event rather
than Meteor's start-breaking hook (docs/meteor/PATCHES.md, P-41 mining control), so the first
ticks of a break may run on the old tool.

## Testing

On your own server: mine stone with a sword selected — the pickaxe takes over; dig dirt — the
shovel does. Set switch-back on and stop mining: the sword returns. Set anti-break to 90% and
hold a nearly broken pickaxe: the break is refused.
