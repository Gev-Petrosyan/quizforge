# AI work history

QuizForge was built with **Claude Code** (Anthropic's coding agent, model Claude Opus 5.5) from a single
written specification. The developer supplied the specification; the agent planned the work, wrote the code,
ran the builds and tests, and checked the UI in a headless browser.

## What is in this directory

| File | What it is |
| --- | --- |
| `README.md` | This file: how the history was produced and how to export the full conversation |
| `development-log.md` | A **summary written by the AI agent** of the main decisions, problems and fixes. It is *not* a conversation export |

## The full conversation is not included yet

The agent cannot export its own session into the repository, and the raw session file contains local
machine details (user directory paths, environment information) that should not be published unreviewed.
The complete, original conversation has to be exported and attached by the developer:

1. In the Claude Code session, run `/export`. It writes the conversation as plain text to a file, or copies
   it to the clipboard.
   - Alternatively, the raw session transcript is a JSON Lines file under
     `~/.claude/projects/<project-folder>/<session-id>.jsonl` (on Windows `%USERPROFILE%\.claude\projects\…`).
2. Save the export as `ai-history/conversation-export.txt` (or `.jsonl`).
3. **Before committing**, search the export for anything private and redact it: e-mail addresses, user names
   in file paths, API keys or tokens, and connection strings with real passwords. Only local development
   credentials (`quizforge` / `quizforge`) appear in this project.
4. Commit the redacted export next to this file.

The long specification was pasted as the first user message, so the export contains the user instructions,
every agent response, the tool calls (builds, tests, browser checks) and their results, including the
debugging steps summarised in `development-log.md`.
