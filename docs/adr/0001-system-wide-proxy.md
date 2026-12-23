# ADR-1. Routing through the device's system-wide proxy

## Context

The sites a browser opens go through the VPN client on any network (R1), at the address and port the user sets (R3), and the app makes no VPN connection of its own (R2). Routing is off after the app is removed (R10), but Android does not tell an app that it is being removed.

## Decision

The app switches routing on by setting the device's system-wide proxy to the address and port of the VPN client, and off by clearing it. The system-wide proxy applies to every network the device joins.

The app does not leave the proxy in the device's settings: once Android has applied it, the app erases it from the settings, and Android keeps the proxy in memory until the device restarts. After a restart the installed app sets the proxy again if routing was on.

## Alternatives considered

- A VPN connection of the app: forbidden by R2.
- The proxy of each Wi-Fi network: it has to be set for every network separately, it does not cover mobile data, and an app cannot change the settings of networks it did not add, which breaks R1.
- The proxy of the mobile data access point: it covers mobile data only, which breaks R1.
- Rerouting the traffic with root access: users' devices are not rooted.
- Leaving the proxy in the device's settings: it outlives the app even after a restart, which breaks R10.
- Device administrator rights, whose loss at removal the app could notice: they make the app harder to remove, and an app store may refuse it for that.
- A second app that clears the proxy when the first one is removed: the user would have to install and keep one more app.

## Consequences

- The apps that follow the system proxy go through the VPN client; the apps that ignore it go directly, as R1 allows.
- The VPN client has to accept HTTP proxy connections at the set address and port.
- When the app is removed while routing is on, the proxy stays until the device restarts; until then R10, and so R7 for R10, is unmet.
- After a restart, sites open directly until the app sets the proxy again.
- Android does not show whether a proxy in memory was set by the app, so the app has to remember that it switched routing on.
- The decision assumes that Android keeps the proxy in memory after it is erased from the settings, and drops it at a restart. This is checked on emulators with Android 9 to 17 and on one tablet with Android 11; where a device behaves otherwise, R1 or R10 is unmet on it.
