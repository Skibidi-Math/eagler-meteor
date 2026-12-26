# No Texture Rotations

DupersUnited's NoTextureRotationsModule Status: FULL.

Mirrors DupersUnited's NoTextureRotationsModule.


## What works

- The mod's whole trick: while it's on, every block seeds its model draw with the mod's fixed 67L instead of its position (its `getSeed` mixin), so no texture rotation or plant offset carries its position in it.
- The terrain rebuilds as it turns on and off - the mod's `invalidateCompiledGeometry` - so the change shows around you.

## Gaps

- None known against the mod; the seed and the rebuild both ride the port's own mesher (SeedPolicy) and section path.
