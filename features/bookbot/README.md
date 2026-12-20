# Book Bot

Writes pages into a book and signs it for you. Status: PARTIAL (needs the container/screen hook, P-27).

Mirrors Meteor's `BookBot` (src/main/java/meteordevelopment/meteorclient/systems/modules/misc/BookBot.java).

## What works

- Detects a book screen (`self().openScreen()`), reports once what it would do (page count from the text setting split on `|`, the delay, whether it would sign), and resets when the screen closes. Nothing throws.

## Gaps

- The substance: Meteor drives `BookEditScreen` directly (fills pages, optional line shuffle, the sign button). The port can see which screen is open but can't write into it; the book screen's text areas and buttons need the container/screen hook (P-27). The page text is a text setting (profile config until text rows render).

## Testing

Open a book and quill with the module on: a one-time notice appears with the page count it would write. After P-27, the same action should fill the pages from the setting and sign if asked.
