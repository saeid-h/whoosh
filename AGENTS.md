# Whoosh agent instructions

The single source of rules for every coding agent working in this repository: Claude Code, Codex,
Gemini CLI, Cline and Cursor. `CLAUDE.md`, `GEMINI.md` and `.clinerules` only point here; change
rules in this file only, and keep it short: detail goes to `docs/` with a link from here.

## Orientation

- Whoosh is one offline Android app holding a family of camera motion games for a five-year-old and
  a second player, shown on a TV.
- Start with `README.md`, then `docs/architecture.md` and `DESIGN.md`. Design decisions live in
  `docs/decisions/`, one ADR each; read the ones that touch your task before changing anything.
- The app is `app/`, package `com.whoosh.play`. Shared code is `core/`, each game is a module in
  `games/`.
- It runs on a Galaxy S25 Ultra about 1.5 m from the players. One player: front camera. Two players:
  rear ultrawide. The TV gets its picture over Smart View or USB-C to HDMI.
- This repository is not a store product, not an online service and not a multi-device game.

## Working agreement

- Reading, searching, and read-only commands need no approval: `git status`, `git log`,
  `git diff`, tests and linters.
- Before changing files or Git state, installing or syncing dependencies, building, flashing a
  device, or contacting an external service, state a short plan and wait for the owner's explicit
  approval. Approval covers that plan only; if the scope changes, ask again. A request to
  discuss, review, or plan is not approval.
- Under an approved milestone plan an agent may build, install, commit, push topic branches and open
  pull requests for that milestone without asking again. Merging is always the owner's.
- Stop after each milestone for the owner's play-test in the living room.
- Ask rather than guess names, paths, scope, interfaces, or commit boundaries. When the owner
  delegates a choice, say that it was delegated and record it.

## Git and review

- The default branch is `main`. One branch per topic; never commit to the default
  branch directly. Changes reach it through a reviewed pull request.
- Commit when one step is finished: it builds, passes the checks below and, if it changes what is
  seen, was seen running on the phone. Never commit a broken build, never batch unrelated steps.
- Conventional Commits: `type(scope): summary`, type one of `feat fix docs test chore refactor
  perf build ci`; a release is `chore(release): X.Y.Z`. Summary in lowercase without a trailing
  period; the body says why, not what.
- Never push to `main`, merge, rebase a shared branch, or change a remote unless the owner asks.
- Stage named paths only (`git add <path>`); never `git add -A` or `git add .`.

## Boundaries

- Modules depend one way: `app` on `games` and `core`; `games` on `core`; games never on each other.
  Adding a game is one module plus one line in the game registry.
- Device SDK paths and keystores stay in ignored files (`local.properties`, keystores).
- Never commit credentials, tokens, signed URLs, device serials, machine-local paths, datasets,
  captures, build artifacts or generated output. The exception is finished game assets under
  `src/main/assets`, committed together with their source script or licence entry.
- Voice recordings and skeleton recordings live in the ignored `local-assets/` and never enter git.
- Screenshots that leave the machine come from scripted mode with the test backdrop, never from the
  live camera.
- Ignore patterns are anchored (`/out/`, not `out`) so a rule never hides a tracked path by accident.
- Never add a Git submodule or vendor a dependency without the owner's approval.

## Content rules

- Original work only: no names, characters, art, levels, music or look taken from another game.
- No political content in music, art or text. No ads, purchases or online features.
- A music track ships only after the owner approved it in `docs/music-shortlist.md`.
- Downloaded assets are CC0, CC-BY or, for fonts, SIL OFL. Each has an entry in
  `THIRD_PARTY_NOTICES.md` in the same change.

## Protected areas

Changes here need the owner's explicit approval first, every time, even under an approved plan:

| Area | Why |
| --- | --- |
| `AGENTS.md`, accepted records in `docs/decisions/` | changes the rules or the record of decisions |
| `.github/`, CI and release configuration | breaks every contributor's pipeline |
| Permissions in any `AndroidManifest.xml` | the app promises camera only, no network |

Hard stops, regardless of approval:

- Never rewrite published history, force-push, or remove another person's work.
- Never run a command that touches a production system or spends money.
- Never commit a keystore, `local.properties` or a signing password; never upload a build to a
  store or a device fleet.

## Code and validation

- **Android.** Build only through the wrapper (`./gradlew`) with JDK 21. `sdk.dir` lives in the
  ignored `local.properties`. Before handing off: `./gradlew assembleDebug lint testDebugUnitTest`.
  Versions are pinned in `gradle/libs.versions.toml`.
- **Logic first.** Rules, filters, geometry and beat code are plain Kotlin with unit tests written
  before or with them. Drawing code stays thin.
- **UI.** Follow `DESIGN.md`; colours and sizes come from the tokens in `core/ui` only. Everything
  the child sees works without reading. Every string exists in English and Persian.
- **Camera.** Only the `CAMERA` permission. No `INTERNET` permission, analytics or network client.
  Frames never leave memory.
- MediaPipe `.task` and other model files stay in `androidResources.noCompress`.
- Make the smallest change that solves the task; no speculative abstractions or configurability.
- Check the code and the documentation, not memory: read a file before editing it, run a command
  before describing its output.

## Completion criteria

A task is done only when every line below is true:

- [ ] The change does what was asked and nothing more.
- [ ] Every check listed under Code and validation was run and passed, or the failure is reported.
- [ ] Documentation the change makes wrong is updated in the same change.
- [ ] No credential, machine path, generated file or unrelated edit is in the diff.

## Documentation

- Comments and docstrings explain why, not what.
- Every design decision is an ADR in `docs/decisions/`. Supersede a decision, never rewrite it.
- `README.md` and `docs/architecture.md` stay accurate; a change that makes them wrong updates them.
- `CHANGELOG.md` has one entry per release under `## X.Y.Z`, written when the change lands.
- Keep `docs/roadmap.md` current when scope or milestones change, and add an entry to
  `docs/progress.md` for every branch merged to `main`.
- Nothing a contributor needs may live only in personal notes or in a chat.

## Local notes

`my-docs/` is an ignored, personal knowledge base. Not every checkout has one; agents may read and
update it when it exists, and nothing a contributor needs may live only there.

## Handoff

- Working files go to a temporary directory or `my-docs/`, never into tracked paths.
- Report what changed and why, the commands run and their results, what was not verified (for
  example: no TV run), the branch, whether the tree is clean, and what is staged or untracked.
- Redact credentials, serials and machine paths from anything you quote.
- Keep it short; reference documents instead of duplicating them.
