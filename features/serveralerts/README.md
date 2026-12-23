# Server Alerts

DupersUnited's ServerAlertsModule (its hall of shame) Status: FULL.

Mirrors DupersUnited's ServerAlertsModule (its hall of shame).


## What works

- On join, the server's host is looked up in DupersUnited's hall of shame (a bundled copy of the list, fetched at port time): a flagged host warns in red, naming the exploits it's flagged for.
- The match is the mod's rule: the host itself, or a subdomain of either side.
- `.serveralerts [host]` checks any host from chat.
- On as the mod ships, until a profile says otherwise.

## Gaps

- The mod fetches the list live with a ten-minute cache; the port reads the bundled copy, refreshed with the client's updates, until a fetch path grows on the platform.
- The mod's warning screen before connecting (Connect Anyway) is a warning on join here - the port's connect flow isn't hookable yet.
