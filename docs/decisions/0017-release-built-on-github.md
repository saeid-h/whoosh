# 0017. Releases are built, signed and published on GitHub from a tag

- Status: accepted
- Date: 2026-12-09

## Context

Until 1.0.0 the app reached the phone only as a debug build from the owner's machine. The owner froze
the work at milestone 12 for release 1.0.0 and asked whether a release could be built on GitHub. A
build on a clean machine shows the repository builds without anything local, and the release keeps
the APK that was handed out.

## Decision

- Pushing a tag `vX.Y.Z` runs `.github/workflows/release.yml`: JDK 21, then
  `./gradlew assembleRelease lint testDebugUnitTest`, then a GitHub release named `Whoosh X.Y.Z`
  with `whoosh-X.Y.Z.apk` and the `## X.Y.Z` section of `CHANGELOG.md` as its notes.
- The release is signed with one release key kept by the owner. GitHub holds it as the secrets
  `WHOOSH_KEYSTORE_BASE64`, `WHOOSH_KEYSTORE_PASSWORD`, `WHOOSH_KEY_ALIAS` and `WHOOSH_KEY_PASSWORD`;
  the build reads it from environment variables, so no key or password is in the repository. Without
  the key the workflow stops instead of publishing an unsigned APK.
- A local release build without the key stays unsigned; debug builds are unchanged.
- The owner approved the workflow; the choice of a kept release key over a debug-signed APK was
  delegated and recommended, because only the same key lets a later version update the installed app.

## Consequences

- The released APK has no family voice recordings: they stay in the ignored `local-assets/`. A
  build with the voice is still made on the owner's machine.
- Debug and release builds share the application id but not the key: switching the phone from one
  to the other needs an uninstall, which clears settings and added songs.
- Losing the key means a later release cannot update the app without an uninstall; the owner keeps a
  copy of it and its passwords outside the repository.
