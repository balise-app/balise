# Balise

Android app for skiing and snowboarding. It tracks runs and lifts, airtime, and powder days, and lets friends see each other.
Built with Kotlin + Jetpack Compose and Firebase.

Status: design phase. The product decisions are in [AGENTS.md](AGENTS.md).

## For AI agents

Agent skills ship with this repo, in `.claude/skills/` (also linked as `.agents/skills/`):

- Claude Code loads them on its own. `CLAUDE.md` imports `AGENTS.md`.
- Other agents (Codex, Gemini CLI, Cursor…) read `AGENTS.md`. Its **Skills** table says which skill to load for each task.

Every agent must load the matching skill before it starts a task. See the table in [AGENTS.md](AGENTS.md#skills).
