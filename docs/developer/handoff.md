# Handoff (5 Dec 2026)

Where the work stands, for whoever picks it up next: a person or a coding agent in a new chat. **This page is the
current state, not a log**: replace sections when they change. Finished work is in the Done table of
[STATUS.md](../../STATUS.md); older versions of this page are in its git history.

**Read before touching code** (the order in [AGENTS.md](../../AGENTS.md)): this page → [STATUS.md](../../STATUS.md) →
[features](../user/features.md) → [feature-to-code map](feature-code-map.md) → the feature's design note and the
[decisions](decisions.md) → [CONTRIBUTING.md](../../CONTRIBUTING.md) → the code. Working with Ayan:
[working agreement](working-agreement.md) and [local commands](local-commands.md).

## 1. Environment

| What | Where / value |
|---|---|
| Repository | GitHub `j2eeexpert2015/agentic-debugger-for-eclipse` (public); Ayan's checkout `C:\All_GitHub_Desktop\agentic-debugger-for-eclipse` (GitHub Desktop, no git commands) |
| Build | Maven + Tycho 5, JDK 25 on Ayan's machine, `maven.compiler.release` 21; always `mvn clean …` |
| Version | One version everywhere: poms `1.0.0-SNAPSHOT`, plugin and feature `1.0.0.qualifier`; releases `v1.0.0-build.N` on every merge into `main` |
| Test Eclipse | `C:\All_Softwares\eclipse` (Eclipse 2025-12 target, bundled JustJ Java 25), started only with `java dev-e2e/DevE2E.java start` |
| Test workspace | `%LOCALAPPDATA%\AgenticDebugger\java-e2e-workspace` (projects `phase-one-debugging`, `spring-boot-debugging`) |
| Bridge port of the test Eclipse | 21766 (`dev-e2e/e2e.properties`, never committed) |
| Copilot | GitHub Copilot for Eclipse 0.22 nightly; models via "Auto" |
| Expected test counts | Unit tests report 108, mcp-server 43, testing 23, eclipse-plugin 157; UI tests 14; `RegressionSuite` 28, 0 failures |
| Platform | Tested on Windows only; Linux and macOS not tested |

## 2. How a delivery is checked

Ayan runs one line per delivery ([local commands](local-commands.md)): unpack the zip, check a marker with `find`,
then the full round (unit tests, UI tests, `RegressionSuite`, build, close the test Eclipse, `install-into`). Before
it: Run → Remove All Breakpoints in the test Eclipse, and exit every Claude Code session. Ayan commits with GitHub
Desktop; the assistant never pushes. Details: [working agreement](working-agreement.md).

## 3. State of `main`

`main` = `0b75092` (3 Dec): Timeline follows in Tabs mode (OPEN-100, confirmed live by Ayan), after the logo inside
Eclipse (OPEN-104), logo and tagline (OPEN-103), documentation by reader (OPEN-102) and README and Apache License 2.0
(OPEN-101). Earlier merges, all checked by Ayan, are in the STATUS rows. The token counts of 3–4 Dec (OPEN-67) were
dropped by Ayan on 4 Dec and never merged.

## 4. In flight

**The conversation from Claude Code hooks (`work/claude-hooks`, OPEN-88, from `main` 0b75092; ADR-010):** your
prompts and replies, the agent's answers and the shell commands it runs appear in the Timeline (mockup
`hooks-mockup-2.html`, agreed 5 Dec 11:26). The hooks are in the header of the eclipse-debugger skill, added by the
plugin when it installs the skill; `ClaudeHookServer` receives them on the port after the bridge; the report is written
again after the last answer. Checked before building with `dev-e2e/HookProbe.java` (5 Dec 12:22). Delivered in
`claude-hooks-1.zip`; next: the full round, then a live run in the test Eclipse (after the install the skill is
updated at the next start; then a new Claude session). Also open: Agent Activity did not turn dark with Eclipse
(3 Dec): first check Preferences → Agentic Debugger → "Look of Agent Activity".

## 5. Next and open decisions

1. **The conversation from Claude Code hooks (OPEN-88): in progress** (see section 4). The old branches
   `work/agent-name-and-tabs` and `work/model-usage` are no longer needed and can be deleted.
2. **Masking and platform review (3 Dec): waiting for Ayan.** Masking checks value names only; proposed fixes are
   listed with Ayan. Platform-specific behaviour is behind `isWindows()`; for Linux and macOS a `.sh` launcher, the
   claude path on macOS and token file permissions are open. Two decisions: whether to mask the user's prompt in
   reports, and whether to add the `.sh` launcher now.
3. **Parked:** hooks and recording the user's follow-up messages (OPEN-88); verify the conclusion with the debugger
   (OPEN-82); Agent Activity in the editor area; signed plugin (OPEN-45); Linux and macOS checks (OPEN-16).
4. **Older open items:** release checks B–E and one Claude trial; Spring Boot acceptance gaps (OPEN-04); Copilot
   measurement and near-miss tool names (OPEN-46, OPEN-57); token and call measurement (OPEN-67, OPEN-68); safe HTTP
   tool for real applications (OPEN-27).
5. **Housekeeping:** README screenshots (`docs/images/` was removed with the broken links); delete or mark the old
   hand-made `v1.5.0-preview.1` release on GitHub; the shaded MCP server jar may need its Apache dependencies' NOTICE
   files.

## 6. Last delivery

`claude-hooks-1.zip` (5 Dec, branch `work/claude-hooks` from `main` 0b75092; OPEN-88): report module
`ClaudeHookEvents` (new), event `hookStep` (`ActivityEvents`, `ActivityStore`), page (`activity-app.js/.css`: steps from
the hooks in `D.msgs`, shown after the calls of their step, Prompt and follow-ups); plugin `ClaudeHookSetup` and
`ClaudeHookServer` (new), `ClaudeIntegration` (skill with hooks, preference), `EclipseBridgeServer.port()`,
`AgentDebugStartup`, `Activator`, `ClaudeCodePreferences` (checkbox); `dev-e2e/HookProbe.java`; tests CH-U1..6,
AA-U16 (report 108), CHS-U1..3, CHR-U1..3 (eclipse-plugin 157); replay `spring-four-pauses-hooks.txt`; docs (features
G14, code map, ADR-010, README privacy, STATUS, counts). Before it: `hook-probe-1.zip` (the probe alone).

## 7. Noticed, not started

- Copilot asks for approval again when the test workspace is started from the desktop shortcut: no `AGENTDEBUG_PORT`,
  so the launcher path differs (port 8765 folder vs `port-21766`). Real users start one way; not a product issue.
- Copilot's tool timeout is shorter than `wait_for_stop`'s longest wait ("MCP error -32001: Request timed out", 28 Nov).
  Idea: wait in shorter slices that answer "still waiting, call again".
- Copilot Agent mode reads our skill files although it cannot use our tools.
- `SessionReportTest` writes report files into the user's home folder; unit tests should use a temporary folder.
- `dev-e2e/e2e.properties.mine` is tracked although `.gitignore` lists it (a copy of the example with Ayan's paths).
- After the project menu **Remove Agentic Debugger Agent**, an empty `.github` folder stays in the project.
- Agent Activity while the approval dialog waits says "Running: Evaluated expression: …"; clearer: "Waiting for your
  answer in Eclipse".
- The report shows the source lines the agent names in `rootCause` even when its sentence is about another line.
- `examples/README.md` has links to documents that were deleted or moved; left unchanged (examples/ rule) until Ayan
  decides.
