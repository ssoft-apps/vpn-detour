# Requirements

The user of the app is anyone given access to the VPN. The VPN client accepts connections at an address and a port. Routing is on when the sites a browser on the device opens go through that address and port, and off when they go directly to the network.

Priority: **Must** is required for the first release; **Should** is wanted and may follow later.

## R1. Sites through the VPN on any network

**Must.** Routing must send the sites a browser opens through the VPN client on any network.

Rationale: the sites work through the VPN wherever the device is connected.

- Given routing is on, When a browser opens a site that shows the visitor's IP address on any network, Then the site shows the address of the VPN exit.
- Given routing is off, When a browser opens the same site, Then the site shows the address of the network the device is connected to.

## R2. No VPN connection of its own

**Must.** Routing must work without the app making a VPN connection of its own.

Rationale: apps that behave differently under a VPN work as usual, and another VPN connection of the device stays usable.

- Given routing is on, When the user opens the VPN settings of the device, Then no VPN connection of the app is shown there.

## R3. Address and port of the VPN client

**Must.** The app must let the user set the address and the port at which the VPN client accepts connections.

Rationale: the user can use any VPN client.

- Given the user has set the address and the port of the VPN client, When routing is switched on, Then R1 holds.

## R4. The control in the pulled-down panel

**Must.** The app must let the user switch routing on and off with one tap in the panel pulled down from the top of the screen, where airplane mode is switched.

Rationale: switching needs neither opening the app, nor unlocking the device, nor a computer.

- Given the device is locked and the user chose in the app to have the control in the panel, When the user taps the app's control in the panel, Then routing changes from off to on or from on to off.

**Must.** The app must let the user choose at any time whether the panel holds the app's control.

Rationale: the user can put the control in the panel and take it out again without having to find where the device keeps its panel settings.

- Given the user chose in the app to have the control in the panel, When the user pulls the panel down, Then the control is there.
- Given the user chose in the app not to have the control in the panel, When the user pulls the panel down, Then the control is not there.

**Should.** When first opened, the app should offer to add its control to the panel.

Rationale: a new user does not have to look for where to add the control.

- Given the app has not been opened before, When the user opens it, Then the app offers to add its control to the panel.

## R5. State in the status bar

**Must.** The app must let the user choose at any time whether the status bar shows that routing is on.

Rationale: a user who wants to see that routing is on sees it without opening anything, and a user who does not want to is not shown it.

- Given routing is on and the user chose in the app to see that it is on, When the user looks at the status bar, Then it shows that routing is on.
- Given the user chose in the app not to see that routing is on, When the user looks at the status bar, Then it does not show that routing is on.

## R6. VPN client not accepting connections

**Should.** The app should switch routing off while the VPN client does not accept connections and switch it back on when the client accepts them again.

Rationale: the device is not left without internet, and the user does not have to switch routing on after every restart of the VPN client.

- Given routing is on, When the VPN client does not accept connections for 30 seconds, Then routing is off and a message says why.
- Given routing was switched off this way, When the VPN client accepts connections again, Then routing is on.

## R7. Supported devices

**Must.** The app must work on devices running Android 9 or newer.

Rationale: users can use the app on the devices they have.

- Given a device running Android 9 or newer, When the app is installed on it, Then every Must requirement holds on it.

## R8. Interface language

**Must.** The app must have its texts in Russian and English, and show them in the language of the device, or in English when it has none in that language.

Rationale: the user can read the app.

- Given the device's language is Russian or English, When the app shows a text, Then the text is in that language.
- Given the app has no texts in the device's language, When the app shows a text, Then the text is in English.

**Should.** The app should allow the owner to add further languages later.

Rationale: more users can read the app.

- Given a translation of the app's texts into a further language is added, When the device's language is that language, Then the app's texts are in it.

## R9. Installation and setup

**Must.** The app must be installable from a file.

Rationale: the user can install the app without a store.

- Given the file of the app is on the device, When the user opens it and confirms the installation, Then the app is installed.

**Should.** The app should be installable from a store.

Rationale: the user installs and updates the app the way other apps are installed and updated.

- Given a store on the device, When the user chooses the app in it and confirms the installation, Then the app is installed.

**Should.** The app should let the user set it up without a computer.

Rationale: the user needs nobody's computer to start using the app.

- Given the app is installed, When the user sets it up with no computer, Then every Must requirement of R4 holds.

## R10. Removal

**Must.** After the app is removed, routing must be off.

Rationale: the device is not left without internet, and the user has nothing to restore by hand.

- Given routing is on, When the user removes the app, Then routing is off.
