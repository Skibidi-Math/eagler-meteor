# No Interact

Blocks interactions with certain types of inputs.

Mirrors Meteor's `NoInteract` (src/main/java/meteordevelopment/meteorclient/systems/modules/player/NoInteract.java).

## What it does

The part the port can do today is the mining side: with `cancel-block-mining` on, block-break
events are cancelled — for every block, or for the comma-separated block ids when the list is
given — so those blocks never start breaking.

## Port status: PARTIAL

Meteor cancels block and entity interaction through the game's own interact events, with hand
filters, list modes, and the friends, babies and nametagged rules. The facade has no interact
event to cancel (only the break event it fires) — the interaction hooks are missing
(docs/meteor/PATCHES.md, P-41 mining control) — so the entity group and the block-interact group
are guarded no-ops until the hook lands.

## Testing

On your own server: enable cancel-block-mining with no list and confirm nothing breaks at all;
fill the list with `minecraft:stone` and confirm stone refuses to break while dirt mines fine.
