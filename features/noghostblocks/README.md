# No Ghost Blocks

Keeps the client's world honest after your own actions. Status: PARTIAL (break side works; place side needs the place-block hook, P-48).

Mirrors Meteor's `NoGhostBlocks` (src/main/java/meteordevelopment/meteorclient/systems/modules/world/NoGhostBlocks.java).

## What works

- Break side: cancels the client-side removal in `Events.BLOCK_BREAK`, so a rejected break never leaves a phantom block; with report-stale on, a block the client still shows a tick later is reported.

## Gaps

- Place side: there is no place-block event in the port yet (P-48; Meteor's `PlaceBlockEvent` from its `ClientPlayerInteractionManagerMixin`), so optimistic placements can still leave ghosts. The placing toggle reports its dormancy once per enable.

## Testing

Enable the module and try to break bedrock in survival: no ghost bedrock should flash where the server refused. With report-stale on, a stuck ghost is called out in a message.
