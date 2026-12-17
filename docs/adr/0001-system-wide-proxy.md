# ADR-1. Routing through the device's system-wide proxy

## Context

The sites a browser opens go through the VPN client on any network (R1), at the address and port the user sets (R3), and the app makes no VPN connection of its own (R2).

## Decision

The app switches routing on by setting the device's system-wide proxy to the address and port of the VPN client, and off by clearing it. The system-wide proxy applies to every network the device joins.

## Alternatives considered

- A VPN connection of the app: forbidden by R2.
- The proxy of each Wi-Fi network: it has to be set for every network separately, it does not cover mobile data, and an app cannot change the settings of networks it did not add, which breaks R1.
- The proxy of the mobile data access point: it covers mobile data only, which breaks R1.
- Rerouting the traffic with root access: users' devices are not rooted.

## Consequences

- The apps that follow the system proxy go through the VPN client; the apps that ignore it go directly, as R1 allows.
- The VPN client has to accept HTTP proxy connections at the set address and port.
- The system-wide proxy stays set when the app is removed while routing is on, until it is cleared.
- The decision assumes that the system-wide proxy works on Android 9 and newer on the devices in use; this is checked on a device before the specification is written.
