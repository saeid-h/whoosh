# 0001. One AGENTS.md is the single source of rules for every coding agent

- Status: accepted
- Date: 2026-11-25

## Context

Each coding agent reads its own entry file. A rule written in several of these files drifts as soon
as one copy is edited, and a rule written in only one of them is invisible to the other tools.

## Decision

`AGENTS.md` in the repository root holds every rule. `CLAUDE.md` and `GEMINI.md` import it with
`@AGENTS.md`; `.clinerules` asks the agent to read it; Codex and Cursor read it directly.

Read-only work needs no approval; every change needs a stated plan and the owner's explicit
approval. Under an approved milestone plan an agent may commit, push topic branches and open pull
requests; merging stays with the owner.

## Consequences

- A rule is written once and every tool sees it.
- Entry files stay pointers; a copy would drift.
- Detail goes to `docs/`, so `AGENTS.md` stays short.
