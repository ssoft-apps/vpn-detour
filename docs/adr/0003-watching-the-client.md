# ADR-3. A running service shows the state and watches the VPN client

## Context

The user chooses in the app whether the status bar shows that routing is on (R5). When the VPN client does not accept connections for 30 seconds, routing goes off with a message, and back on when the client returns (R6). The app works with any VPN client (R3).

## Decision

While routing is on, the app keeps a service running whose notification is the icon in the status bar. The service tries to connect to the set address and port at short intervals, switches routing off and on by the outcome, and keeps running while routing is off because the VPN client stopped. An option in the app lets the user hide that notification, for example by opening the system notification settings.

## Alternatives considered

- Background jobs scheduled by Android: they run at most every 15 minutes, too rarely for 30 seconds.
- Checking only when the user switches routing: a VPN client that stops later goes unnoticed.
- Asking the VPN client for its state: every client reports it differently, if at all, which breaks R3.

## Consequences

- The app keeps running and uses a little battery for the checks.
- Power saving on some devices stops running apps.
- On Android 13 and newer the notification, and so the icon, needs the user's permission.
