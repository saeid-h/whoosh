# 0004. Fully offline; original content; music approved track by track

- Status: accepted
- Date: 2026-11-25

## Context

A comparable app streams its games and music from a server, so a parent cannot control what a child
hears. The owner wants that control, and a camera app for a child must not be able to send anything
anywhere.

## Decision

- The app has the `CAMERA` permission and no network permission. Everything ships inside it.
- Content is original. Shared genre mechanics are fine; names, characters, art, levels, modes, music
  and look of other games are not.
- No political content. Music is instrumental and ships only after the owner approved the track.
- A parent can also use their own audio files, or turn game music off so that music already playing
  on the phone continues. There is no link to a streaming account: Spotify's developer policy forbids
  games, products for children, syncing to visuals and mixing with other audio.

## Consequences

- No updates, leaderboards or cloud saves without superseding this record.
- Beat data for commercial songs comes only from files the owner has.
- Every bundled asset needs a licence entry in `THIRD_PARTY_NOTICES.md`.
