# 0002. Rebuild from scratch as one app with a module per game

- Status: accepted
- Date: 2026-11-25

## Context

The first app in this folder was a single "hold a pose" game. Its players found it boring, cheap
looking, laggy and badly voiced. The owner wants a family of games in one app, two players from the
start, and a repository that grows one game at a time.

## Decision

Delete the old app without committing it. Build Whoosh as one installable app in one repository:
shared modules under `core/`, one module per game under `games/`, and a hub in `app/`. Games depend
on `core` only and are listed in one registry.

One repository per game was rejected: every engine change would become a version-juggling exercise
for an app that one family installs.

## Consequences

- Adding a game is one module plus one registry line.
- The old app is not recoverable from git; the owner chose that.
- Anything two games need moves into `core`, so `core` needs tests.
