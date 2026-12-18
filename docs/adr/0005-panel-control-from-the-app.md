# ADR-5. The app adds and removes its panel control in the way each Android version allows

## Context

The user adds the app's control to the pulled-down panel and removes it from there without leaving the app, with at most one confirmation the device asks for when adding (R4), on devices running Android 9 or newer (R7). From Android 13 on an app may ask the system to add its control, and no Android version offers an app a way to remove it. The panel keeps its controls in a protected system setting, a list of tiles, which the grant of ADR-2 allows writing. On devices with Android 9 to 12L without a vendor layer, a control written into that list appears in the panel at once and leaves it at once when taken out of the list. The list may hold no value, as on Android 9 without a vendor layer until the user first edits the panel, and the panel then shows its default tiles. On a Samsung device with Android 17 the panel puts its list back the moment it is written.

## Decision

- Adding on Android 13 and newer: the app enables its control, then asks the system to add it, and the system shows the user one confirmation.
- Adding on Android 9 to 12L: the app writes its control at the end of the panel's tile list; where the list holds no value, it first writes the panel's default tiles taken from the system user interface.
- Removing on Android 13 and newer: the app disables its control so that the panel drops it.
- Removing on Android 9 to 12L: the app takes its control out of the panel's tile list.

Under this decision R4's criterion for adding holds on devices running Android 13 or newer whose system shows the confirmation, and on devices running Android 9 to 12L whose panel keeps the list the app writes. R4's criterion for removing holds on devices running Android 9 to 12L whose panel keeps the list the app writes, and on devices running Android 13 or newer whose panel drops a disabled control.

## Alternatives considered

- Opening the system's panel editor: the user adds or removes the control outside the app, which breaks R4.
- Writing the tile list on every version: a Samsung device with Android 17 puts the list back.
- Writing the tile list on Android 13 and newer where the panel keeps it, and disabling the control elsewhere: two ways on one version, where adding by request and removing by disabling are each expected to work on both kinds of panel.
- The system's command for adding a control: only Android's debugging tools may run it, and the app cannot use them without the relay ADR-2 rejects.
- Removing on Android 9 to 12L by disabling the control: the tile list is known to take the control out at once there, and disabling is not.

## Consequences

- The app adds and removes its control in two ways, chosen by the version of Android.
- On Android 9 to 12L a new control stands at the end of the panel; the user moves it in the panel editor.
- On Android 9 to 12L adding and removing need the grant of ADR-2, while on Android 13 and newer neither needs it.
- On Android 9 to 12L the app rewrites a list owned by the system, and a wrong write loses the user's other tiles.
- On Android 13 and newer the system may refuse the request without asking once the user has dismissed it several times, and the user then cannot add the control from the app.
- On Android 13 and newer the disabled control is missing from the panel editor until the app adds it again.
- On a device where an assumption below fails, R4, and with it R7, does not hold under this decision.
- The decision assumes that the app itself reads and writes the tile list and reads the default tiles on Android 9 to 12L, that the system shows the confirmation on Android 13 and newer, and that the panel drops a disabled control on Android 13 and newer; it leaves open whether a Samsung panel with Android 9 to 12L keeps the list the app writes. These are checked on a device before S4 of the specification is extended to adding and removing.
