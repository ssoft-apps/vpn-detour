# Specification

The behaviour below follows the requirements in `docs/requirements/` and the decisions in `docs/adr/`. Each section names what it serves, and a test checks each of its statements as written.

## S1. States

Serves R1, R5, R6. The app is in one of four states:

| State | Meaning |
|---|---|
| Not ready | the permission of ADR-2 is not granted, or no address and port are set |
| Off | ready, not Waiting, and the system-wide proxy is not the set address and port |
| On | ready, and the system-wide proxy is the set address and port |
| Waiting | routing was switched off by S5 because the VPN client did not accept connections |

Off and On are read from the system-wide proxy itself, so a change of it made outside the app shows in the app. After a restart of the device the app returns to the state it had before.

## S2. Switching

Serves R1, R2. Switching on sets the system-wide proxy to the set address and port; switching off clears it. The app makes no VPN connection. Switching turns On or Waiting to Off, and Off to On; it is not possible in the state Not ready.

## S3. The app's screen

Serves R3, R5, ADR-2. The screen shows the state, the address and the port, and a switch. The address is a host name or an IPv4 address; the port is a number from 1 to 65535; a value outside these is refused with a message, and nothing is saved. A changed address or port takes effect at once in the state On. While the permission is not granted, the screen shows the command that grants it from a computer, with the app's package name filled in. On Android 13 and newer the screen asks for the permission to show notifications the first time it is opened.

## S4. The control in the pulled-down panel

Serves R4. The panel carries a control of the app that is active in the states On and Waiting, inactive in Off, and unavailable in Not ready. A tap switches as S2 states, without opening the app and without unlocking the device.

## S5. Watching the VPN client

Serves R5, R6. While the state is On or Waiting, a running service tries to connect to the set address and port every 5 seconds; in Off and Not ready it does not run.

- On: when no attempt has succeeded for 30 seconds, the app switches routing off and the state becomes Waiting.
- Waiting: at the first successful attempt the app switches routing on and the state becomes On.

The service's notification is the status bar icon. In the state On it shows the app's icon with the address and port; in Waiting it shows a different icon with the message that routing is off because the VPN client does not accept connections.

## S6. Texts

Serves R8. Every text is in Russian when the device's language is Russian and in English otherwise; a further language is added as one more translation.

## S7. Build and installation

Serves R7, R9. The app is built as one file for Android 9 and newer, signed with the owner's key, and installs from the device itself. Its code and tests live in `app/`. The Should parts of R9, installation from a store and setup without a computer, are not covered here; ADR-2 leaves the latter to a later decision.
