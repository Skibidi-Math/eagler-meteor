# EntityControl

## What it does

Lets you control rideable entities without a saddle, go faster and fly, Meteor's way. This is the
most hook-bound module in the movement family: everything that makes it work lives in the vehicle
packets and the vehicle's move event, which the facade doesn't reach yet. The port ships the
settings with Meteor's names and values and implements the half the packet events already reach -
cancelling the server's incoming vehicle move packets (**Cancel server packets**), which keeps the
server's rubberbanding off your client while you drive, with the same desync risk Meteor documents.

## Meteor source mirrored

`work/meteor-client/src/main/java/meteordevelopment/meteorclient/systems/modules/movement/EntityControl.java`
- the settings surface and the cancel-server-packets behaviour; the rest is settings-only.

## Known gaps and how to test

Saddle spoof, max jump, yaw lock, vehicle speed and vehicle flight need the vehicle hooks (P-15:
the entity move event plus reading and writing `ServerboundMoveVehiclePacket`); until then those
settings do nothing and the module turns on cleanly. **Testing:** enable the module and ride a
horse with Cancel server packets on - the client stops rubberbanding on its own steering (watch for
desync after an invalid move); the other options change nothing yet.
