# Time Changer

Pins the time of day you see, on your screen only.

Mirrors Meteor's `TimeChanger` (src/main/java/meteordevelopment/meteorclient/systems/modules/render/TimeChanger.java).

## What works

- Every tick the port pins the sky's clock to the chosen hour through the framework's sky
  override — the same mechanism the built-in Weather Changer uses — and gives the world's time
  back when the module turns off. The server sees nothing.

## Known gaps (hooks)

- Meteor cancels the server's time packet and rewrites the level's clock, which also stops every
  client-side system that reads the time (spawn checks, sky color transitions, the debug
  readout). The sky override covers what the player sees — sky, light, celestial bodies — and
  leaves the world's clock and the debug readout untouched, so no packet hook (P-42's shape) is
  spent on it.

## Testing

Enable the module at noon with the hour at 0: the sky should jump to midnight while the world
goes on. Turn it off and check the sky returns to the server's time.
