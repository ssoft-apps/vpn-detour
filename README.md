# VPN Detour

An Android app that sends the sites a browser on the device opens through a VPN client on any network, switched on and off without a computer.

## Documents

| Folder | Contents |
|---|---|
| `docs/requirements/` | Requirements: what the app must and must not do |
| `docs/adr/` | Architecture decision records (ADR): what was chosen, among which options, and why |
| `docs/spec/` | Specifications: the behaviour the implementation and its tests rely on |

Requirements rank above decisions, decisions above specifications, specifications above code: where two disagree, the lower document is corrected, or the higher one is changed first.

## How work is done

The stages of work and the path of a change into `main` are described in `CONTRIBUTING.md`. The rules for agents are in `AGENTS.md`.

## License

The Unlicense: the code is released into the public domain, see `LICENSE`.

The app contains these libraries under licenses of their own:

| Library | What it does in the app | License |
|---|---|---|
| [libadb-android](https://github.com/MuntashirAkon/libadb-android) | talks to the debugging tools of the device | Apache-2.0 |
| [spake2-java](https://github.com/MuntashirAkon/spake2-java) | pairs by the code | LGPL-3.0 |
| [Conscrypt](https://github.com/google/conscrypt) | encrypts the connection to the debugging tools | Apache-2.0 |
| [Bouncy Castle](https://www.bouncycastle.org) | makes the certificate of the debugging key | MIT |
