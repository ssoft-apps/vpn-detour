# ADR-2. The right to change the proxy is granted once with a computer

## Context

Changing the system-wide proxy (ADR-1) needs a permission that Android does not give to an installed app, from a file or from a store (R9). Android grants it only through its debugging tools. Setup without a computer is a Should (R9).

## Decision

At first setup the user grants the permission once through Android's debugging tools from a computer. The grant survives restarts of the device and updates of the app and is lost when the app is removed. Setup without a computer, where it is possible, is decided in ADR-6.

## Alternatives considered

- Making the app the device owner: it needs a factory reset of the device or the removal of every account from it.
- Root access: users' devices are not rooted.
- A separate app that relays debugging rights: it adds a dependency on another app.

## Consequences

- Where the setup of ADR-6 is not possible or fails, the user needs a computer, or someone with one, once per installation.
- Some devices need an extra debugging option switched on before the grant works; on Xiaomi it needs a Xiaomi account. This is checked on a device before the specification is written.
- On Android 11 and newer the debugging tools also work over Wi-Fi from the device itself, which leaves a way to setup without a computer.
