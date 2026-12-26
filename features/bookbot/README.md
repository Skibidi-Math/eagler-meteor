# Book Bot

Automatically writes in books. Status: FULL.

Mirrors DupersUnited's BookBotModule (its exploit BookBot, not Meteor's screen-driven one).


## What works

- The mod's flow with no screen: toggle the module with a writable book in hand and it sends the book packets itself - a progressive draft write (the pages so far) every `Delay` ticks, then the sign packet with the Title.
- The mod's junk pages: `Chars per Pages` random code points per page, `Pages` of them, its ASCII pool or its wider one with Special Chars.
- PaperMC Mode writes the mod's fixed 100-page pattern (49 pages of a three-byte lead and ASCII, the break page, 50 pages of three-byte text) and hides the counts that don't apply.
- Auto Sign signs when the pages are in ("Finished writing the <title> book."), and the client's own copy turns into the written book, the mod's preview; off, it says "Pages filled, you can sign manually."
- The mod's guards: "Hold a Writable Book!" on start, "Item changed, stopping bookbot!" when the held item stops being one (the port stops the run either way).

## Gaps

- The Title setting takes any length; the mod's caps at 16.
- The mod's start comes from its book screen's done flow; the port's is the module toggle.

## Testing

Hold a book and quill, toggle Book Bot: pages fill in progressively and the book signs. Settings changes (Pages, Chars per Pages, pools) apply on the next run.
