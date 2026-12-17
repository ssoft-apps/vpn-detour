# ADR-4. A native Android app in Kotlin

## Context

The app runs on devices with Android 9 and newer (R7) and uses the pulled-down panel (R4), the status bar (R5), a running service (ADR-3) and a protected system setting (ADR-1), all of which need code written against the Android SDK.

## Decision

The app is written in Kotlin against the Android SDK, with Android 9 as the minimum version.

## Alternatives considered

- Java: the same platform with more code for the same behaviour.
- A cross-platform framework: the panel, the service and the setting need native code anyway, and the framework adds a runtime to an app built for Android alone.

## Consequences

- The app is built with the Android SDK and needs no other platform.
