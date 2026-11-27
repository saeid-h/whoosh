# 0011. A remote on the phone while the TV plays

- Status: accepted
- Date: 2026-11-26

## Context

With a TV connected, the stage moves to the TV (ADR 0006) and the phone shows only "Playing on …" on
black. The owner wanted to choose menus on the phone during a game. Choosing by hand stays the main
way; the phone is for a parent. ADR 0006 measured that sending a picture to the TV already brings the
phone to thermal level 2. Drawing the stage on the phone as well would cost more.

## Decision

- A parent setting, off by default and saved on the phone, shows a remote while a TV is connected.
- The remote is not a picture of the stage. It is one circle per choice on the TV, in the same places
  and colours, with a sign or name. The signs are the same in every language. Pause appears during a
  round, and resume and home while paused.
- Each screen says what can be chosen. The scene tells the phone only when that changes, and the
  phone draws again only then. A touch near a circle acts as a touch on the phone's stage at that
  circle.

## Consequences

- No second GL surface and no work for each frame on the phone. The heat should be as in ADR 0006;
  this is not measured yet.
- Screens without choices, such as step-in, the countdown and the mirror test, keep the "Playing on …"
  text.
- A new screen must list its choices, or the remote shows nothing for it.
- Smart View covers the phone with its own black screen when nobody has touched it for a while during
  casting, sometimes with a clock and "Swipe screen or press Side button". It holds a wake lock named
  `wfd_blackscreen` and takes the focus from the app, so the remote is hidden, its pause included.
  During a round nobody touches the phone, so this happens most then. One swipe brings the remote back.
  The app cannot stop it. Added 2026-11-26 with the owner's approval, after the owner found the pause
  missing.
