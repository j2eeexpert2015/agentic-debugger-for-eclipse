# Features

[README](../../README.md) · [Feature-to-code map](../developer/feature-code-map.md) · [Debugger test evidence](../testing/capabilities.md) · [Status and tracking](../../STATUS.md)

Everything Agentic Debugger for Eclipse IDE does, grouped the way a user meets it: install it, connect an agent, check
the setup, then debug and read what happened. Each feature has a short ID (A1, E3, …). The
[feature-to-code map](../developer/feature-code-map.md) uses the same IDs and says which code and tests
belong to each one.

**Tested on Windows only** (Windows 11, Eclipse 2025-12 and 2026-09, JDK 21 and 25). The "Tested by" column names the
kind of automated test; "manual" means a person checks it ([release checks](../release/release-checks.md)).

| Group | Covers |
|---|---|
| [A. Install, update, uninstall](#a-install-update-uninstall) | Getting the plugin into and out of Eclipse |
| [B. Claude Code setup](#b-claude-code-setup) | Connecting Claude Code |
| [C. GitHub Copilot setup](#c-github-copilot-setup) | Connecting GitHub Copilot for Eclipse |
| [D. Setup check and status bar](#d-setup-check-and-status-bar) | Seeing whether everything is connected |
| [E. MCP server and tools](#e-mcp-server-and-tools) | What the agent can call |
| [F. Debugger](#f-debugger) | What happens in Eclipse when the agent calls a tool |
| [G. Agent Activity](#g-agent-activity) | Watching an investigation live |
| [H. Session report](#h-session-report) | The HTML file each investigation leaves |
| [I. Safety and privacy](#i-safety-and-privacy) | What the plugin never does, and what it protects |

## A. Install, update, uninstall

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| A1 | Online install | Update site `https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/` (GitHub Pages, newest 5 builds). Help → Install New Software. | Install tests, manual |
| A2 | Offline install | Release asset `agentic-debugger-update-site-<version>.zip` with `SHA256SUMS.txt`, installed as an archive. | Install tests (`eclipse-plugin-install-tests-with-test-eclipse`) |
| A3 | License page | The install wizard shows the Apache License 2.0; the user accepts it. | Manual |
| A4 | Releases on every merge | Each merge into `main` publishes a pre-release `v1.0.0-build.N` and refreshes the update site. | GitHub Actions (`release.yml`) |
| A5 | Update | Help → Check for Updates (online) or the newer zip (offline). At the next Eclipse start the plugin refreshes the MCP server jar and the Claude Code skill it put on disk. | Unit (RJ-U, SI-U), manual |
| A6 | Server jar refresh that cannot fail silently | The staged jar is replaced only when its bytes differ; when Claude Code still holds the old jar (Windows file lock), the setup check says so instead of running an old server unnoticed. | Unit (RJ-U, SC-U) |
| A7 | Welcome after installing | At the first Eclipse start after installing, a dialog says which agent was found (Claude Code, Copilot, both, none) and opens that agent's preferences page. It sets nothing up by itself. | UI tests (UI-01) |
| A8 | Uninstall | Remove the Claude Code entry first (Preferences → Claude Code → Remove), then uninstall the plugin in Eclipse. | Install tests (uninstall, reinstall) |

## B. Claude Code setup

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| B1 | Set up / Update / Remove | Preferences → Agentic Debugger → Claude Code. Adds, refreshes or removes **only** the user-scoped `eclipse-debugger` entry through the official `claude mcp` commands; never edits Claude's JSON files or other servers' entries. | Unit (CR-U), UI tests (UI-03, UI-05), manual |
| B2 | Entry that survives updates | On Windows the entry starts the server through a launcher script (`start-mcp-server.cmd`), so an Eclipse or Java update does not break it; an entry pointing at an old path shows "Needs an update" with an **Update** button. | Unit (CP-U, PS-U) |
| B3 | Skill | **Install** copies the optional `eclipse-debugger` skill to `~/.claude/skills/`. Kept current at each Eclipse start; a skill you edited is kept and the new one is put next to it as `SKILL.md.new`. | Unit (SI-U) |
| B4 | Usage on the page | The page shows the investigation running now, or the last one Claude Code finished (kept across Eclipse restarts). | Manual |
| B5 | Other MCP clients | Any client that starts stdio servers can run `java -jar ~/.eclipse-agentdebug/agentic-debugger-mcp.jar`; port 8765 by default, `AGENTDEBUG_PORT` to change it. | Manual |

## C. GitHub Copilot setup

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| C1 | Server offered to Copilot | Copilot for Eclipse (0.22+) finds the server through its extension point and asks the user once to approve it. On Windows the server is started through a launcher, so the approval survives plugin, Eclipse and Java updates. | Unit (CP-U), manual |
| C2 | Agentic Debugger agent, all workspaces | Preferences → GitHub Copilot → Install / Update / Remove writes the custom agent to `~/.copilot/agents`; it then appears in Copilot Chat's mode list. Asks before removing an agent file you changed. | Unit (CA-U) |
| C3 | Agent per project | Project menu → Agentic Debugger → Add / Remove Agentic Debugger Agent for GitHub Copilot (`.github/agents/agentic_debugger.agent.md`). | Unit (CA-U) |
| C4 | Only our agent uses our tools | On by default: only the Agentic Debugger agent may use the debugger tools, and it runs them without asking each time; Copilot's own Ask and Agent modes do not get them. Untick to let every mode use them (Copilot then asks before each). | Unit (CS2-U, CT-U), manual |
| C5 | Skill for Copilot | Installed or removed only on request, from the page or the project menu. | Unit (CS-U) |
| C6 | Copilot Chat follows to the Debug perspective | When Eclipse switches to the Debug perspective for an investigation, Copilot's Chat view is shown there too. | Unit (PP-U) |

## D. Setup check and status bar

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| D1 | Setup check | Preferences → Agentic Debugger: one table for Eclipse (plugin, bridge), the MCP server (staged, starts, offers the agent's tools), Claude Code (entry, skill) and GitHub Copilot (version, approval, launcher, agent, tool isolation). Problems first, numbered, with what to do. Runs when the page opens; **Check again**. | Unit (SC-U), UI tests (UI-02) |
| D2 | Builds in sight | "Checked at … · plugin build … · MCP server build …": the git commit each build was made from (plus "+ changes" for a local build with uncommitted changes). | Unit (BS-U, SC-U) |
| D3 | Copy report | Copies the whole check as text, for an issue. | Manual |
| D4 | Quiet check after start | About 30 s after Eclipse starts, a read-only check; when something used needs fixing, the status bar shows "Agentic Debugger: … to review" (only for agents the user actually uses). | Unit (SC-U, SN-U) |
| D5 | Agent status | While an investigation runs, the status bar shows "Agent (Claude): thinking · 8 s" (orange) or "waiting for a pause" (red) and opens Agent Activity on a click. | Manual |

## E. MCP server and tools

The agent starts the MCP server (stdio). The server forwards each tool call to Eclipse over the bridge (E1). The agent
sees 36 tools; three more exist only in the test Eclipse.

| ID | Feature | Tools | Tested by |
|---|---|---|---|
| E1 | Authenticated local bridge | 127.0.0.1 only, private token in `~/.eclipse-agentdebug`; reads run in parallel, changes one at a time, every command answers within its deadline (`BRIDGE_TIMEOUT`, `BRIDGE_BUSY` instead of hanging). Catalog: CORE-01, CORE-13. | Unit (BR-U, TO-U), integration |
| E2 | Investigations | `begin_debug_investigation` (mode NORMAL or CONTROLLED, the user's request, model, skill), `finish_debug_investigation` (conclusion and optional structured findings), `get_investigation_report`. Catalog: CORE-08. | Unit (TR-U, FA-U), integration |
| E3 | Find what to run | `list_java_applications`, `list_run_configurations`, `list_junit_tests`. Catalog: CORE-02. | Integration (ProgramStartTests) |
| E4 | Start | `start_java_application` (Java or Spring Boot main class), `start_debug_session` (a saved launch configuration), `start_junit_test` (class or method; debug or run), `restart_debug_session`. Catalog: CORE-03. | Integration (ProgramStartTests, SpringBootStartupTests) |
| E5 | Breakpoints | `set_breakpoint`, `set_conditional_breakpoint`, `set_exception_breakpoint`, `set_tracepoint`, `list_breakpoints`, `list_exception_breakpoints`, `remove_breakpoint`, `remove_exception_breakpoint`. Catalog: CORE-04. | Integration (BreakpointTests) |
| E6 | Control and stepping | `control_debug_session` (PAUSE, RESUME, STEP_INTO, STEP_OVER, STEP_RETURN, STOP), `configure_step_filters`. Catalog: CORE-05. | Integration (ExecutionControlTests) |
| E7 | Waiting for a stop | `wait_for_stop`: the next breakpoint, exception, step end or pause, with thread, location, top frames and locals in one call (`wait_for_debug_pause`: older, kept for compatibility). Catalog: CORE-14. | Integration (StopsAndVariablesTests) |
| E8 | Reading state | `get_debug_status`, `get_debug_threads`, `get_stack_frames`, `get_frame_variables`, `expand_frame_variable`, `evaluate_expression`. Catalog: CORE-06. | Integration (StopsAndVariablesTests) |
| E9 | Output and test results | `get_process_output` (beginning and end of long output), `get_junit_results` (per test PASSED/FAILED/ERROR/SKIPPED, message, expected, actual). Catalog: CORE-15. | Unit (OUT-U, JF-U), integration (JUnitResultsTests) |
| E10 | Showing the code | `show_debug_location` opens the source at the stopped line in Eclipse. Catalog: CORE-07. | Integration |
| E11 | Connection and diagnostics | `ping`, `eclipse_ping`, `list_debug_sessions`, `get_bridge_operation` (result of a command that timed out), `get_bridge_diagnostics`. | Integration (AgentEclipseConnectionTests) |
| E12 | Tool annotations | Each tool says whether it only reads or changes something, so a client can auto-approve the read-only ones. | Unit (TS-U) |

Spring Boot HTTP requests: the agent sends them itself (for example with `curl`) while the application runs in the
debugger, and the breakpoints stop in the controller and services. The plugin's own HTTP tools
(`start_fixture_http_request` and two more) are test fixtures, switched on only in the test Eclipse; a tool for real
applications is open item OPEN-27.

## F. Debugger

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| F1 | Java, Spring Boot, JUnit 5 | Plain Java applications, Spring Boot applications (with their existing launch settings) and single JUnit 5 tests, including `@SpringBootTest`. | Integration (RegressionSuite) |
| F2 | Build check before a start | Refuses to start a program whose project is not built, with a message the agent can act on (instead of ClassNotFoundException). | Integration (BuildCheckTests) |
| F3 | Readable values | Numbers, dates, times and UUIDs shown as values, read from fields without running code in the program. | Unit (VT-U) |
| F4 | Breakpoints in generated classes | The agent's line breakpoints are kept out of runtime-generated classes such as Spring proxies (`$$SpringCGLIB$$`), so the program stops only in the real class; the agent is told. | Unit (GS-U) |
| F5 | No blocking dialog | JDT's "Repeated exception occurrence" dialog never stops an agent investigation. Catalog: CORE-16. | Integration |
| F6 | Perspective | By default Eclipse switches to the Debug perspective when an investigation starts, with Debug, Variables and Breakpoints in view (preference). The plugin does not move views around. | Unit (PP-U) |
| F7 | Stop from Eclipse | *Stop investigation & clean up* in Agent Activity ends the running investigation from Eclipse and cleans up like a finish. | Manual |
| F8 | Mistyped investigation IDs | An unknown ID is refused with nothing changed; the agent normally retries. | Unit (TR-U) |

## G. Agent Activity

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| G1 | Own window or docked view | A window of its own above Eclipse (default; Maximize, Minimize, Close) or a docked view (Window → Show View → Agentic Debugger → Agent Activity). Opens by itself when an investigation starts (preference), or from the agent status in the status bar. | UI tests (UI-06a–g) |
| G2 | Live status | Status row with phase colour (thinking, debugging, finished, ended without finish), elapsed time, the agent's name ("the agent (Claude)", "GitHub Copilot"), the user's prompt, model, skill and effort. | Unit (AA-U, AS-U, AN-U) |
| G3 | One page or Tabs | Tabs (default, on Timeline): Timeline, Communication and call log, Runtime sequence, Prompt, Conclusion, Agent details. One page shows them all. While an investigation runs with Follow ticked, the Timeline tab scrolls to its newest step, at any window width. | Unit (AA-U), UI tests (UI-06i) |
| G4 | Timeline | One block per step with times; the current pause blinks; the conclusion at the end. | Unit (AA-U), browser check |
| G5 | Communication and call log | The agent, the MCP server, Eclipse and the program as a diagram, with every tool call (time, direction, tool, duration, result). | Unit (AA-U) |
| G6 | Runtime sequence | Pauses with thread, frames and variables, and the call path the program took. | Unit (SQ-U, FP-U) |
| G7 | Conclusion | The agent's conclusion and its structured findings (root cause, fix, tracked value), marked as the agent's statements, not checked by the debugger. | Unit (FA-U, FP-U) |
| G8 | Replay | After the finish: Play from any moment (drag bar), speed 0.5x to 8x. | Unit (AA-U) |
| G9 | Source links | Class and line links open the source in Eclipse (navigation only). | Manual |
| G10 | Look | Like Eclipse (default), Light or Dark (Preferences → Agentic Debugger). | Unit (LK-U, IL-U) |
| G11 | Open report, Clear | In Eclipse only: open the finished investigation's HTML report; clear the page until the next investigation. | Manual |
| G12 | Build stamp | The bottom line names the plugin and MCP server builds. | Unit (BS-U) |
| G13 | Plugin icon | The Runtime Trace icon on the Agent Activity window (title bar, minimized) and view tab, in Show View, on the project menu "Agentic Debugger" and, as a 32 px image, in Help → About Eclipse IDE. The update-site page shows the logo and the tagline. | UI tests (UI-06h), manual |
| G14 | The conversation (Claude Code) | Your prompts and replies (blue), the agent's answers and the shell commands it runs itself (in the agent's colour, with a SHELL label) appear in the Timeline, after the calls of the step they happened in; the Prompt panel adds the follow-ups. From three Claude Code hooks in the eclipse-debugger skill: only in a conversation that used the skill, only on this computer. The report is written again after the agent's last answer so it holds them too. Switch: Preferences → Agentic Debugger → Claude Code → "Show the conversation…" (on). If Eclipse is closed during such a conversation, Claude Code shows "hook failed" lines. Not for Copilot. | Unit (CH-U, CHS-U, CHR-U, AA-U16) |

## H. Session report

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| H1 | One HTML file per investigation | The same page as Agent Activity (G2–G8, G12), as one self-contained offline file, with a plain-text copy for browsers without JavaScript. | Unit (HW-U, AA-U) |
| H2 | Where and what name | In the project's `debug-reports` folder (otherwise `~/.eclipse-agentdebug/reports`), named `<Application>-v<n>.html`, for example `OrdersApplication-v3.html`. The agent tells you the path. | Unit (RM-U) |
| H3 | Settings | `AGENTDEBUG_REPORT=off` switches reports off; `AGENTDEBUG_REPORT_DIR` sends them to one folder; `AGENTDEBUG_LIVE=off` switches the live Agent Activity events off. | Unit (SR-U) |
| H4 | Never slows the debugger | Events go to the report on a background thread with a bounded queue; a slow or failing writer drops events (counted, shown in the report) instead of blocking the agent. Catalog decision ADR-009. | Unit (RM-U) |
| H5 | Follows the IDE's look | The report opens light or dark like the Eclipse it came from. | Unit (IL-U) |
| H6 | Rebuild from events | For development: a report can be rebuilt from a run's recorded events (`AGENTDEBUG_REPORT_EVENTS=1`) without running the agent again. | Unit (AR-U) |

## I. Safety and privacy

| ID | Feature | What it does | Tested by |
|---|---|---|---|
| I1 | Your breakpoints and launches are never changed | The agent changes only what its investigation created; borrowed launches are not stopped or restarted. Catalog: CORE-08. | Integration (UserResourceSafetyTests, InvestigationIsolationTests) |
| I2 | Cleanup | At the finish (NORMAL mode), when the agent disconnects, after 10 minutes without commands, and of leftovers after an Eclipse restart; the cleanup checks that the JVM really ended. Catalog: CORE-17. | Unit (PO-U, LE-U), integration (AbandonedSessionCleanupTests) |
| I3 | Code the agent runs | Expressions and tracepoints run code in your program; *Ask before running expressions and tracepoints* (off by default) makes Eclipse ask each time. | Unit (EC-U) |
| I4 | Secret-looking values masked | Values whose names look secret (password, token, secret, API key, authorization …) are shown as `******` in Agent Activity and the report; long values are shortened. Other values are not masked: check a report before sharing it. | Unit (SR-U) |
| I5 | Local only | The bridge listens on 127.0.0.1 with a token; the plugin sends nothing over the network and has no AI model of its own. The bridge log records command names only, never arguments or values. | Unit (BR-U) |
