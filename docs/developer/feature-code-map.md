# Feature-to-code map

[Features](../user/features.md) · [Contributing and developer handbook](../../CONTRIBUTING.md) · [Handoff](handoff.md) · [Architecture decisions](decisions.md) · [Status and tracking](../../STATUS.md)

For developers and coding agents: **before changing a feature, find it here.** Each row uses the ID of
[features.md](../user/features.md) and names the code, the settings, the tests and the design notes that belong to
it, and what else has to change with it. The repository is the truth: when a row and the code disagree, fix the row in
the same change.

**Short paths used below**

| Short | Full path |
|---|---|
| `plugin/` | `eclipse-plugin/src/org/learningfromexperience/eclipse/agentdebug/` |
| `plugin-tests/` | `eclipse-plugin/tests/org/learningfromexperience/eclipse/agentdebug/` |
| `mcp/` | `mcp-server/src/main/java/org/learningfromexperience/eclipse/agentdebug/mcp/` (tests: `mcp-server/src/test/...`) |
| `report/` | `report/src/main/java/org/learningfromexperience/agentdebug/report/` (tests: `report/src/test/...`) |
| `e2e/` | `testing/src/test/java/org/learningfromexperience/agentdebug/e2e/` (integration tests) |
| `ui-tests/` | `eclipse-plugin-ui-tests/src/org/learningfromexperience/eclipse/agentdebug/uitests/` |

Test IDs such as `SC-U4` are in each test's `@DisplayName`; `UI-0x` are SWTBot UI tests; integration test classes are
listed in [integration-tests.md](../testing/integration-tests.md).

## 1. Architecture in one page

```
Agent (Claude Code / Copilot)
  │ stdio, MCP
  ▼
MCP server  (mcp-server, shaded jar ~/.eclipse-agentdebug/agentic-debugger-mcp.jar, started by the agent)
  DebugMcpServer ── tools ──► ReportingTools (wraps every tool: report + live events)
  │                              └► SessionReport ─► ReportRecorder (async) ─┬► HtmlReportWriter  → <project>/debug-reports/*.html
  │                                                                          └► ActivityForwarder  → bridge ACTIVITY_EVENT
  │ TCP 127.0.0.1:8765 + token (one line per command)
  ▼
Eclipse plugin  (eclipse-plugin)
  EclipseBridgeServer ─► BridgeDispatcher (READ lane parallel, MUTATE lane ordered, deadlines)
     ├► EclipseAgentOperations (one case per bridge command) ─► JDT debug, launches, breakpoints, JUnit
     │      └► DebugInvestigationPolicy (ownership, cleanup), DebugStopTracker, EvaluationConsent
     └► ACTIVITY_EVENT ─► ActivityStore (report jar) ─► ActivityPanel ─► ActivityWindow / AgentActivityView
  Preferences pages, SetupCheck, Claude/Copilot integration, status bar
```

| Module | Holds |
|---|---|
| `report` | Report events and isolation (ADR-009), the Agent Activity page and HTML report (`ActivityApp` + `activity-app.js/.css`), JSON, redaction, build stamp. Packed into the plugin as `lib/report.jar` and used by the MCP server. |
| `mcp-server` | MCP tools, investigation tracking, session report, live forwarder, tool annotations, test-only HTTP tools. Shaded into one jar that the plugin carries and stages. |
| `eclipse-plugin` | Bridge, all debugger operations, ownership and cleanup, UI (Agent Activity, status bar, preferences, welcome), Claude Code and Copilot integration. |
| `eclipse-feature`, `eclipse-update-site` | The installable feature (license, copyright) and the p2 update site zip. |
| `eclipse-plugin-ui-tests` | SWTBot UI tests (Maven starts its own Eclipse). |
| `testing` | Integration tests (JUnit 5, against the test Eclipse), Claude trial runner and grader. |
| `dev-e2e` | `DevE2E` (prepare, build, install into the test Eclipse), `TestSteps`, `close-test-eclipse.cmd`. |
| `skills/eclipse-debugger` | The optional agent skill (packed into the plugin). |
| `examples/` | Fixture projects the tests are written against. **Never changed** without the owner's approval. |

## 2. Recipes for common changes

**A new MCP tool** (all of these, in one change):
1. `mcp/DebugMcpServer.java`: the tool (name, description, schema) and its bridge command.
2. `mcp/ToolSafety.java`: read-only or not (TS-U tests).
3. `plugin/bridge/BridgeCommands.java`: lane (READ or MUTATE) and deadline; unknown commands are treated as MUTATE.
4. `plugin/debug/EclipseAgentOperations.java`: the `case` for the command.
5. `mcp/SessionReport.java`: the step title and result text in Agent Activity and the report (SR-U tests).
6. `eclipse-plugin/copilot/agentic_debugger.agent.md`: add it to `tools:` (read by `CopilotAgentTools`; the setup check
   reports "tools differ from the agent's" otherwise).
7. `skills/eclipse-debugger/references/eclipse-mcp-tools.md` and, if it changes how to debug, `SKILL.md`.
8. An integration test in `e2e/`, and [features.md](../user/features.md) group E.

**A change to the Agent Activity page or the report:** `report/activity/ActivityApp.java` (model) and
`activity-app.js` / `.css` (drawing; one script for both outputs). Tests `ActivityAppTest` (AA-U) pin the JavaScript
text; check the page in a browser with the recorded runs in `report/src/test/resources/activity-runs/` and
`SampleReports` (writes `docs/samples/`). HTML mockup first, agreed by the owner.

**A new preference:** key in `plugin/ui/PerspectivePolicy.java` (layout and Agent Activity) or the owning class;
control on the page (`ClaudeIntegrationPreferences`, `ClaudeCodePreferences`, `CopilotPreferences`, built with
`PrefUi`); what is enabled when in `plugin/integration/PreferenceStates.java` (PS-U); UI test in
`ui-tests/PreferencesUiTest.java`.

**A new setup-check row:** `plugin/integration/SetupCheck.java` (pure, SC-U), data gathered in
`plugin/ui/SetupCheckRunner.java`; the status-bar note wording in `plugin/ui/StatusNote.java` (SN-U).

## A. Install, update, uninstall

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| A1, A2, A4 | `eclipse-feature/feature.xml`, `eclipse-update-site/` (`category.xml`, `src/assembly/repository.xml`), `.github/workflows/release.yml`, `update-site-pages.yml` (also writes the update-site page with the logo, inline), `release-readiness.yml`, `zip-install-windows.yml` | Install tests: `mvn verify -Drun=eclipse-plugin-install-tests-with-test-eclipse` | [ci.md](../release/ci.md); version `1.0.0.qualifier` in feature, MANIFEST, poms together |
| A3 | `eclipse-feature/feature.xml` (`copyright`, `license`), `LICENSE`, `NOTICE`, `MANIFEST.MF` (`Bundle-License`) | Manual (install wizard) | README "License and trademarks" |
| A5, A6 | `plugin/AgentDebugStartup.java` (refresh at start), `plugin/integration/RuntimeJarInstaller.java` (stage jar when bytes differ, `stagedJarCurrent`, `sameContent`), `plugin/integration/SkillInstaller.java` | RJ-U1..5, SI-U1..4, SC-U (old server row) | Runtime folder `~/.eclipse-agentdebug`; the jar is the shaded `mcp-server` artifact inside the plugin |
| A7 | `plugin/ui/WelcomeDialog.java`, shown from `AgentDebugStartup` | UI-01 | Design: [preferences-pages.md](../design/preferences-pages.md) |
| A8 | Uninstall is Eclipse's own; the Claude entry is removed by B1 | Install tests (uninstall, reinstall) | README "Uninstall" |

## B. Claude Code setup

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| B1 | `plugin/integration/ClaudeIntegration.java` (runs `claude mcp add/get/remove`, user scope, never edits Claude's JSON), `ClaudeRegistration.java` (parses `claude mcp get`), `plugin/ui/ClaudeCodePreferences.java`, `PreferenceStates.java` | CR-U1..9, PS-U, UI-03, UI-05 | ADR in [decisions.md](decisions.md); record file `~/.eclipse-agentdebug/claude-registration.properties` |
| B2 | `plugin/integration/CopilotRegistration.java` (`launcherText`, `writeLauncher`, `runtimeFolder`; shared by Claude and Copilot), `ClaudeIntegration` (Windows: `claude.cmd`, launcher) | CP-U1..7, UI-05 | Windows only today (`isWindows()`); Linux/macOS use `java -jar` |
| B3 | `plugin/integration/SkillInstaller.java`, source `skills/eclipse-debugger/` (packed by `eclipse-plugin/build.properties` / pom) | SI-U1..4 | Skill version in `SKILL.md` header; state file `skill-installed.properties` |
| B4 | `plugin/ui/ClaudeUsage.java` (preference `lastClaudeInvestigation`) | — | — |
| B5 | `EclipseBridgeServer` (port, `AGENTDEBUG_PORT`), README "Registering by hand" | — | — |

## C. GitHub Copilot setup

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| C1 | `plugin/integration/CopilotMcpProvider.java` (extension point `com.microsoft.copilot.eclipse.ui.mcpRegistration` in `plugin.xml`), `CopilotRegistration.java` (JSON, launcher) | CP-U1..7 | [copilot-integration-notes.md](copilot-integration-notes.md): how Copilot finds, approves and starts servers |
| C2 | `plugin/integration/CopilotAgentInstaller.java` (`installForUser`, `removeForUser`, `state`), template `eclipse-plugin/copilot/agentic_debugger.agent.md`, `plugin/ui/CopilotPreferences.java` | CA-U1..10, UI-04 | — |
| C3 | `plugin/ui/AddCopilotAgentHandler.java`, `RemoveCopilotAgentHandler.java`, commands and menu in `plugin.xml` | CA-U | — |
| C4 | `plugin/integration/CopilotIntegration.java` (preference `copilotAgentOnly`), `CopilotSettings.java` + `MiniJson.java` (Copilot's settings), `CopilotAgentTools.java` (reads `tools:` from the template) | CS2-U1..9, CT-U1..4 | A new tool must be added to the template's `tools:` ([recipe](#2-recipes-for-common-changes)); manual check in [release-checks.md](../release/release-checks.md) per Copilot version |
| C5 | `plugin/integration/CopilotSkill.java` | CS-U1..4 | — |
| C6 | `plugin/ui/TerminalCarrier.java`, `PerspectivePolicy.carriedView`, `perspectiveExtensions` in `plugin.xml` | PP-U | — |

## D. Setup check and status bar

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| D1, D3 | `plugin/integration/SetupCheck.java` (pure rows), `plugin/ui/SetupCheckRunner.java` (gathers facts, starts the server once to list its tools), `plugin/ui/ClaudeIntegrationPreferences.java` (group, Check again, Copy report) | SC-U1..13, UI-02 | User-visible text points to `docs/release/release-checks.md`; move both together |
| D2 | `report/BuildStamp.java` (run at `generate-resources` by `exec-maven-plugin` in `report/pom.xml`), `plugin/ui/Builds.java` | BS-U1..5, SC-U13 | Stamp also shown in G12 and printed by the MCP server |
| D4 | `SetupCheckRunner.scheduleQuietCheck` (from `AgentDebugStartup`), `plugin/ui/StatusNote.java`, `AgentStatusControl.java` | SC-U, SN-U1..3 | Only agents in use are counted (OPEN-93) |
| D5 | `plugin/ui/AgentStatusControl.java`, `StatusTrim.java` (E4 bottom trim), `report/activity/AgentName.java` | AN-U1 | Close Eclipse gracefully, or the trim stays in the saved layout |

## E. MCP server and tools

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| E1 | `plugin/bridge/EclipseBridgeServer.java` (port, token `bridge.token`, `PING`), `BridgeDispatcher.java` (lanes, deadlines, `BRIDGE_TIMEOUT`/`BRIDGE_BUSY`), `BridgeCommands.java`, `BridgeLog.java` (`bridge-<port>.log`); MCP side: `mcp/DebugMcpServer.java` (bridge client, read timeouts) | BR-U1..14, TO-U1..3; integration `AgentEclipseConnectionTests` | [decisions.md](decisions.md) ADR-006; env `AGENTDEBUG_BRIDGE_BUSY_WAIT_MS`, `AGENTDEBUG_BRIDGE_ABANDON_MS` |
| E2 | `mcp/DebugMcpServer.java` (`begin_`/`finish_debug_investigation`, `get_investigation_report`), `mcp/InvestigationTracker.java`, `mcp/FinishAnalysis.java`; Eclipse: `BEGIN_INVESTIGATION`, `FINISH_INVESTIGATION` in `EclipseAgentOperations` | TR-U1..7, FA-U1..4, PO-U | ADR-008 |
| E3–E10 | One tool → one bridge command → one `case` in `plugin/debug/EclipseAgentOperations.java`. Breakpoints: `EclipseBreakpointService.java`; sessions: `EclipseDebugService.java`; stops: `DebugStopTracker.java`; output: `TextWindow.java`; JUnit: `JUnitResults.java`, `JUnitFailure.java`; values: `ValueText.java` | OUT-U, JF-U, VT-U; integration `ProgramStartTests`, `BreakpointTests`, `ExecutionControlTests`, `StopsAndVariablesTests`, `JUnitResultsTests`, `SpringBootStartupTests`, `SpringBootHttpTests` | Tool → command names in the table below |
| E11 | `get_bridge_operation` / `get_bridge_diagnostics` → `GET_OPERATION` / `GET_BRIDGE_DIAGNOSTICS` in `BridgeDispatcher` | BR-U | — |
| E12 | `mcp/ToolSafety.java`, `DebugMcpServer.INSTRUCTIONS` | TS-U1..4 | — |
| Test only | `mcp/FixtureHttpTools.java` (`start_`/`get_`/`cancel_fixture_http_request`, `VERIFY_OWNED_FIXTURE_LAUNCH`), `TEST_*` commands in `EclipseAgentOperations` (only with `AGENTDEBUG_E2E=1`) | Integration | Never enabled for users |

**Tool → bridge command**

| Tool | Command | Tool | Command |
|---|---|---|---|
| `begin_debug_investigation` | `BEGIN_INVESTIGATION` | `finish_debug_investigation` | `FINISH_INVESTIGATION` |
| `list_java_applications` | `LIST_JAVA_APPLICATIONS` | `list_run_configurations` | `LIST_RUN_CONFIGURATIONS` |
| `list_junit_tests` | `LIST_JUNIT_TESTS` | `start_junit_test` | `START_JUNIT_TEST` |
| `start_java_application` | `START_JAVA_APPLICATION` | `start_debug_session` | `START_DEBUG` |
| `restart_debug_session` | `RESTART_DEBUG` | `get_junit_results` | `GET_JUNIT_RESULTS` |
| `set_breakpoint` / `list_breakpoints` / `remove_breakpoint` | `SET_BREAKPOINT` / `LIST_BREAKPOINTS` / `REMOVE_BREAKPOINT` | `set_conditional_breakpoint` | `SET_CONDITIONAL_BREAKPOINT` |
| `set_exception_breakpoint` / `list_…` / `remove_…` | `SET_` / `LIST_` / `REMOVE_EXCEPTION_BREAKPOINT(S)` | `set_tracepoint` | `SET_TRACEPOINT` |
| `control_debug_session` | `PAUSE`, `RESUME`, `STEP_INTO`, `STEP_OVER`, `STEP_RETURN`, `CONTROL_DEBUG` | `configure_step_filters` | `SET_STEP_FILTERS` |
| `wait_for_stop` | `WAIT_FOR_STOP` | `get_debug_status` | `GET_DEBUG_STATE` |
| `get_debug_threads` | `GET_THREADS` | `get_stack_frames` | `GET_STACK` |
| `get_frame_variables` | `GET_VARIABLES` | `expand_frame_variable` | `EXPAND_VARIABLE` |
| `evaluate_expression` | `EVALUATE_EXPRESSION` | `get_process_output` | `GET_PROCESS_OUTPUT` |
| `show_debug_location` | `SHOW_DEBUG_LOCATION` | (forwarder) | `ACTIVITY_EVENT` |

## F. Debugger

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| F1 | `EclipseAgentOperations` (launch paths), `plugin/DevelopmentFixture.java` (test fixture import) | `RegressionSuite` (28 tests) | Fixtures in `examples/` |
| F2 | `plugin/debug/BuildCheck.java`; test support `TestWorkspaceFiles.java` | Integration `BuildCheckTests` | — |
| F3 | `plugin/debug/ValueText.java` | VT-U1..3 | — |
| F4 | `plugin/debug/GeneratedClassBreakpointFilter.java`, `plugin/bridge/GeneratedClassSkips.java` | GS-U1..3 | The note also appears in Agent Activity via `SessionReport` |
| F5 | `plugin/debug/ExceptionRecurrencePolicy.java` | Integration | ADR-007 |
| F6 | `plugin/ui/PerspectivePolicy.java` (`autoDebugPerspective`), `AgentDebugUiCoordinator.java`, `ActivityViewOpener.java`, `ActivityViewPlacement.java`, `perspectiveExtensions` in `plugin.xml` | PP-U1..9 | The plugin no longer moves views (OPEN-75) |
| F7 | `ActivityPanel` action `stop` → `EclipseAgentOperations.stopByUser()` | Manual | — |
| F8 | `mcp/InvestigationTracker.java` | TR-U | — |

## G. Agent Activity

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| G1 | `plugin/ui/ActivityWindow.java` (own window, `SWT.MIN`, `park()`, `discard()`), `AgentActivityView.java` (docked), `ActivityPanel.java` (shared content, browser, actions), `plugin.xml` view; preferences `activityViewFloating`, `activityOpenOnStart`, `activityWindowBounds` | UI-06a..g (recorded runs in `eclipse-plugin-ui-tests/src/activity-runs/`) | Edge/WebView2 on Windows: test hook `agentdebug.test.failActivityWindowOnce` |
| G2–G8, G12 | Page: `report/activity/ActivityApp.java` + `activity-app.js` + `activity-app.css`; data: `report/activity/ActivityStore.java`, `report/ActivityEvents.java`; agent name `AgentName.java` (Java) and `agWho()` (JS); older parts still used: `ActivityPage.java` (no-script copy, text view), `FlowPage.java`, `SequencePage.java` | AA-U1..13, AS-U, AP-U, FP-U, SQ-U, AN-U1, AR-U | Same page as the report (H1): every change shows in both. Design: [activity-layout.md](../design/activity-layout.md), [sequence-view.md](../design/sequence-view.md), [flow-report.md](../design/flow-report.md) |
| G7 | Plus `mcp/FinishAnalysis.java` (structured findings) | FA-U | — |
| G3 (follow) | `tlFollow` in `activity-app.js` (Tabs, Timeline tab; keeps its last decisions in `tlLog`); the One page follow is in `draw()` and needs 760 px | AA-U14, UI-06i | UI-06i reads `tlLog` in Eclipse's own browser when it fails |
| G9 | `plugin/ui/SourceOpener.java` (action `open`) | — | Navigation only |
| G10 | `plugin/ui/ActivityLook.java` (preference `activityLook`), `report/IdeLook.java` | LK-U1..7, IL-U1..3 | — |
| G11 | `ActivityPanel` actions `openReport`, Clear | — | Not shown in report files |
| G13 | `plugin/ui/AgentIcons.java` (window icon, freed with the display), `ActivityWindow.create`; icons `eclipse-plugin/icons/agentic-debugger-16.png`, `-32.png` with `@2x` (sources `docs/images/icon-16.svg`, `icon-32.svg`); `plugin.xml` (`icon=` on the view and the project menu); `eclipse-plugin/about.ini` (`featureImage`) with `plugin=` in `eclipse-feature/feature.xml`; `build.properties` packs both | UI-06h | Branding and colours: [branding.md](../design/branding.md). One icon file serves light and dark Eclipse, so the icons use mid-tone colours. Eclipse's view `category` takes no icon |
| G14 | Plugin: `integration/ClaudeHookSetup.java` (hooks added to the skill header, token `~/.eclipse-agentdebug/claude-hooks.token`, port bridge + 1), `ClaudeIntegration.claudeSkillFiles()` / `hooksWanted()` (preference `claudeHooks`), `bridge/ClaudeHookServer.java` (small HTTP reader on 127.0.0.1, rewrites the report after the last answer), started in `AgentDebugStartup`, closed in `Activator`; checkbox on `ui/ClaudeCodePreferences.java`. Report: `activity/ClaudeHookEvents.java` (tie to the investigation, message and shell steps), event `hookStep` (`ActivityEvents.hookStep`, `ActivityStore`), page `activity-app.js` (`hookOf`, `hookRows`, `hookRow`, `hookFollowUps`; build() keeps them in `D.msgs`) and `.hk` styles. Probe: `dev-e2e/HookProbe.java` | CH-U1..6, CHS-U1..3, CHR-U1..3, AA-U16; replay `activity-runs/spring-four-pauses-hooks.txt` | ADR-010; also touch the skill installer when the skill header changes |

## H. Session report

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| H1 | `report/HtmlReportWriter.java`, `ActivityApp.report(...)` | HW-U1..7, AA-U | ADR-009 |
| H2 | `report/ReportFiles.java` (names), `mcp/SessionReport.java` (folder: project `debug-reports`, else `~/.eclipse-agentdebug/reports`) | RM-U9..11, SR-U | README "What you get" |
| H3 | `mcp/SessionReport.java` (`AGENTDEBUG_REPORT`, `AGENTDEBUG_REPORT_DIR`, `AGENTDEBUG_REPORT_PROMPT`, `AGENTDEBUG_LIVE`, `AGENTDEBUG_VERBOSE`), `report/ReportSettings.java`, `ReportRecorders.java` | SR-U | README, features.md H3 |
| H4 | `report/ReportRecorder.java`, `AsyncReportRecorder.java`, `CompositeReportRecorder.java`, `NoOpReportRecorder.java`, `ReportEvent.java`, `DebugReportListener.java`; tool wrapper `mcp/ReportingTools.java`, `mcp/BridgeTrace.java` | RM-U1..8, RM-U11..13 | ADR-009 rules: `record` never blocks or throws |
| H5 | `report/IdeLook.java` | IL-U | — |
| H6 | `report/ReportReplay.java` (`AGENTDEBUG_REPORT_EVENTS=1` writes `<report>.events.jsonl`) | AR-U | [Integration tests](../testing/integration-tests.md) report-replay |

## I. Safety and privacy

| ID | Code and files | Tests | Also touch / notes |
|---|---|---|---|
| I1 | `plugin/debug/DebugInvestigationPolicy.java` (ownership: what an investigation owns), checks in `EclipseAgentOperations`; test support `TestUserResources.java` | PO-U1..10; integration `UserResourceSafetyTests`, `InvestigationIsolationTests` | ADR-005, ADR-008 |
| I2 | `DebugInvestigationPolicy` (finish, lease, restart cleanup; `AGENTDEBUG_INVESTIGATION_LEASE_MINUTES`), `mcp/InvestigationTracker.java` (disconnect) | PO-U, LE-U1..7, TR-U; integration `AbandonedSessionCleanupTests` | ADR-008 |
| I3 | `plugin/debug/EvaluationConsent.java`, `plugin/ui/EvaluationConsentDialog.java` (preference `askBeforeRunningCode`, off by default), `mcp/ToolSafety.java` | EC-U1..8 | — |
| I4 | `report/Redaction.java` (masked names, 300-character cap), used by `mcp/SessionReport.java` | SR-U | Masks by name only: a secret under an ordinary name is not masked |
| I5 | `EclipseBridgeServer` (127.0.0.1, token), `BridgeLog` (names only) | BR-U | On Linux/macOS the token file is not yet restricted to the user (not tested there) |

## Settings in one place

| Kind | Name | Where read |
|---|---|---|
| Eclipse preference (node `org.learningfromexperience.eclipse.agentdebug`) | `autoDebugPerspective`, `activityViewFloating`, `activityOpenOnStart`, `activityWindowBounds`, `activityLook` | `PerspectivePolicy`, `ActivityLook` |
| | `askBeforeRunningCode` | `EvaluationConsentDialog` |
| | `copilotAgentOnly` (+ `copilotIsolatedByPlugin`, `copilotAutoApproveAddedByPlugin`) | `CopilotIntegration` |
| | `lastClaudeInvestigation` | `ClaudeUsage` |
| Environment, MCP server | `AGENTDEBUG_PORT`, `AGENTDEBUG_REPORT`, `AGENTDEBUG_REPORT_DIR`, `AGENTDEBUG_REPORT_PROMPT`, `AGENTDEBUG_REPORT_EVENTS`, `AGENTDEBUG_LIVE`, `AGENTDEBUG_VERBOSE` | `DebugMcpServer`, `SessionReport` |
| Environment, Eclipse | `AGENTDEBUG_PORT`, `AGENTDEBUG_BRIDGE_BUSY_WAIT_MS`, `AGENTDEBUG_BRIDGE_ABANDON_MS`, `AGENTDEBUG_INVESTIGATION_LEASE_MINUTES` | `EclipseBridgeServer`, `BridgeDispatcher`, `DebugInvestigationPolicy` |
| Test Eclipse only | `AGENTDEBUG_E2E=1`, `AGENTDEBUG_FIXTURE_SOURCE` | `EclipseAgentOperations`, `EclipseBridgeServer`, `AgentDebugStartup` |
| Files in `~/.eclipse-agentdebug` | `agentic-debugger-mcp.jar`, `start-mcp-server.cmd` (Windows), `bridge.token`, `bridge-<port>.log`, `claude-registration.properties`, `skill-installed.properties`, `copilot-skill-installed.properties`, `reports/` | `RuntimeJarInstaller`, `CopilotRegistration`, `EclipseBridgeServer`, `BridgeLog`, `ClaudeIntegration`, `SkillInstaller`, `CopilotSkill`, `SessionReport` |
