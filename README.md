# VPN Detour

[Русский](README.ru.md)

VPN Detour switches the system HTTP proxy of Android to a VPN client and back. The browser reaches the internet through the VPN, yet the system has no VPN connection, so apps that refuse to work with a VPN behave as usual.

- One tap to switch, in the app or in Quick Settings.
- Works on Wi-Fi and mobile data, no root.
- Drops the proxy when the VPN client stops responding and restores it when the client is back.
- Needs no computer for setup on Android 11 and newer.

## How it works

Android has a system HTTP proxy shared by all networks. While routing is on, this proxy is the VPN client. While routing is off, no proxy is set. After a device restart, the app switches routing on again if it was on before.

Browsers and apps built on the standard Android networking stack use the system proxy. Other apps connect directly.

While routing is on, the app checks the VPN client every 5 seconds. If the client does not respond for 30 seconds, the proxy is switched off and the browser connects directly, without the VPN.

## Requirements

- Android 9 or newer.
- A VPN client running as an HTTP proxy.
- For Android 9 and 10, a computer with [adb](https://developer.android.com/tools/releases/platform-tools), during setup only.

## Installation

Download the APK file of the [latest release](https://github.com/ssoft-apps/vpn-detour/releases/latest) and open it on the device. If Android blocks the installation, allow it for this source. [`CHANGELOG.md`](CHANGELOG.md) lists what each version contains.

## Setup

### 1. Permission

Changing the system proxy requires the `WRITE_SECURE_SETTINGS` permission, which can be granted only through debugging. This is done once: the permission survives device restarts and app updates.

#### Without a computer, Android 11 and newer

1. Connect to Wi-Fi.
2. Tap "Set up" in the app and grant the permissions it asks for.
3. Follow the steps in the notification. Tapping it opens the right settings page.
4. Enter the pairing code in the notification itself. Keep the window with the code open.

After the setup, the app switches developer mode and debugging off again if they were off before.

#### With a computer

1. Open the device information and tap "Build number" seven times to turn on developer mode.
2. Turn on "USB debugging" in the developer options.
3. Connect the device to the computer, run `adb devices` and confirm debugging on the device.
4. Grant the permission:

   ```
   adb shell pm grant org.vpndetour.app android.permission.WRITE_SECURE_SETTINGS
   ```

   If the command fails, turn on the additional USB debugging options in the developer options and run it again.

### 2. VPN client

Enter the HTTP proxy port from the settings of the VPN client and tap "Save". Change the address `127.0.0.1` only if the VPN client runs on another device.

## Usage

Start the VPN client and turn on the "Routing" switch in the app. The same switch turns routing off. The current state is shown next to it.

To control routing from Quick Settings, turn on the "Quick Settings tile" switch.

While routing is on, the status bar shows an icon. If routing goes off because the VPN client is not responding, the icon changes. The "Status bar icon" switch hides it.

## Removal

Turn routing off before uninstalling the app. If the app is already uninstalled and sites do not open, restart the device: this resets the system proxy.

## Documentation

| Location | Contents |
|---|---|
| [`docs/requirements/`](docs/requirements/) | Requirements: what the app must and must not do |
| [`docs/adr/`](docs/adr/) | Architecture decision records: the decisions, the alternatives and the reasons |
| [`docs/spec/`](docs/spec/) | Specification: the behaviour that the code implements and the tests verify |

The documents take precedence in the order listed, and all of them take precedence over the code. When two of these sources disagree, the lower-ranking one is corrected; if the higher-ranking one is wrong, it is changed first.

## Contributing

[`CONTRIBUTING.md`](CONTRIBUTING.md) describes the development stages and the workflow from an issue to a merge. [`AGENTS.md`](AGENTS.md) contains the rules for AI agents.

## Author

Andrei Stepanov, [ssoftlab.dev](https://ssoftlab.dev)

## License

The source code of VPN Detour is released under the [MIT License](LICENSE). The app includes third-party libraries under their own licenses, whose texts are in [`licenses.txt`](app/src/main/assets/licenses.txt) and in the APK file:

| Library | Purpose | License |
|---|---|---|
| [libadb-android](https://github.com/MuntashirAkon/libadb-android) | Connection to the debugging tools of the device | Apache-2.0 and BSD-3-Clause |
| [spake2-java](https://github.com/MuntashirAkon/spake2-java) | Pairing by code | LGPL-3.0 |
| [Conscrypt](https://github.com/google/conscrypt) | Encryption of the connection | Apache-2.0 |
| [Bouncy Castle](https://www.bouncycastle.org) | Certificate of the debugging key | MIT |
| [Kotlin standard library](https://github.com/JetBrains/kotlin) | Standard library of the programming language | Apache-2.0 |
| [AndroidX Annotation](https://developer.android.com/jetpack/androidx/releases/annotation) | Annotations used by the libraries | Apache-2.0 |
| [BoringSSL](https://boringssl.googlesource.com/boringssl/) | Cryptography inside Conscrypt and spake2-java | OpenSSL, SSLeay, ISC and MIT |
