# Rules for agents

An agent working in this repository must follow `CONTRIBUTING.md` and the rules below. The purpose of the repository and the place of its documents are described in `README.md`.

## Documents

- An agent must start the work of a stage only after the first PR of the previous stage is merged into `main` (`CONTRIBUTING.md`, section "Stages").
- An agent must check a change against the documents in the order of precedence `README.md` sets. A change contradicting a higher document is rejected, or starts by changing that document.
- An agent must record a new requirement of the owner in `docs/requirements/` through an issue and a PR of its own, rather than leave it only in a conversation.
- An agent must write a requirement as a statement of what must or should hold, as its priority says, followed by its rationale, not as a user story. A requirement names no means of implementation; a limit of the platform goes into an ADR.

## Review

- An agent must have a review check what it reviews against every rule and every document of the repository.

## Secrets

- An agent must pass the contents of `secrets/` only through pipes and files, and must never print a secret into a conversation or a log.
- An agent must, before every commit, read `git diff --cached` and make sure the change holds no secret.

## Phone

- An agent must ask the owner before installing or removing the app on the owner's phone and before changing the phone's settings.
