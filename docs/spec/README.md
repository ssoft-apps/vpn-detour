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

Off and On are read from the system-wide proxy itself, so a change of it made outside the app shows in the app. A proxy that only the current network sets is not the system-wide proxy. After a restart of the device the app returns to the state it had before, unless S5 switches routing off.

## S2. Switching

Serves R1, R2, R10, ADR-1. Switching on sets the system-wide proxy to the set address and port; switching off clears it. Once Android has applied the proxy, the app erases it from the device's settings; the proxy stays in effect until the device restarts, also when the app is removed. When the app's process starts after a restart, the app sets the proxy again if routing was on before it. When the process starts and the settings still hold the set address and port, the app erases them in the same way. The app makes no VPN connection. Switching turns On or Waiting to Off, and Off to On; it is not possible in the state Not ready.

## S3. The app's screen

Serves R3, R4, R5, R9, ADR-2, ADR-3, ADR-6. The screen shows the state, the address and the port, the routing switch, below it the panel setting of S4, and below that the status bar setting. The address is a host name or an IPv4 address; the port is a number from 1 to 65535; a value outside these is refused with a message, and nothing is saved. While no address and port are saved, the address field is filled in with `127.0.0.1`, the address of the device itself, and the screen says that this address suits a VPN client running on the device and that the port is that of the HTTP proxy in the settings of the VPN client. A changed address or port takes effect at once in the state On. While the permission is not granted, the screen shows the command that grants it from a computer, with the app's package name filled in, and says that the command needs USB debugging on the device and `adb` on the computer. Above the command stands the button of S8 on Android 11 and newer, and on Android 9 and 10 the message that setup without a computer needs Android 11 or newer. On Android 13 and newer the screen asks for the permission to show notifications the first time it is opened. The status bar setting is a switch that is on while the notification of S5 can show; switching it opens the system settings of that notification. Android keeps that setting across a restart of the device and an update of the app, and after installation the setting is on, on Android 13 and newer once the permission to show notifications is granted.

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

Serves R5, R6, ADR-3. While the state is On or Waiting, a running service tries to connect to the set address and port every 5 seconds; in Off and Not ready it does not run, and the status bar shows nothing of it.

- On: when no attempt has succeeded for 30 seconds, the app switches routing off and the state becomes Waiting.
- Waiting: at the first successful attempt the app switches routing on and the state becomes On.
- On or Waiting: when Android refuses to start the service or to keep it running, the app switches routing off, the state becomes Off, and until routing is next switched on the screen shows that the watching did not start and routing can be switched on again.

The service has a notification. In the state On it shows the app's icon with the address and port; in Waiting it shows a different icon with the message that routing is off because the VPN client does not accept connections. When the user dismisses the notification, the app shows it again. While the user has turned off this notification or the app's notifications, on Android 13 and newer also while the permission to show them is not granted, the service runs and the status bar shows nothing of it.

## S6. Texts

Serves R8. The app has its texts in Russian and English. Every text is in the device's language, or in English when the app has no texts in that language; a further language is added as one more translation.

## S7. Build and installation

Serves R7, R9. The app is built as one file for Android 9 and newer, signed with the owner's key, and installs from the device itself. Its code and tests live in `app/`. Installation from a store, a Should of R9, is not covered here.

## S8. Setup without a computer

Serves R9, ADR-6. While the permission of ADR-2 is not granted, on Android 11 and newer the app's screen has a button that starts the setup; while the setup runs, the same button cancels it.

At the start the app asks for the permissions the setup needs and does not have yet: to show notifications on Android 13 and newer, to reach the local network on Android 17 and newer. Then it remembers which of developer mode, debugging over USB and debugging over Wi-Fi are off, in addition to those it still remembers from earlier setups, starts a service that carries the setup and shows its notification, and opens the system settings of the current step.

Until the app is paired, the current step is the first step of the table that is not done. The notification says how to carry it out, and a tap on the notification opens the system settings the table names:

| Step | Done when | System settings |
|---|---|---|
| Switch developer mode on | developer mode is on | information about the device |
| Switch debugging over Wi-Fi on | debugging over Wi-Fi is on | developer options |
| Open the window with the pairing code | the device announces its pairing port | developer options |
| Enter the code in the notification | the app is paired | none, so that the window stays open |

The notification takes the code only in the last step. Anything but six digits, spaces aside, is a failed pairing. With the code entered, the app pairs, connects to the debugging tools of the device and grants itself the permission; meanwhile the notification says that the setup is being finished. When the pairing fails, the notification says so, and the steps go on. While the setup runs, the app shows the notification again when the user dismisses it.

The setup succeeds as soon as the permission is granted. The app then switches off those of the three settings it remembers as off, and the notification says that the setup is done.

The setup fails before it opens any settings when the device is not connected to Wi-Fi, the permission to reach the local network is refused, the notification of the setup cannot show or Android refuses to start the service. It fails later when one of the first three comes about, Android refuses to keep the service running, the connection or the grant fails after the pairing, or the entered code stays without an answer for a minute. The notification, where it can show, then says that the setup failed, and next to the command of S3 the screen shows the reason until the setup is next started. A cancelled setup, and one during which the app's process ends, shows neither a notification nor a reason once it has ended. A setup that does not succeed leaves the three settings as they are.

A tap on the notification of a setup that is done or failed opens the app.

When the setup succeeds, and whenever the app's screen shows while no setup runs, the app forgets the remembered settings that are off. While no setup runs and a remembered setting is on, the screen says that it was off before the setup and can be switched off.

The key the app pairs with is held only in memory and is dropped when the setup ends.
