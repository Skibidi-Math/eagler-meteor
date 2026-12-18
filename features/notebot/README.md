# Notebot

Plays songs through note blocks. Status: PARTIAL (needs the block-entity note read, P-27's data arm).

Mirrors Meteor's `Notebot` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/Notebot.java).

## What works

- Counts the note blocks in range each tick and reports once what it sees, with the profile's polyphony and press-delay settings in the message. Nothing throws.

## Gaps

- The play: Meteor reads the note blocks' pitch and instrument from the block entities, loads a song file, and presses the right blocks at the right ticks by sending the interact packets. The port can see block ids but not a note block's pitch or instrument (block-entity fields beyond the type name are opaque), so it can't map a song onto the blocks; pressing blind would play noise. Song-file loading (chooseFile) returns with the note read.

## Testing

Build a row of note blocks, enable the module: a one-time notice names how many it found. After the hook lands, the same scene should load a song and press the blocks in time.
