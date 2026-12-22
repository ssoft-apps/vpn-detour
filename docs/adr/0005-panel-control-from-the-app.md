# ADR-5. The app adds its panel control by Android version and withdraws it with a hint on every device

## Context

A panel setting of the app adds the app's control to the pulled-down panel when switched on, with at most one confirmation the device asks for, and withdraws it when switched off (R4). Where the device lets an app take its control out of the panel, switching the setting off takes the control out with no step outside the app; where it does not, the control stops switching routing and the app tells the user how to take it out. The control switches routing while the setting is on. R4 holds on devices running Android 9 or newer (R7).

From Android 13 on an app may ask the system to add its control, and no Android version offers an app a way to remove it. The panel keeps its controls in a protected system setting, a list of tiles, which the grant of ADR-2 allows writing; an app built for Android 14 or newer, as this app is for the store reason given below, may read the list only on Android 13 and older. The app may also disable its control; the system then cannot start the control's code, so a tap on it does not reach the app. No Android version lets an app see what the panel draws.

What the panel does with the control, as observed on the devices named:

| Android version and vendor layer | The control taken out of the tile list | The control disabled |
|---|---|---|
| 9 to 12L, none (emulators) | leaves the panel at once | not known |
| 11, Samsung (Galaxy Tab S5e) | leaves the panel at once | stays in the panel |
| 13, none (emulator) | leaves the visible page of the panel; the other pages not known | stays in the panel, shown as unavailable |
| 14, none (emulator) | not possible: the list cannot be read | stays in the panel |
| 15 to 17, none (emulators) | not possible: the list cannot be read | is no longer drawn while the list keeps it, and is drawn again when enabled |
| 17, Samsung (Galaxy Z Fold7) | not possible: the list cannot be read, and a write of it by the debugging tools is put back; the panel also keeps a layout of its own; with the control dropped from the list by the system, then taken out of the layout by the app, then the app removed, the control stays drawn until the device restarts | stays in the panel; after a restart not known |
| 18 and newer, none | not known | not known |
| 9, 10 and 12 to 16, Samsung; any other vendor layer | not known | not known |

On Android 9 without a vendor layer the tile list held no value until the user first edited the panel, and the panel then showed its default tiles. On the device with Android 11 and Samsung's vendor layer the default tiles the system user interface offered to an app were those of Android without a vendor layer, not those the panel showed, and with the tile list deleted, the panel at once wrote its own default tiles into it.

## Decision

- The control is disabled until the setting is first switched on.
- Adding on Android 13 and newer: the app enables its control, then asks the system to add it, and the system shows the user one confirmation.
- Adding on Android 9 to 12L: the app enables its control and writes it at the end of the panel's tile list unless the list already holds it; where the list holds no value, it first writes the panel's default tiles taken from the system user interface.
- Withdrawing on Android 9 to 13: the app takes its control out of the panel's tile list, then disables it.
- Withdrawing on Android 14 and newer: the app disables its control.
- A disabled control does not change routing when tapped.
- After withdrawing, on every device, the app tells the user to take the control out in the panel editor if it is still in the panel. The app cannot learn whether the device lets it take the control out, and treats every device as one that may not.
- Switching the setting on runs the adding above, which enables a control left in the panel, and the control switches routing again.

Under this decision the app takes the control out of the panel on devices running Android 9 to 12L without a vendor layer and on devices running Android 15 to 17 without a vendor layer; on these devices R4's criterion for taking the control out holds, and the hint asks for no step. On every other device a tap on a control left in the panel does not change routing and the hint tells the user how to take it out, so R4's criteria for such devices hold. On every version the app uses every way it has to take the control out, so on any device that lets an app take it out, the control leaves the panel. R4's criterion for adding holds on devices running Android 13 or newer whose system shows the confirmation, and on devices running Android 9 to 12L whose panel keeps the list the app writes.

## Alternatives considered

- Opening the system's panel editor to add or take out the control on every device: the user leaves the app also where the device lets the app do it, which breaks R4.
- Telling the user only where the app expects the control to stay, by Android version and vendor layer: every newly found device needs a case of its own, and a device not yet listed leaves the user without a hint.
- Learning whether the control left the panel: the list cannot be read on Android 14 and newer, a disabled control receives no word from the system, and a panel with a vendor layer on Android 17 draws a control that none of its lists holds.
- Disabling only where the tile list cannot be written: a write the panel puts back leaves a working control in the panel.
- Keeping the control enabled and ignoring taps while the setting is off: on Android 15 to 17 without a vendor layer, and on later versions if they handle a disabled control the same way, the control would stay drawn where the panel drops a disabled one.
- Writing the tile list on every version: an app built for Android 14 or newer cannot read it there, and a panel with a vendor layer on Android 17 puts a written list back.
- Building the app for Android 13 to keep reading the list: a panel with a vendor layer on Android 17 still draws the control until restart, and Google Play refuses apps built for an old version, which breaks the store part of R9.
- The system's command for adding or removing a control: only Android's debugging tools may run it, and the app uses its connection to them only to grant the permission (ADR-6).

## Consequences

- The app adds its control in two ways, chosen by the version of Android; it withdraws it by disabling it on every device and also through the tile list on Android 9 to 13, and shows the same hint on every device.
- Every user who switches the setting off sees the hint, also where the control has already left the panel.
- On Android 9 to 12L a new control stands at the end of the panel; the user moves it in the panel editor.
- Adding on Android 9 to 12L and taking the control out of the list on Android 9 to 13 need the grant of ADR-2; on Android 14 and newer neither adding nor withdrawing does.
- On Android 9 to 13 the app rewrites a list owned by the system, and a wrong write loses the user's other tiles.
- On Android 13 and newer the system may refuse the request without asking once the user has dismissed it several times, and the user then cannot add the control from the app.
- A disabled control is missing from the controls the panel editor offers to add until the app enables it again.
- The decision rests on the assumptions below. Where one of them fails on an Android version and vendor layer, the R4 criteria resting on it do not hold there under this decision, and neither does R7.

| Assumption | Applies to | R4 criteria resting on it | Holds on | Not checked on |
|---|---|---|---|---|
| The app itself reads and writes the tile list | Android 9 to 13 | adding on 9 to 12L; taking the control out on 9 to 13 | 9, 11, 12L and 13 without a vendor layer; 11 with Samsung's | 10 and 12 without a vendor layer; 9, 10, 12, 12L and 13 with Samsung's; any other vendor layer |
| The app itself reads the default tiles the system offers | Android 9 to 12L | adding | 9, 11 and 12L without a vendor layer; 11 with Samsung's | 10 and 12 without a vendor layer; 9, 10, 12 and 12L with Samsung's; any other vendor layer |
| On a panel with a vendor layer the tile list holds a value, or else the default tiles the system offers fit that panel | Android 9 to 12L with a vendor layer | adding | 11 with Samsung's | 9, 10, 12 and 12L with Samsung's; any other vendor layer |
| A request for a control already in the panel answers without asking and leaves the control in the panel | Android 13 and newer | adding | 13, 14 and 16 without a vendor layer; 17 with Samsung's | 15, 17 and newer without a vendor layer; 13 to 16 and 18 and newer with Samsung's; any other vendor layer |
| A request for a control taken out of the panel, by the user in the panel editor or by the app from the tile list, either shows the confirmation or puts the control back in the panel | Android 13 and newer | adding | 13 without a vendor layer, taken out by the app; 17 with Samsung's, taken out by the user | 13 for a control taken out by the user, 14 and newer, all without a vendor layer; 13 to 16 and 18 and newer with Samsung's; any other vendor layer |
| A tap on a disabled control still drawn in the panel changes nothing | every panel on which the control is still drawn after the app withdraws it | the tap after withdrawing | 13 and 14 without a vendor layer; 17 with Samsung's | 10, 12 and 18 and newer without a vendor layer; 9, 10, 12 to 16 and 18 and newer with Samsung's; any other vendor layer |
| The user can take a disabled control out in the panel editor, and it then leaves the panel | every panel on which the control is still drawn after the app withdraws it | the hint | 17 with Samsung's | 10, 12, 13, 14 and 18 and newer without a vendor layer; 9, 10, 12 to 16 and 18 and newer with Samsung's; any other vendor layer |
