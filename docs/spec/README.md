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

Off and On are read from the system-wide proxy itself, so a change of it made outside the app shows in the app. After a restart of the device the app returns to the state it had before, unless S5 switches routing off.

## S2. Switching

Serves R1, R2. Switching on sets the system-wide proxy to the set address and port; switching off clears it. The app makes no VPN connection. Switching turns On or Waiting to Off, and Off to On; it is not possible in the state Not ready.

## S3. The app's screen

Serves R3, R4, R5, ADR-2, ADR-3. The screen shows the state, the address and the port, the routing switch, below it the panel setting of S4, and below that the status bar setting. The address is a host name or an IPv4 address; the port is a number from 1 to 65535; a value outside these is refused with a message, and nothing is saved. A changed address or port takes effect at once in the state On. While the permission is not granted, the screen shows the command that grants it from a computer, with the app's package name filled in. On Android 13 and newer the screen asks for the permission to show notifications the first time it is opened. The status bar setting is a switch that is on while the notification of S5 can show; switching it opens the system settings of that notification. Android keeps that setting across a restart of the device and an update of the app, and after installation the setting is on, on Android 13 and newer once the permission to show notifications is granted.

## S4. The control in the pulled-down panel

Serves R4, ADR-2, ADR-5. The panel setting is a switch on the app's screen (S3). After installation the setting is off and the control is disabled. The setting keeps its state across a restart of the device and an update of the app.

While the setting is on and the control is enabled, the control is active in the states On and Waiting, inactive in Off, and unavailable in Not ready, and a tap switches as S2 states, without opening the app and without unlocking the device. While the setting is off and no adding runs, the control is disabled, and when the app's process starts with the setting off it disables the control. A tap on the control while the setting is off does not change routing. While the control is disabled, a tap on it, where the panel still draws it, does not reach the app and does not change routing, and how it looks is up to the panel.

Switching the setting on runs the adding that the table below states for the Android version running:

| Android | Adding |
|---|---|
| 13 and newer | The app enables the control and asks the system to add it; the switch shows on until the request ends, and when the setting is switched on it is stored as on only when the request ends. When the request ends with the control added or already in the panel, the setting is on. When it ends otherwise, the app disables the control and the setting is off. |
| 9 to 12L, with the grant of ADR-2 | The app enables the control and writes it at the end of the panel's tile list unless the list already holds it; where the list holds no value, it first writes the default tiles the system offers. When the list already holds the control or the write succeeds, the setting is on. When the default tiles cannot be read or the write fails, the app writes nothing more, disables the control, and the setting is off. |
| 9 to 12L, without the grant | The setting is on, the control stays disabled, and the adding waits. While the setting is on and the adding waits, the app runs the adding this table states for the Android version then running; it does so each time the screen is shown while the grant is present or Android 13 or newer is running, when the app's process starts on Android 9 to 12L with the grant present, and also within 5 seconds of the grant arriving while the screen is shown. |

When an adding ends with the setting off, below the setting the screen shows the message that the control was not added to the panel, until the setting is next switched or the screen is next shown. While the adding waits, below the setting the screen shows the message that the control is added to the panel once the permission of ADR-2 is granted and this screen is shown.

Switching the setting off runs the withdrawing that the table below states for the Android version running:

| Android | Withdrawing |
|---|---|
| 9 to 13, with the grant | The app takes the control out of the panel's tile list, then disables it, whether or not the write succeeds. |
| 9 to 13, without the grant | The app disables the control. |
| 14 and newer | The app disables the control. |

After the user switches the setting off, on every device and whether or not the grant is present, the app shows a dialog with one button, OK. The dialog tells the user to take the control out in the panel editor if it is still in the pulled-down panel. It shows nothing else about withdrawing.

When the user takes the control out in the panel editor while the setting is on, the setting stays on, whatever the system reports to the app. Switching the setting off and on again runs the adding of the table above again.

Each time the app's screen is shown, the app shows a dialog offering to add its control to the panel, with the buttons Add and Not now, until the dialog has been answered once. Where S3 asks for the permission to show notifications, the dialog follows the end of that request. Add switches the setting on as above. Not now, Back and a tap outside the dialog leave the setting off. Each of the four answers the dialog, and it is not shown again.

## S5. Watching the VPN client

Serves R5, R6, ADR-3. While the state is On or Waiting, a running service tries to connect to the set address and port every 5 seconds; in Off and Not ready it does not run, and the status bar shows nothing of the app.

- On: when no attempt has succeeded for 30 seconds, the app switches routing off and the state becomes Waiting.
- Waiting: at the first successful attempt the app switches routing on and the state becomes On.
- On or Waiting: when Android refuses to start the service or to keep it running, the app switches routing off, the state becomes Off, and until routing is next switched on the screen shows that the watching did not start and routing can be switched on again.

The service has a notification. In the state On it shows the app's icon with the address and port; in Waiting it shows a different icon with the message that routing is off because the VPN client does not accept connections. When the user dismisses the notification, the app shows it again. While the user has turned off this notification or the app's notifications, on Android 13 and newer also while the permission to show them is not granted, the service runs and the status bar shows nothing of it.

## S6. Texts

Serves R8. Every text is in Russian when the device's language is Russian and in English otherwise; a further language is added as one more translation.

## S7. Build and installation

Serves R7, R9. The app is built as one file for Android 9 and newer, signed with the owner's key, and installs from the device itself. Its code and tests live in `app/`. The Should parts of R9, installation from a store and setup without a computer, are not covered here; ADR-2 leaves the latter to a later decision.
