# Better Chat

Cleans up and rewrites chat on your client. Status: FULL-ish (fancy chat and rich lines are render-layer gaps).

Mirrors Meteor's `BetterChat` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/BetterChat.java).

## What works

- Anti-spam: duplicates inside the depth window (a bounded ring of recent received messages) are cancelled; timestamps prepend the client's clock to received messages; prefix and suffix wrap your outgoing messages; annoy case (aNnOyInG) rewrites them; coords protection cancels your own messages that look like they carry coordinates (three numbers) with a warning. All through `Events.CHAT_RECEIVE`/`CHAT_SEND` with `ChatEvent.setMessage`/`cancel`.

## Gaps

- Fancy chat (small-caps glyphs), player heads and hover/click events need the chat renderer, not just a string swap; the longer-chat width is render-layer (P-32). Anti-spam hides duplicates rather than appending counters. Prefix/suffix are text settings (profile config until text rows render).

## Testing

Enable annoy and send "hello" - the server sees "hElLo". Send a message with three numbers with coords protection on: it is refused with a warning. Have a friend repeat a line twice within the depth window: the second copy never appears.
