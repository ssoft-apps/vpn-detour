# ADR-6. The app grants itself the permission through the device's wireless debugging

## Context

The user should be able to set the app up without a computer (R9). ADR-2 grants the permission to change the proxy from a computer and leaves setup without one to a later decision.

From Android 11 on, the debugging tools accept a connection over Wi-Fi, from the device itself too, once it is paired by a six-digit code. Android shows the code only while its pairing window is open, and the user has to switch on developer mode and wireless debugging. Android 9 and 10 have no such pairing.

## Decision

- On Android 11 and newer the app offers to grant the permission without a computer: it leads the user to wireless debugging, takes the pairing code in a notification, so that the window with the code stays open, connects to the debugging tools of the same device and grants itself the permission.
- The app uses this connection only to grant the permission, and deletes its debugging key when the setup ends, whether or not it succeeded.
- Once the permission is granted, the app switches off developer mode and debugging over Wi-Fi or USB only where they were off before the setup.
- The grant from a computer (ADR-2) stays available on every device, and the app shows it with the reason whenever the setup without a computer is not possible or fails.

## Alternatives considered

- A separate app that relays debugging rights: it adds a dependency on another app, which ADR-2 rejects.
- The user copying the code into the app's screen: Android closes the pairing window when the user leaves it, and the code stops working (checked on Android 14).

## Consequences

- The setup without a computer needs the device to be connected to a Wi-Fi network. On Android 9 and 10 a computer is still needed.
- The app asks to show notifications, on Android 13 and newer, and to reach the local network, on Android 17 and newer, before the setup starts.
- The app contains a client of the debugging tools and a cryptographic library, which make its file larger.
- While the setup runs, the app holds the rights of the debugging tools, which are wider than the permission it needs.
- The pairing may stay in the list of paired devices in Android's settings; without the deleted key it gives no access.
- After a setup that failed, the app has no permission to switch developer mode and debugging off, and the user switches them off by hand.
- The decision rests on the assumptions below. Except for Android 11 in the first of them, they were checked only on emulators, without a vendor layer.

| Assumption | Holds on | If it does not hold |
|---|---|---|
| The app can find the port of the pairing window itself, pair with the debugging tools of its own device and grant itself the permission | Android 11 to 17 | the grant from a computer remains |
| The code can be entered in the notification while the window stays open | Android 12 to 17 | the grant from a computer remains |
| With the permission granted, the app itself can switch off developer mode and debugging | Android 14 and 17 | the user switches them off by hand |
| The permission stays after developer mode and debugging over Wi-Fi are switched off and the device restarts | Android 12 to 17 | the decision to switch developer mode off is revised |
