# 0018. Whoosh is open source under the MIT licence

- Status: accepted
- Date: 2026-12-09

## Context

Whoosh was proprietary, all rights reserved. After release 1.0.0 the owner chose to make the
repository public so that others can use it as long as they credit it. A public repository under an
all-rights-reserved licence would let people read the code but not use it.

## Decision

- The code, documentation, design and the assets made by Whoosh's own scripts are licensed under the
  MIT licence, copyright Saeed Hoss: anyone may use, change and share them if they keep the copyright
  and licence notice.
- Third-party material keeps its own licence, as listed in `THIRD_PARTY_NOTICES.md`.
- The owner asked for "use it with referencing" and left the choice of licence to the agent; MIT was
  taken over Apache-2.0 as the shortest licence that requires credit.

## Consequences

- Anyone may build on Whoosh, also in closed or paid work, without asking; MIT gives no patent grant.
- Before the switch the whole history was checked: no credentials, machine paths, serials, private
  emails, recordings or captures were found.
- The content rules of ADR 0004 still bind this repository; they do not bind those who reuse it.
