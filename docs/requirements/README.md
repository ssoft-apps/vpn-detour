# Requirements

The user of the app is anyone given access to the VPN. The VPN client accepts connections at an address and a port. Routing is on when the sites a browser on the device opens go through that address and port, and off when they go directly to the network.

Priority: **Must** is required for the first release; **Should** is wanted and may follow later.

## R1. Sites through the VPN on any network

**Must.** As a user, I want the sites a browser opens to go through the VPN client on any network, so that they work through the VPN wherever the device is connected.

- Given routing is on, When a browser opens a site that shows the visitor's IP address on any network, Then the site shows the address of the VPN exit.
- Given routing is off, When a browser opens the same site, Then the site shows the address of the network the device is connected to.

## R2. No VPN connection of its own

**Must.** As a user, I want routing to work without the app making a VPN connection of its own, so that apps that behave differently under a VPN work as usual and another VPN connection of the device stays usable.

- Given routing is on, When the user opens the VPN settings of the device, Then no VPN connection of the app is shown there.

## R3. Address and port of the VPN client

**Must.** As a user, I want to set in the app the address and the port at which the VPN client accepts connections, so that I can use any VPN client.

- Given the user has set the address and the port of the VPN client, When routing is switched on, Then R1 holds.

## R4. The control in the pulled-down panel

**Must.** As a user, I want to switch routing on and off with one tap in the panel pulled down from the top of the screen, where airplane mode is switched, so that switching needs neither opening the app, nor unlocking the device, nor a computer.

- Given the device is locked and the app's panel setting is on, When the user taps the app's control in the panel, Then routing changes from off to on or from on to off.

**Must.** As a user, I want a panel setting in the app that I switch on to add the app's control to the panel and off to withdraw it, at any time, so that I can put the control in the panel and take it out again without having to find where the device keeps its panel settings.

- Given the panel setting is off, When the user switches it on, Then the control is in the panel, and the user took no step outside the app other than answering at most one confirmation the device asks for.
- Given the panel setting is on and the device lets an app take its control out of the panel, When the user switches the setting off, Then the control is not in the panel, and the user took no step outside the app.
- Given the panel setting is on and the device does not let an app take its control out of the panel, When the user switches the setting off, Then a tap on the control does not change routing.
- Given the panel setting is on and the device does not let an app take its control out of the panel, When the user switches the setting off, Then the app tells the user how to take the control out of the panel.

**Should.** As a new user, I want the app to offer to add its control to the panel when I first open it, so that I do not have to look for the panel setting.

- Given the app has not been opened before, When the user opens it, Then the app offers to add its control to the panel.

## R5. State in the status bar

**Must.** As a user, I want a status bar setting in the app that I switch on to see in the status bar that routing is on and off to keep the app out of the status bar, at any time, so that I know routing is on without opening anything when I want to, and keep the status bar free when I do not.

- Given the status bar setting is on, routing is on, and the app may show notifications on the device, When the user looks at the status bar, Then the icon of the app is shown there.
- Given the status bar setting is off, routing is on, and the app may show notifications on the device at the latest once the user allows them when the device asks, When the user switches the setting on, Then the icon of the app is in the status bar, and the user took no step outside the app other than that answer.
- Given the status bar setting is on, When the user switches it off, Then from then on no icon of the app is in the status bar, whatever the state of routing, and the user took no step outside the app.

On a device where the app may not show notifications once the user has answered any request the device asks, this requirement does not require the icon. The status bar setting does not change R6.

## R6. VPN client not accepting connections

**Should.** As a user, I want routing switched off while the VPN client does not accept connections and switched back on when it does again, so that the device is not left without internet and I do not have to switch routing on after every restart of the VPN client.

- Given routing is on, When the VPN client does not accept connections for 30 seconds, Then routing is off and a message says why.
- Given routing was switched off this way, When the VPN client accepts connections again, Then routing is on.

## R7. Supported devices

**Must.** As a user, I want the app to work on my Android device, so that I can use the VPN this way on it.

- Given a device running Android 9 or newer, When the app is installed on it, Then every Must requirement holds on it.

## R8. Interface language

**Must.** As a user, I want the app in Russian or English, by the language of my device, so that I can read it.

- Given the device's language is Russian or English, When the app shows a text, Then the text is in that language.
- Given the device's language is another one, When the app shows a text, Then the text is in English.

**Should.** As the owner, I want to add further languages later, so that more users can read the app.

- Given a translation of the app's texts into a further language is added, When the device's language is that language, Then the app's texts are in it.

## R9. Installation and setup

**Must.** As a user, I want to install the app from a file of the app, so that I can install it without a store.

- Given the file of the app is on the device, When the user opens it and confirms the installation, Then the app is installed.

**Should.** As a user, I want to install the app from a store, so that I install and update it the way I do other apps.

- Given a store on the device, When the user chooses the app in it and confirms the installation, Then the app is installed.

**Should.** As a user, I want to set the app up without a computer, so that I need nobody's computer to start using it.

- Given the app is installed, When the user sets it up with no computer, Then every Must requirement of R4 holds.
