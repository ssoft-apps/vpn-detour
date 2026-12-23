# Contributing

The owner of the repository is the GitHub user `ssoft-hub`.

## Language

Every text in the repository is in English: files, code and its comments, commit messages, issues, pull requests and their discussions. The language of the app's user interface is set by its requirements.

The exceptions are `README.ru.md`, the user's instructions in Russian, and the link to it in `README.md`. Content present in both files is changed in both.

In `.md` files a paragraph, a list item and a table cell are each written on one line, with no manual line breaks.

## Stages

| Stage | Output | Where the output lives |
|---|---|---|
| Requirements | what the app must and must not do, with acceptance criteria | `docs/requirements/` |
| Design decisions | the decisions chosen, the options rejected and the reasons | `docs/adr/` |
| Specification | the behaviour code and tests are written against | `docs/spec/` |
| Code | the app, its tests and its build | the folders the specification assigns |

The stages run in the order of the table. A stage is finished when the first PR carrying its output is merged into `main`; the next stage starts only after that. Later, the documents of a finished stage are extended and changed by issues and PRs of their own, which do not hold up the stages after it. A change that contradicts a document of an earlier stage starts by changing that document.

## From issue to `main`

1. Every change starts with an issue in this repository.
2. Work is done on a branch `<user>/<type>/GH-<issue number>/<subject>`, where `<user>` is a short name of whoever does the work and `<type>` is a commit type: `feat`, `fix`, `refactor`, `perf`, `docs`, `test`, `chore`, `ci` or `style`.
3. Nothing is committed to `main` directly: a change reaches `main` only through a PR.
4. A PR is merged only after the owner (`ssoft-hub`) has written the comment `LGTM` in it; approval given anywhere else does not count. `LGTM` stays valid after a push that leaves the PR changing the files exactly as before, a rebase with resolved conflicts included; any other push needs a new `LGTM`.
5. Before the merge the history of the branch is rewritten into clean commits: each commit is a complete change, no fixup commits remain, and a fix for a review remark goes into the commit it corrects.
6. A PR is merged into `main` with a merge commit whose subject is `Merge PR #<number>: <PR title>`, at most 120 characters, and whose body is not empty and states what was merged and why: `gh pr merge <number> --merge -t "<subject>" -b "<body>"`.

## Commits

The rules below cover every commit except the merge commit, whose subject and body rule 6 above sets.

- Subject: `type(scope): subject` or `type: subject`, at most 72 characters, the type in lower case from the list in rule 2, the subject in the imperative mood, starting with a lower-case letter, with no trailing period.
- Body: required; one paragraph of 2-6 lines, each at most 72 characters, explaining why the change is made this way.
- No `Co-Authored-By` lines and no other marks of AI authorship.

## Issues

- Title: `Type(scope): Subject` or `Type: Subject`, where `Type` is `Feat`, `Fix`, `Refactor`, `Perf`, `Docs`, `Test`, `Chore`, `Ci` or `Style`, `scope` is an optional component, and `Subject` starts with a capital letter and is in the imperative mood.
- The description of an improvement consists of the sections `## Goal` and `## Acceptance criteria`; that of a bug, of `## Problem`, `## Steps to reproduce`, `## Expected behaviour`, `## Actual behaviour`, `## Acceptance criteria` and `## Environment`.
- An acceptance criterion is written as Given/When/Then and names an observable result, not a solution.
- An issue and its PR are assigned to the owner; a PR carries the labels of its issue.

| Issue state | Read from |
|---|---|
| `Open` | the issue exists and no branch carries its number |
| `In Progress` | a branch carries the issue number |
| `In Review` | an open PR closes the issue |
| `Done` | the PR is merged into `main` and the issue is closed |
| `Closed` | a comment in the issue says it will not be done or duplicates another |

The state is stored nowhere else: it is read from the issue, the branch and the PR.

## Pull requests

- Title: `GH-<issue number>: Subject`, at most 100 characters.
- The description consists of the sections `## Problem` (the problem of the issue in one or two sentences), `## Summary` (what changed, one item per change), `## Implementation` (each decision and the constraint that settled it) and `## Test plan` (checks run before review and available to the reviewer, with check marks), and ends with the line `Closes #<issue number>.`
- One PR carries one logical change.

## Secrets

Secrets never enter the repository in any form: not in files, issues or PR descriptions. Locally they live in `secrets/`, which `.gitignore` excludes.
