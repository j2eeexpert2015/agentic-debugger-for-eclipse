# Changelog

Releases are on the [Releases page](https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse/releases) and on
the update site `https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/`. Every merge into `main` publishes a
**pre-release build** `v1.0.0-build.N` (N goes up with each build; the newest is the one to install) until 1.0.0 is
called stable. Detailed history: [Status and tracking](STATUS.md) (Done table).

## Unreleased (next build)

- Agent Activity in Tabs: the Timeline tab follows the newest step while an investigation runs (with Follow ticked).
- The plugin's own icon on the Agent Activity window and view, the project menu "Agentic Debugger" and in Help → About;
  the update-site page shows the logo and the tagline.
- Logo and tagline ("AI-driven debugging. Real runtime evidence.") at the top of the README; logo files and the
  social-preview card in `docs/images/`; [branding note](docs/design/branding.md).
- Documentation in folders by reader (`docs/user`, `docs/developer`, `docs/design`, `docs/testing`, `docs/release`);
  new [features](docs/user/features.md) list and [feature-to-code map](docs/developer/feature-code-map.md);
  CONTRIBUTING.md is now the developer handbook. The setup check's hint now points to `docs/release/release-checks.md`.

## 3 Dec 2026 builds

- Apache License 2.0: `LICENSE` and `NOTICE` added; the install wizard shows the license (feature `license` and
  `copyright`); the plugin's manifest names it (`Bundle-License`).
- README: a "Tested on Windows only" notice at the top, requirements, how it works, privacy and safety, feedback,
  license and trademarks; two broken images removed; uninstall in two steps (remove the Claude Code entry first).

## v1.0.0-build.N (from 28 Nov 2026)

Builds made by the release pipeline ([docs/release/ci.md](docs/release/ci.md)), one per merge into `main`. Contents up to now:

- Debugger control for an AI agent through MCP: Java programs, JUnit 5 tests and Spring Boot applications; line,
  conditional and exception breakpoints, tracepoints, stepping, pause, resume, restart, step filters; threads, stack,
  variables, program output, JUnit results, HTTP requests.
- Claude Code: set up from Preferences → Agentic Debugger → Claude Code; optional `eclipse-debugger` skill.
- GitHub Copilot for Eclipse: the server offered to Copilot; the **Agentic Debugger** agent; by default only that agent
  uses the debugger tools, without asking each time.
- Claude Code keeps working after an Eclipse update (Windows: started through a launcher; everywhere: a stale
  entry shows "Needs an update" with an Update button); the skill stops and asks when the debugger isn't connected.
- Agent Activity view or window, and an HTML report for every investigation.
- Safety: the agent changes only the breakpoints and launches it created; cleanup of abandoned investigations;
  optional approval before code runs in the program.
- Preference pages per agent, with a setup check and a status-bar note when something needs fixing; a short welcome
  after installing that says which agent was found and opens its page.
- Tested on Windows with Eclipse 2025-12 and 2026-09 (43 integration tests, install, uninstall and reinstall of the
  update-site zip). The plugin is not signed.

The earlier hand-made `v1.0.0-preview.1` to `.4` and `v1.5.0-preview.1` (24 Nov 2026) are outdated; use the newest
`v1.0.0-build.N`.
