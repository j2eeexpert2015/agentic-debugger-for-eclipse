# Handoff for a new chat (28 Nov 2026, 20:40 IST)

Read [working-agreement.md](working-agreement.md) first (how we work), then this file (where the work stands), then
[local-commands.md](local-commands.md) (every command Ayan runs, one line each), then
**Status and tracking** in `STATUS.md` (the single list of all items). The repository is the truth; earlier
chats are not. Delivery-by-delivery notes up to 27 Nov 00:30 are in the git history of this file.

## 1. Environment

| What | Where / value |
|---|---|
| Repository (Ayan's checkout) | `C:\All_GitHub_Desktop\agentic-debugger-for-eclipse`, GitHub `j2eeexpert2015/agentic-debugger-for-eclipse` (public) |
| Second machine (sync by push) | `C:\All_GitHub_Desktop_Projects\...` |
| Build | Maven + Tycho 5.0.4, JDK 25 on Ayan's machine, `maven.compiler.release` 21 (README promises JDK 21+) |
| Test Eclipse | `C:\All_Softwares\eclipse` (Eclipse 2025-12 target; bundled JustJ Java 25.0.4) |
| Test workspace | `%LOCALAPPDATA%\AgenticDebugger\java-e2e-workspace` (projects `phase-one-debugging`, `spring-boot-debugging`) |
| Bridge port of the test Eclipse | 21766 (`dev-e2e/e2e.properties`, untracked, never committed) |
| Copilot | GitHub Copilot for Eclipse 0.22 nightly, language server 1.541.0; models via "Auto" (runs used claude-sonnet-5-5) |
| Version | one version everywhere since 28 Nov 11:31 (Ayan): poms `1.0.0-SNAPSHOT`, plugin and feature `1.0.0.qualifier` (before: plugin/feature 1.5.0) |

Modules: `report`, `mcp-server` (shaded jar), `testing` (grader, Claude trial runner, integration tests),
`eclipse-plugin`, `eclipse-feature`, `eclipse-update-site`. Source map: development-workflow.md.

## 2. How tests are run (28 Nov 21:10)

- **Locally, only what the change touches:** `call mvn verify -Drun=<name>`, one of the ten names in
  [local-commands.md](local-commands.md) §3 (each says what is tested, the kind, and which Eclipse it needs). A
  delivery names its line.
- **On GitHub, everything:** every push runs all automated kinds on Windows, Linux and macOS
  (`tests-all-platforms.yml`); a pull request into `main` must pass "CI and release" (Windows). The full local run
  before a merge is no longer needed.
- **Close Eclipse gracefully**, never with `Stop-Process` (the `-with-test-eclipse` runs do it themselves): a killed
  Eclipse does not save its workspace, so breakpoints removed before come back, and the status-bar item added by the
  plugin stays in the saved window layout (28 Nov 10:43-11:00).
- **Remove all breakpoints** in the test Eclipse before a `-with-test-eclipse` run (OPEN-47 guard), until the suite
  cleans the two disposable test projects itself (planned).
- Expected (2 Dec, activity-minimize-1): unit tests report 100, mcp-server 43, testing 23, eclipse-plugin 151; UI tests
  12; `RegressionSuite` 28, 0 failures. A Claude trial only when the delivery says "Trial needed: yes".

## 3. Done recently (all checked by Ayan, details in the STATUS.md rows)

- **OPEN-44** quiet MCP server (slf4j-nop; extra stderr only with `AGENTDEBUG_VERBOSE=1`).
- **OPEN-47** integration tests fail early when breakpoints are left in the test projects.
- **OPEN-48/49** Agent Activity banner colours by phase (thinking orange, debugging red, finished green, ended
  without finish bright yellow; dot and box) and a "Paused in / Last stop Class.method:line" chip.
- **OPEN-52** end-of-run notification popup removed.
- **OPEN-23 GitHub Copilot**, steps 1 to 3 and step 4 (a, e):
  - the plugin offers its MCP server to Copilot (approval dialog), the project menu adds/removes the
    "Agentic Debugger" custom agent (`.github/agents/agentic_debugger.agent.md`), the skill for Copilot on request;
  - (a) no `tools:` line in the agent, decided (exact per-tool names, breaks silently);
  - (e) **Windows launcher** `%USERPROFILE%\.eclipse-agentdebug[\port-N]\start-mcp-server.cmd`: Copilot's JSON names
    only the script, so the approval survives plugin, Eclipse and Java updates. Checked 27 Nov 00:23: one Denied on
    moving to this version, approve, runs work; after a redeploy nothing asked. Linux/macOS still use `java -jar`.
  - Copilot's internals (agent folders, tool keys, approval, process start/stop): `docs/copilot-integration-notes.md`.
  - The Tools page for our agent shows all boxes empty: only the display for an agent without `tools:`; the agent
    gets all tools. No user step.

## 4. In flight (waiting for Ayan)

**A. CI (OPEN-54, OPEN-55) lives on branch `ci/github-actions`** until merged; its own handoff text, `docs/ci.md` and
the CI rows are on that branch (`main` stays for development). State 27 Nov 01:06: unit tests green on Windows JDK 25
and JDK 21; integration tests on a GitHub Windows machine (`integration-windows.yml`, step 2.1) delivered, first run
pending. When merging into `main`: README and this file were changed on both branches (different sections), check them.

**B. Release items (27 Nov).** Checked by Ayan: build, unit tests and regression **27/27** (02:48, with fix1 and
fix2): OPEN-12 done; release checks **A passed** (02:50-02:58): OPEN-58 done. Delivered, waiting: `open-59-chat.zip`
(Copilot's Chat comes along to the Debug perspective, OPEN-59). Still to run: [release-checks.md](release-checks.md)
B, C, D (with D6 for OPEN-59), E, then one Claude trial (tool descriptions and skill changed).

**C. OPEN-23 (d) check: done 27 Nov 01:15-01:37** (details in the README OPEN-23 row). One agent file in
`%USERPROFILE%\.copilot\agents\` is enough: listed once (empty Project column), our tools run, right cause found,
still in the mode list after a restart. The user file is still on Ayan's machine (keep it until (d) is built).

**D. OPEN-60/61 manual checks (27 Nov, 17:00-17:30).** Steps 1-9 passed (Agentic Debugger runs our tools with no
confirmations; Agent and Ask modes use none, also after a restart; Check setup all OK). Step 10A found a bug:
unchecking the box left our server in Copilot's `autoApproveMcpServers` because the plugin had not added that entry
itself (no `copilotAutoApproveAddedByPlugin`), so Agent mode would run our tools unasked (Check setup WARN). Fix in
`open-60-uncheck-fix.zip`: unchecking removes our entry whoever added it; the start-up apply still removes only its own.
Then (17:49 to 18:55): the uncheck fix works (no WARN; Agent Mode tools checked), box on again after a restart all
OK, duplicate warning (page note, Add message, Check setup WARN) works, consent question on asks before
`evaluate_expression` and off runs it at once, Copilot's settings file holds only the intended changes. **Failed:** the
status-bar item draws nothing (neither "check setup" nor "Agent: …" during runs; the quiet check itself logs
"Setup check: WARN"; no error in the console or `.metadata/.log`).

**E. `open-61-fixes.zip` (27 Nov evening):** status bar: width hint for the label and a console trace
("Status bar: ..." with the label's place) to find why nothing shows; `evaluate_expression` and `set_tracepoint`
refuse a missing `allowSideEffects` with "Not run: allowSideEffects must be true ... Call again with
allowSideEffects=true" (was "Explicit consent required", which read like a user refusal; the model hit it in both
runs); Setup check: Claude row without the doubled "Claude Code:", skill row with the installed version and a WARN when
older than the plugin's (SC-U7); short Remove message. Checked here: SetupCheck, CopilotSettings, CopilotAgentTools
tests 20/20 with stand-ins; not compiled here: the UI classes. Next: build, restart, read the "Status bar:" lines.
Result 20:28 (build 115 plugin tests): the trace showed the cause: the status-bar item is sized once from the empty
label and is only **7 px high** (`box {0, 0, 278, 7}`), so the text was drawn but cut to a strip; the tooltip showed the
new skill WARN (0.1.6 installed, 0.1.7 in the plugin). Check setup now shows the skill version and one "Claude Code:".

**F. `open-61-statusbar-height.zip`:** the label's height is set to one line of its font (`heightHint` from the
font metrics), so Eclipse sizes the item tall enough. The trace stays until this is checked.
Result 20:45: still 7 px (`box {0, 0, 278, 7}`): the parent is a status-bar toolbar, and on Windows a toolbar
without buttons is 7 px high whatever its control wants.

**G. `open-61-status-trim.zip`:** the agent status is no longer a `<control>` in a status-bar toolbar (plugin.xml
entry removed) but an E4 tool control of its own in the window's bottom trim (`ui/StatusTrim`, added at start-up
and removed at shutdown so the saved workbench never refers to the plugin); `AgentStatusControl` is created by
Eclipse through `@PostConstruct create(Composite)` (MANIFEST imports `jakarta.annotation`); the window is found by
its shell. Not compiled here (E4 and SWT).
Result 21:00: works (15 px, readable, click opens the preferences); after Configure Claude Code skill 0.1.7 and all
OK (21:49); a run shows green "Agent: finished · 1 min 05 s" (21:57).

**H. `open-59-61-final.zip` (27 Nov 22:05):** Copilot's Chat got a tab group of its own in Debug. Result 22:16:
it split the right side into two narrow columns; Ayan wants it as a normal tab. Also seen: Copilot's own `read_file`
tool crashed once (TypeError in copilot-language-server main.js), the model went on; not ours.

**I. `open-59-chat-tab.zip` (27 Nov 22:20):** own tab group removed (`giveChatItsArea`); the Chat stays a tab next to
Variables, Breakpoints and Expressions, selected after the switch; `AgentDebugUiCoordinator.showDebugViews` no
longer leaves Variables in front of the Chat at the first stop when the Chat tab was showing (Ayan 22:16: Chat
stays in front during the run). Needs a one-time Reset Perspective in Debug (the 22:05 split is saved there).
Result 22:29: Chat is a normal tab and selected after the switch; at the first stop Variables still came forward
(Eclipse's own view management, not our code: in Debug-perspective mode `showDebugViews` is not called).

**J. `open-59-chat-end.zip` (27 Nov 22:40, replaces the unsent-to-test `open-59-chat-front.zip`):** Ayan 22:37 chose
the middle way: no fight with Eclipse at the stops (Variables comes forward as usual; Agent Activity shows the stops);
when the agent's program ends (TERMINATE of the followed launch), the Chat tab is shown once, 0.6 s later, without the
keyboard (`showChat`), so the agent's answer is in view. The `showDebugViews` change from I is undone.
Result 22:50: the Chat tab was not brought back (Variables stayed in front, empty). **K. `open-59-chat-finish.zip`:**
triggered by the investigation's finish instead (`ActivityViewOpener.keepInView`, our own event, then 0.6 s later
`showChat`); the TERMINATE listener is removed.
Result 23:21: still Variables in front after the finish (the Chat came only when clicked ~40 s later). Likely
cause: `getActiveWorkbenchWindow()` is null while the Agent Activity window (its own shell) has the focus.
**L. `open-59-chat-window.zip`:** `showChat` uses the first Eclipse window when none is active and writes what it did
to the console ("Copilot Chat at the finish: ...").
Result 23:47: log "brought to the front", yet Variables was in front afterwards. **Parked (Ayan 23:50).**

**M. `open-59-revert.zip` (27 Nov 23:55):** everything from H to L removed: `AgentDebugUiCoordinator` and
`ActivityViewOpener` back to the committed version, `ActivityViewPlacement` back too (only `modelWindow` and
`modelService` stay package-visible for `StatusTrim`), `TerminalCarrier` unchanged. The Chat carry from
`open-59-chat.zip` stays.

**Open (parked):** Chat in front at the finish; Ayan 23:50: the switch to Debug seems slower than before. In the
23:47 video about 5 s pass between "Running begin_debug_investigation" and the switch; no earlier measurement to
compare. Suspect: carrying the Chat view (an embedded browser) into Debug; test: close the Chat view in Java, run,
and compare.

**N. `open-62-stop-banner.zip` (28 Nov 00:25, includes M):** OPEN-62: Agent Activity "Stop and clean up" (Ayan 00:18:
no cancel once the agent ended its turn) and the banner text min-width (one word per line in a narrow window, seen
00:16). Also (Ayan 00:25, status bar "Agent: thinking · 12 min"): the 10-minute expiry now also ends the
investigation in Agent Activity ("Ended by Eclipse"); before, only the MCP server's finish event did, and Copilot
never sends it. Report tests 57 expected (AP-U14, AS-U10, AS-U11).
Result 00:38: Stop and clean up works.

**O. `open-63-activity-clarity.zip` (28 Nov 01:00):** Follow pauses only on the user's own scrolling; a blinking
"Now:" line at the end of the live flow; plain wording (no-stop timeout, movement only when the line changed,
"called from" with the stack on a click, Preparation one line per kind, quieter badges). Report tests 58 expected,
MCP 38 (SR-U4 title). Later (Ayan 00:53): his mockup `runtime-investigation-v3.html`, a sequence view of the stops,
first for the HTML report; design note to write in `docs/design/` (column width: the live window is ~480 px).

**P. Mockups (28 Nov 01:01-01:15):** `agent-activity-sequence-mockup.html` (v1) and `-v2.html` (Option A, Ayan's
choice: Flow | Sequence | Steps tabs in one view, shared banner, details, warnings, Now line and analysis; thinking
pauses from the gaps between calls; glow). Not in the repo yet; the design note comes before building it.

**Q. `open-64-id-typos.zip` (28 Nov 01:20):** OPEN-64, mistyped investigation IDs corrected by the MCP server
(same first 8 characters, this session's only matching open investigation). MCP tests 39 expected (TR-U7).

**R. `open-62-63-64-all.zip`:** all of tonight's code in one zip (Ayan's request 01:26).

**S. `open-65-sequence-1.zip` (28 Nov 02:00):** OPEN-65 delivery 1, the Sequence tab (design note
`docs/design/sequence-view.md`). Report tests 62 expected (SQ-U1..U4 new). Also in H: status-bar console trace removed; skill warnings say "click Configure Claude Code" (a restart does
not refresh the skill in the test Eclipse: `AGENTDEBUG_FIXTURE_SOURCE` skips the start-up refresh).

**T. Mockups v5-v7 and `open-66-activity-v7.zip` (28 Nov 02:20-02:45):** Ayan 02:16 on the real Sequence tab: request
in its own box, even fonts, "Paused" instead of "Stopped" (the wording is our MCP server's, not the model's), bright
line colours per kind, a colour per class carried into the timeline and Steps rows; 02:24: pause rows as full boxes in
the class colour, show the waiting period; 02:27: cleaner and sharper (v7); 02:31 "go with this". OPEN-66 row in the
README. Report activity tests 40/40 here (expected report module 64 = 62 + SQ-U5 + AP-U15; other modules unchanged).
Not built here: mcp-server (SessionReportTest changed), the plugin, Eclipse. Not yet in the plugin from the mockups:
class colours on the Flow cards and Steps rows, the process strip and shared selection (OPEN-65 delivery 2).
`open-66-activity-v7-fix1.zip` (02:50): Ayan's build 02:43 failed HW-U6 ("REPORT CHECK FAIL  missing: request"):
the report check looked for the old label "Request: ". `ReportReplay.check` and `ClaudeSymptomTrial` now accept any
label that starts with "Request" (new and older reports).
`open-66-activity-v7-fix2.zip` (03:05): one font scale in the live window (Ayan 02:56: variables table and section
headings bigger than the timeline): section headings 11px like the panel headers, table text 12.5px Segoe UI, values
12px code font (`CLEAN_CSS`, `.sqb>h3`); the Sequence diagram is never drawn larger than its own width (one class made
its text about 19px); the waiting text no longer names Spring Boot ("It may still be starting.", Flow and Sequence).
Previews built from the code: `agent-activity-fonts-preview(-dark).html`.

**U. Ideas parked as future items (28 Nov 03:00-03:51), README OPEN-67 and OPEN-68:** measure tool calls and token
counts per investigation (Claude Code telemetry); "calls in between" behind a setting with A/B runs. Not started.
Also discussed, outside this product: a standalone Eclipse "Flow Recorder" plugin (Java agent added at launch, one
sequence diagram per HTTP request, no AI); concept pages `petclinic-flow-find-owners.html`,
`petclinic-flow-add-visit.html`. Closest existing tool: AppMap (IntelliJ, VS Code; no Eclipse plugin found).

**V. Preferences by agent (28 Nov 04:04-04:21), README OPEN-69:** mockups v1-v3, then the full case tables with the
enabled buttons per case in `docs/design/preferences-pages.md`. Not started; to be built carefully, a pure state class
with one unit test per table row first.

**W. `open-69-preferences.zip` (28 Nov 05:10), OPEN-69 built:** `integration/PreferenceStates` (every case and its
enabled buttons, PS-U1..U8), `ClaudeIntegration.registration()`/`installSkill()`/`claudeSkillFolder()`,
`SetupCheck.summary()` (grouped, problems first) and new fix texts pointing to the pages; `ui/PrefUi` (sections),
`ui/ClaudeCodePreferences` (new page, id `...preferences.claude`), `ui/ClaudeIntegrationPreferences` (main page, all
agents), `ui/CopilotPreferences` (rebuilt), `ui/ClaudeUsage` (last Claude Code investigation, stored), plugin.xml,
`ActivityPage.agent` public. Checked here: integration tests 65/65 and report activity tests with the JUnit stand-in;
the UI classes compiled against SWT/JFace stand-ins only. To check in Eclipse: release check F12.
`open-69-preferences-2.zip` (28 Nov 09:50, Ayan 09:37-09:40): setup check in colour (`StyledText`, `SetupCheck.spans`,
PS-U9) and re-run by itself when the page is shown again after a problem, with a line saying so. From now on builds
use `-DskipTests` (Ayan 09:30: all tests before a merge); not yet run in his build: OPEN-66, OPEN-69.

**X. `open-69-preferences-3.zip` (28 Nov 10:30, Ayan 10:00 "proceed"):** setup check runs when the main page opens
(last result at once with its time, `SetupCheckRunner.lastDeepRows/lastDeepAt`), button "Check again";
`SetupCheck.summary` numbered problems first, then "Everything else is fine (N checks)" (PS-U7, PS-U9 rewritten).
Copilot after an approval in the session: `Snapshot.isolatedAtStart` (`CopilotIntegration.isolatedThisSession()`) gives
one amber "Restart Eclipse to finish the Copilot setup." instead of the red row (SC-U8); `CopilotIntegration.watch`
listens to Copilot's `mcpToolsModeStatus`/`mcpToolsStatus` and takes back our own auto-approval (re-added at the next
start). Copilot page: approval line first with "Open Copilot's MCP page" (`PreferenceStates.approval`, PS-U10), box
"Only the Agentic Debugger agent, without asking each time" with the new tooltip, live status
(`PreferenceStates.toolsStatus`, PS-U11). Checked here: integration tests 69/69 with the JUnit stand-in; the pages
compiled against SWT/JFace stand-ins; `SetupCheckRunner` and the watcher not compiled here (Eclipse classes). Open:
whether Copilot honours the withdrawn auto-approval without a restart (F12). Tests not yet run in his build: OPEN-66,
OPEN-69.

**Y. `open-69-preferences-4.zip` (28 Nov 10:40, Ayan 10:23-10:29):** status bar item moved to the left
(`StatusTrim`: before `org.eclipse.ui.StatusLine`, else first); text "⚠ Agentic Debugger: N things to fix", tooltip
lists them (`SetupCheckRunner.problemCount/problemLines`); the warning follows a fix: `SetupCheckRunner.watchSettings`
re-runs the quiet check 2 s after a change to Copilot's settings node or ours, and every minute while a problem shows
(no new Error Log entry for these re-checks). Without Copilot its page shows one line only; main page link "(not
installed)". Not compiled here: `SetupCheckRunner`, `AgentStatusControl`, `StatusTrim` (Eclipse classes). Release
check F13.
`open-69-preferences-5.zip` (28 Nov 11:10): two status-bar items after a killed Eclipse (Ayan 11:00). `StatusTrim`
keeps an existing item instead of removing and re-adding it; `AgentStatusControl` shows one item per window (a second
one stays empty, 0 px). Standard check above: graceful close and the breakpoint step.
`open-69-preferences-7.zip` (28 Nov 11:10; -6 had a compile error in StatusTrim, Ayan 11:04 "I removed them and they are back"): the plugin's breakpoint
list gives each breakpoint's creation time (`createdAt`, from the marker; also visible to agents in
list_breakpoints), and the OPEN-47 guard message shows it ("OrderService:23 (user, created 28 Nov 10:45:12)"), so a
leftover made after the removal can be told from an old one. Automatic clean-up of the test projects waits until the
cause is known.

**AC. OPEN-71 and OPEN-72 (28 Nov 16:30, `open-71-72-1.zip`, Ayan 15:44-15:57):** Claude Code entry on Windows
= `cmd /c <~/.eclipse-agentdebug/start-mcp-server.cmd>` (the Copilot launcher, now written also by
`ClaudeIntegration.refreshBundledRuntime`, configure and Update); `ClaudeRegistration.form/state` (CR-U8, CR-U9) read
the form, the command's existence and Claude's "Status" line; `registration()`, `status()`, `configure()`,
`migrateExisting()` (Update now also rewrites our own stale or direct-Java entry), `remove()` use them;
PreferenceStates OLDER text "⚠ Needs an update". Skill 0.1.8: stop and ask when the tools are missing. UI tests: module
`eclipse-plugin-ui-tests` (eclipse-test-plugin, SWTBot, JUnit 5 limited to `[5,6)`: the first JUnit 5 run with `[5,7)` found "No tests"; JUnit 4 then passed, 28 Nov), root-pom profile `ui-tests` (since 28 Nov 21:10 `-Drun=eclipse-plugin-ui-tests-with-temporary-eclipse`; adds the module and
the SWTBot p2 site, sets skipTests=true for the rest), tests UI-01..05 (UI-05: Needs an update → Update with `CLAUDE_CONFIG_DIR` pointing at target/claude-config, a guard against touching real settings). **Checked by Ayan 28 Nov:** UI tests
pass, first with JUnit 4 (`open-71-72-3.zip`), then JUnit 5 (`open-71-72-4.zip`, 20:06, 5/5); release check **F15
passed** (20:22): installed by Archive into an Eclipse with the old plugin (skill 0.1.7 before), the Claude Code page
showed "⚠ Needs an update", Update, then `claude mcp get eclipse-debugger` showed Command `cmd`, Args
`/c C:\Users\vmadmin\.eclipse-agentdebug\start-mcp-server.cmd`, ✓ Connected; "works as expected". Lesson: the zips are
source; a check in Eclipse needs the build installed (local-commands.md 1a for the test Eclipse, 5a for another).

**AB. Welcome after installing, OPEN-70 (28 Nov 13:40, `open-70-welcome-1.zip`, Ayan 13:08-13:27, mockup
`post-install-welcome-mockup.html`):** `ui/WelcomeDialog` (new; a `MessageDialog` with a custom area for the agent
lines and the bold path), `PreferenceStates.welcome` (PS-U12), `ClaudeIntegration.claudeFound()` (file lookup only),
`AgentDebugStartup.offerFirstRunConfiguration()` shows it and no longer runs the setup or its popups,
`CopilotPreferences` without Copilot: two lines (`PrefUi.withBold`). Not shown in the `DevE2E` test Eclipse (as
before); release check F14 says how to see it again. Not compiled here: `AgentDebugStartup` (Eclipse classes).

**AA. README split (28 Nov 12:30, `readme-split-1.zip`, Ayan 12:12-12:23, after comparing AssistAI, the unofficial
Claude Code plugin and vogella's Eclipse MCP Server):** README.md is now for users only (what it is, install by
update-site URL, Claude Code, Copilot, what you get, updating, troubleshooting, uninstall; two screenshots
`docs/images/agent-activity.png`, `docs/images/report.png`). Moved, unchanged: current plan, implementation and test
status, evidence snapshot, **Status and tracking** → `STATUS.md` (top level, same anchors); developer quickstart,
build and test commands, development workflow, documentation index → `CONTRIBUTING.md`. New `CHANGELOG.md`. Links in
AGENTS.md, the working agreement, this file and docs/ point to STATUS.md / CONTRIBUTING.md. No LICENSE file in the
repository (noticed, not decided).

**Z. CI and release pipeline on `main` (28 Nov 11:40, `ci-release-1.zip`, Ayan 11:21):** the CI work of branch
`ci/github-actions` (made with ChatGPT 27-28 Nov, CI files only) brought into `main`: the five workflows, `docs/ci.md`
(rewritten), `docs/install-from-github-releases.md`, `docs/release-verification-checklist.md`, the update-site pom
version line. Not taken: the README "Get started" section of that branch, its handoff text, and a stray empty file
`tar`. New: `update-site-pages.yml` (published release → composite p2 update site on GitHub Pages,
`https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/`); `release-readiness.yml` renamed "CI and release",
runs on pushes to `main` too, releases are previews (`v1.0.0-preview.N`, pre-release; `-rc.N`, plain `v1.0.0` for the
final one), a release run is never cancelled by a push. One version everywhere (Ayan 11:31): plugin, feature and
update site back to 1.0.0 like the other modules; the early hand-made `v1.5.0-preview.1` stays on the Releases page
but is left out of the update site. Decisions (Ayan 11:21): releases from `main`; release by the Run workflow button (draft, the
owner publishes); install by update-site URL and zip. One-time: Settings → Pages → Source: GitHub Actions. Not run
by the assistant: any workflow (YAML parsed, the composite-site script run locally on sample tags).





## 5. Next, in this order

1. **Branch `ci/open-73-test-names-all-platforms`** (Ayan 21:21, from `main`; branches: `main` + one short-lived
   branch per piece of work, `<kind>/<open-nn>-<what>`, no development or Linux/macOS branches), `ci-cross-platform-3.zip`
   with every change since `main`: test names (`mvn verify -Drun=<name>`), workflow "Tests on Windows, Linux and
   macOS" (work branches: Windows short check; `ci/…` branches, Run workflow button, Sundays: all systems), UI tests in
   "CI and release". Next: Ayan pushes, sends the first run; fix system by system; pull request; `main` ruleset.
2. OPEN-73: Ayan to agree the test plan and pick the new names for `dev-e2e` etc.; rename after the CI work is merged.
3. More SWTBot UI tests (OPEN-72), one per feature, starting with the parts of F12-F14 still done by hand.
4. README screenshots `docs/images/agent-activity.png` and `docs/images/report.png`; LICENSE decision.
5. Pipeline housekeeping: Node 20 action versions; skip the pipeline for docs-only pushes.
6. Older list, still open: release checks B-E and one Claude trial (section 4 B); report location and OPEN-04
   (release must-haves); OPEN-46, OPEN-57; OPEN-65 deliveries 2 and 3; OPEN-67/68 (future); automatic clean-up of
   breakpoints in the test projects once the cause of leftovers is known; later OPEN-45, OPEN-43, OPEN-51, OPEN-53.

## 6. Where the recent code is

| Area | Files |
|---|---|
| Copilot server offer and launcher | `eclipse-plugin/src/.../integration/CopilotMcpProvider.java`, `CopilotRegistration.java` (`json`, `jsonDirect`, `launcherText`, `writeLauncher`, `runtimeFolder`); tests `CopilotRegistrationTest` CP-U1..U7 |
| Copilot agent file | template `eclipse-plugin/copilot/agentic_debugger.agent.md`; `integration/CopilotAgentInstaller.java` (`AGENT_FILE`), `ui/AddCopilotAgentHandler.java`, Remove handler; tests CA-U* |
| Skill for Copilot | `integration/CopilotSkill.java`, preferences page; source `skills/eclipse-debugger/` (v0.1.6) |
| Copilot: only our agent, no confirmations (OPEN-60) | template `eclipse-plugin/copilot/agentic_debugger.agent.md` (user-only lines, `tools:` list); `integration/CopilotAgentTools.java` (reads the list), `CopilotSettings.java` + `MiniJson.java` (Copilot's settings, pure), `CopilotIntegration.java` (applies the preference; called by `CopilotMcpProvider`); `ui/CopilotPreferences.java` (page "GitHub Copilot"); tests CT-U1..U4, CS2-U1..U9 |
| Agent for all workspaces (OPEN-23 d) | `CopilotAgentInstaller.installForUser`, `removeForUser`, `state`; `CopilotPreferences`; tests CA-U9, CA-U10 |
| Setup check (OPEN-61) | `integration/SetupCheck.java` (pure, SC-U1..U6), `ui/SetupCheckRunner.java` (snapshot, quiet check 30 s after start from `AgentDebugStartup`), "Check setup" on `ClaudeIntegrationPreferences`, status note in `AgentStatusControl` |
| Consent before code runs (OPEN-58) | `eclipse-plugin/.../debug/EvaluationConsent.java` (policy, tests EC-U1..U6), `ui/EvaluationConsentDialog.java`, used in `EclipseAgentOperations` (`evaluateExpression`, `setConditionalBreakpoint`, `TEST_SET_CONSENT`); `mcp-server/.../ToolSafety.java` (annotations, TS-U1..U4); `DebugMcpServer.INSTRUCTIONS` |
| Execution-control refusals (OPEN-12) | `EclipseAgentOperations.control`, `thread`, `launch`/`endedLaunch`; tests in `ExecutionControlTests` |
| Agent Activity and report page (OPEN-81) | `report/.../activity/ActivityApp.java`, `activity-app.js`, `activity-app.css`; test `ActivityAppTest`; `eclipse-plugin/.../ui/ActivityPanel.java` |
| Agent Activity banner (old page, fallback) | `report/src/main/java/.../report/activity/ActivityPage.java` (`phase()`, `where()`), `FlowPage.java` (dark CSS), `eclipse-plugin/.../ui/AgentStatusControl.java` |
| Quiet server | `mcp-server/.../DebugMcpServer.java`, `SessionReport.java` (`ENV_VERBOSE`, `verbose(env)`) |
| CI | `.github/workflows/ci.yml`, `integration-windows.yml`, `docs/ci.md` (branch `ci/github-actions` until merged) |

## 7. Last delivery

`readme-and-license-1.zip` (3 Dec, branch `work/readme-and-license` from main a436df7; OPEN-101): Apache License 2.0 (`LICENSE`, `NOTICE`, `feature.xml` `copyright` + `license`, `MANIFEST.MF` `Bundle-License`); README rewritten around the "Tested on Windows only" box (badges, Preview, not affiliated, Requirements, How it works, Privacy and safety, two-step Uninstall, Feedback and issues, License and trademarks; broken images removed); CHANGELOG on `v1.0.0-build.N`. No Java change; the feature change needs the full round and an install to see the license page. OPEN-100 (Timeline follow) is parked and stays off main.

`activity-minimize-1.zip` (2 Dec, branch `work/activity-minimize` from main after `work/agent-name-and-tabs` is merged; OPEN-99): the Agent Activity window gets a minimize button (`SWT.MIN` in `ActivityWindow.create`); `park()` restores a minimized window off-screen when it is closed while kept ready; UI-06g minimizes the window and checks the next investigation restores it. Not compiled here (no Eclipse libraries). Expected: UI tests 12.

`agent-name-and-tabs-1.zip` (2 Dec, branch `work/agent-name-and-tabs` from main after `work/reliability-and-setup` is merged; OPEN-96, OPEN-97, OPEN-98; mockup `agent-name-and-tabs-mockup.html` OK 17:42). OPEN-96: the agent's name in brackets in every text about a running investigation (`agWho`/`agt`/`Agt`/`AgD`/`AGT` in activity-app.js, `AgentName` in Java for the status bar); the "AGENT WORKING" chip keeps its colour key and shows a `label`. OPEN-97: Tabs on Timeline by default and for every new investigation. OPEN-98: builds on the "Checked at" line, durations, tab row wraps, separator-only skip in the variables table, `DevE2E` message, the full round before a commit in working-agreement and local-commands. STATUS: OPEN-91/93/94/95 done; tested-and-merged rows marked done, OPEN-63/65/66 superseded; hook-related port items parked under OPEN-88. Checked here (JUnit stand-in): report tests 92/92 without the parameterized ActivityRunsTest (100 with it), ActivityAppTest also with `\r\n`, SetupCheckTest 13/13; the report in Chrome: opens in Tabs on Timeline, names "the agent (Claude)", no sideways scroll at 620 px, the UI test's end check (FINISHED, 10 calls, Conclusion, replay) unchanged. Not compiled here: `ClaudeIntegrationPreferences`. Expected counts: report 100, eclipse-plugin 151, UI tests 11.

`reliability-and-setup-1.zip` (2 Dec, branch `work/reliability-and-setup` from main after status-note and line-endings are merged; OPEN-91, OPEN-93, OPEN-94, OPEN-95; contains `setup-note-scope-1`, which is not applied separately). OPEN-93 as in `setup-note-scope-1` below. OPEN-91: `ActivityWindow.create` disposes and forgets a window whose browser could not be made (`discard`), so the next opening makes a new one; UI-06f (system property `agentdebug.test.failActivityWindowOnce`). OPEN-94: quiet setup check WARN when the staged MCP jar differs from the plugin's (Claude Code users only; the full check already reports it in Claude Code's row). OPEN-95: build stamp (`BuildStamp`, report module, run at `generate-resources`), shown in the setup check, under the Agent Activity page and the HTML report (plugin build via `ideBuild` in the live-event answer), and on the console. Checked here (JUnit stand-in): report tests 90/90 without the parameterized ActivityRunsTest (98 with it), SetupCheckTest 12/12, RuntimeJarInstallerTest 5/5; BuildStamp against real git repositories (index versions 3 and 4, packed refs, detached HEAD, a changed and a touched file); the report with the line in Chrome, light, dark and Tabs. Not compiled here (no Eclipse libraries): `ActivityWindow`, `ActivityPanel`, `ActivityLook`, `Builds`, `SetupCheckRunner`, `AgentDebugStartup`, `ClaudeIntegration`, the UI test. Expected counts: report 98, eclipse-plugin 150, UI tests 11.

`setup-note-scope-1.zip` (2 Dec 10:05, branch `work/setup-note-scope` from main after the status-note and line-endings commits are merged; OPEN-93): `SetupCheck.rows`: `copilotInUse` = Copilot installed and our agent installed (the approval decision no longer counts); `copilotRows` ends by turning every Copilot WARN into INFO ("… Only needed if you use our Copilot agent.") when no agent is installed, FAIL rows kept; the untested-version row is INFO. Checked here: SetupCheckTest 10/10 (JUnit stand-in), and the two new tests fail on the old `SetupCheck`. To check by Ayan: Copilot Denied, no agent: no note after start, none after Preferences > Check setup.

`status-note-1.zip` (1 Dec 23:58, branch `work/status-note` from main after `work/line-endings` is merged; OPEN-92): the status bar's setup note without the warning sign: a small amber dot (`dot` label in `AgentStatusControl`, colour from `StatusNote.dotColour`, chosen by the bar's background with `ActivityLook.darkColour`), then `StatusNote.text` ("Agentic Debugger: N setup item(s) to review") in the bar's own colour; tooltip from `StatusNote.tooltip`. The dot is excluded from the layout when no note shows, so the run status ("● Agent: …") sits where it did. Look only: which problems count is unchanged. Checked here: StatusNoteTest 3/3 (JUnit stand-in); `AgentStatusControl` not compiled here (needs SWT): Ayan's build compiles it. To check by Ayan: the note in light and dark Eclipse.

`line-endings-2.zip` (1 Dec 23:50, rebuilt on main after the no-storage change; replaces line-endings-1; branch `work/line-endings` from main; OPEN-90): new `.gitattributes` (`* text=auto eol=lf`, `.cmd`/`.bat` `eol=crlf`) so every checkout, local, Windows CI and Ubuntu release, has the same files; working-agreement §3 gets the delivery rules learned on 1 Dec (the command unpacks the zip and checks a marker, `clean` after unpacking, one version per zip, check source/build/installed copy before any theory, exit claude before Eclipse starts, tests independent of line endings) and §4 uses `install-into` instead of `deploy`. No code changes. Checked on repo copies (status clean, fresh clones clean); see the OPEN-90 row.

`agent-view-tabs-no-storage-1.zip` (1 Dec 22:05, branch `work/agent-view-tabs`, on top of -1 and the CI fix): GitHub Actions Stage 2b (UI tests, Windows runner) failed UI-06a..e twice: `Could not prepare the Agent Activity window: SWTException: Waiting for Edge operation to terminate timed out` 5 s after start, then "no Agent Activity page loaded". Earlier branches passed Stage 2b; Ayan's machine passes 10/10 with the new page. The only new thing the page does at load is read the One page | Tabs choice from browser storage (`localStorage`, not used by the old page). Removed: the page no longer reads or writes browser storage, every load starts on One page. AA-U11 checks there is no `localStorage`. Checked here: ActivityAppTest 11/11 with `\n` and `\r\n`, HtmlReportWriterTest 7/7, tabs work in Chrome. Proof is the next Stage 2b run. The window that stays blank after a failed Edge start remains OPEN-91.

`agent-view-tabs-1.zip` (1 Dec 16:55, branch `work/agent-view-tabs` from main after `work/theme-and-timeline` is merged; OPEN-89): Agent View tabs in Agent Activity and the HTML report (Ayan 16:30-16:50, try-outs `DebuggingDemoApplication-v3-TABS.html` 1-4). A bar under the status bar: **One page | Tabs**. One page (default) is the OPEN-87 page unchanged. Tabs: Timeline, Communication and call log, Runtime sequence, Prompt, Conclusion, Agent details; one section at a time, full width (no 1100 px cap, Ayan 16:39), Communication and call log side by side (diagram 760 px on the left, sticky; Ayan 16:46). Nothing is drawn twice: CSS classes on the body (`av`, `av-<tab>`) choose the section. `activity-app.js` is now the IntelliJ copy's (same base, plus md tables/code, FAILED/INFO, `isIJ()` wording for RECORDED models only, the fixed "Go to the Conclusion" text) with its mockup code removed and the tabs added at the end; the start-up `adUpdate`/`draw` call moved to the last line so `draw()` finds the tab list. Test AA-U11. Checked here: ActivityAppTest 11/11 and HtmlReportWriterTest 7/7 (JUnit stand-in, Maven Central not reachable from the sandbox); in Chrome every tab, both conclusion jumps, the remembered choice, dark, 600/1000/1100/1600/1920 px, replay, no script errors. To check by Ayan: the live view in Eclipse (Edge WebView2), both views.

`agent-view-tabs-ci-fix-1.zip` (1 Dec 20:35, same branch): GitHub Actions (Windows runner) failed AA-U11 "the six tabs, in order": with no `.gitattributes` the runner checks `activity-app.js` out with `\r\n`, and that check spans a line break. AA-U11 now compares the page with `\r\n` turned into `\n`. Checked here with both `\n` and `\r\n` files: ActivityAppTest 11/11. Ayan's local run and the live view were fine (report v3 18:30 with tabs).

Results of `theme-and-timeline-2` (Ayan, 1 Dec): Eclipse Dark → Agent Activity dark, Preferences on Like Eclipse;
Eclipse Light (restart) → light (recording 13:43-13:50). Full local run 14:19 green: unit tests, UI 10/10,
RegressionSuite 28/28, FullSuite, install test (install/uninstall/reinstall PASS, then 28/28), Claude trial boot-quote
VERDICT PASS and REPORT CHECK PASS ($0.20). Eclipse build 1.0.0.202612010846. Parked the same day: recording the
user's follow-up messages and the agent's questions (OPEN-88; project doc `parked-items.md`).

`theme-and-timeline-2.zip` (1 Dec 13:35, same branch `work/theme-and-timeline`, replaces -1): Ayan's runs 11:42 (light
Eclipse: layout right, report light) and 13:24 (Eclipse Dark theme, Agent Activity still light): Preferences showed
"Light" selected, saved by an old click on the page's button under the old key `activityTheme`. Fixes: the choice now
has a new key `activityLook` (`PerspectivePolicy.ACTIVITY_THEME`), so old clicks are not read; Like Eclipse also reads
Eclipse's theme engine preference (`org.eclipse.e4.ui.css.swt.theme/themeid`, dark when it names a dark theme) besides
the window colour; either saying dark is enough. Tests LK-U5, LK-U6.

`theme-and-timeline-1.zip` (1 Dec 11:15, branch `work/theme-and-timeline` from main after the spring-proxy PR; the theme
delivery below and this layout in one zip, Ayan 11:12; replaces `follow-eclipse-theme-1` and `timeline-layout-1..3`), layout part:
Agent Activity and the HTML report, layout (Ayan 09:39-10:58; IntelliJ tab video, mockups `report-layout-mockup.html`,
`tool-calls-in-timeline-mockup.html`, try-outs `DebuggingDemoApplication-v2-NEW-timeline-1..4.html`). (1) One box
**Timeline** on the left ("what the agent asked and what the program did, step by step"): each step (Preparation, each
pause, Program ended) holds the calls made in it, folded by its "N calls" chip; By step | All calls (the flat list of
before). The separate All tool calls box and the Debugging/Timeline double heading are gone; the rows stay in `#tcb`.
(2) Left column: prompt, Agent details, Timeline; right column: the Conclusion on top once the run ends (the Timeline
ends with "Go to the Conclusion"), Runtime sequence, then Agent and debugger with its call log (Ayan 11:07; try-out `-6`). (3) Every section folds
(Timeline and Call log added); Runtime sequence and the new **Agent details** section (agent, model,
skill, effort, under the prompt; folded it says them in one line) start folded (Ayan 11:03; try-out `-5`). (4) No small scroll bars: every section takes the height it needs and the page scrolls;
the status bar is sticky (the 440 px call log of `spring-proxy-and-latest-row-3` is undone, Ayan 10:58). (5) Two
columns from 760 px (was 880; an IntelliJ editor tab was 850 px and got one 2,566 px column); below, one column in
reading order. (6) Agent box only as tall as its card; call-log labels fit DEBUGGER; badge, time and duration columns
sized. Tests AA-U8 (rewritten), AA-U10. Ayan's open choices left as proposed: Runtime sequence first also live,
finished steps open.

Theme part of `theme-and-timeline-1.zip` (first delivered alone as `follow-eclipse-theme-1.zip`, 1 Dec 10:30):
Agent Activity and the HTML report follow Eclipse's light or dark look (Ayan 09:52/10:10; mockup
`follow-eclipse-theme-mockup.html`, the report part included, not a follow-up). `ActivityLook` (plugin, ui): choice
Like Eclipse (default, also nothing stored) / Light / Dark in Preferences > Agentic Debugger > While an agent debugs;
Like Eclipse = the background of Eclipse's workbench window darker than half brightness, light when unknown; no theme
names. The page follows within a second without loading again (`adLook` in `activity-app.js`); its button sets Light
or Dark. The bridge adds `"ideLook"` to its answer to each `ACTIVITY_EVENT`; the MCP server's `ActivityForwarder`
keeps it in `IdeLook` (report module) and `HtmlReportWriter` writes the report in that look (light when nothing was
said: older plugin, live events off). Look worked out at Eclipse start too. Tests LK-U1..U4, IL-U1..U2, HW-U7, AA-U9,
AF-U5; UI test UI-0x now expects the answer with `ideLook`. Manual check D7 in `release-checks.md`. Not verified here:
whether every theme colours the workbench window (Eclipse's Dark theme does); D7 checks it.

`spring-proxy-and-latest-row-4.zip` (1 Dec 02:05, same branch, replaces -3): Ayan's run with Claude 01:57
(`DebuggingDemoApplication-v1.html`): no dialog, stops at `ConfirmationService:33`, the 440 px call log in place. Two
skips were reported: `ConfirmationService$$SpringCGLIB$$0` and the class Java makes at runtime for a lambda of
`ConfirmationService` (`...ConfirmationService$$Lambda.0x0000000091a8eef8`; also correctly kept out: it has no line
numbers, the lambda's code is in `ConfirmationService` itself). The report showed that one as only `0x0000000091a8eef8`:
`SessionReport.withSkipped` cut the name at the last dot. Now it cuts the real class's package (`ConfirmationService$$Lambda.0x...`).
Test SR-U20.

`spring-proxy-and-latest-row-3.zip` (1 Dec 01:20, same branch, replaces -2): -2's `RegressionSuite` 28/28 green
(00:54); Ayan's order-confirmation run with Claude: no dialog, first pause `ConfirmationService:35`. He found the Call log
showed only 2 or 3 entries (220 px, no scroll bar of its own, since 30 Nov 16:00). Now (mockup `call-log-height-mockup.html`,
Ayan OK 01:14): at most 440 px with its own scroll bar; it follows the newest entry while the reader is at the bottom,
stays where the reader scrolled otherwise, keeps the current entry in view in a replay (existing code in `draw()`);
"Show all" opens it to full length. `activity-app.js` `lgFit` no longer cuts a window of whole entries (`LG_MAX`
removed); `activity-app.css` (end) the 440 px rule. Test AA-U8. The Debugging timeline is unchanged.

`spring-proxy-and-latest-row-2.zip` (1 Dec, on main after #4, branch `work/spring-proxy-breakpoints`, replaces -1): Ayan's
run of -1 00:39 (fresh test workspace): unit and UI green, `RegressionSuite` 23 of 28. All five failures were starts of
`OrdersApplication`: "The bean 'fixtureClock' ... could not be registered. A bean with that name has already been
defined ... overriding is disabled". Cause: the class `FixtureClock` is itself a bean named `fixtureClock`, and its
`@Bean` method was also named `fixtureClock`, so Spring saw two beans with one name and the application did not start
(it was not a second copy on the classpath). Fix: the method is now `orderClock()`; test and docs follow.

`spring-proxy-and-latest-row-1.zip` (30 Nov 22:55, one branch `work/spring-proxy-breakpoints`, one PR; replaces
`breakpoint-filter-3` + `latest-row-1`, whose separate use failed to compile 22:31 because `-3` was not applied):
All tool calls marks the latest row, live only (Ayan 19:20; mockup `all-tool-calls-latest-row-mockup.html`, OK 22:26).
`activity-app.js` `calls()`: class `live` on the running call, `last` on the newest row when nothing runs; neither in a
report, a finished investigation or a replay. `activity-app.css` (end): the `live` row glows and its RUNNING badge
blinks every 1.6 s (same clock phase as the other live markers), `last` is a steady light-blue row with a blue edge;
"Animation" unticked stops the glow. Test AA-U7.

Before that: `breakpoint-filter-3.zip` (30 Nov 22:30, on main after #4 `Clarify online and offline installation`, branch
`work/spring-proxy-breakpoints`): -2's run 22:09: unit and UI green, `RegressionSuite` 27 of 28; only the new test
failed ("No reply named the generated class ... []"): Spring 6.2.4+ makes no CGLIB subclass for a `@Configuration`
without `@Bean` methods, so `OrdersApplication` never had one. New test-fixture class `FixtureClock` (`@Configuration`
+ `@Bean Clock`, Ayan OK 22:20 to change `examples/` for this); the test now stops in `FixtureClock.orderClock`
while Spring starts, resumes, waits for Tomcat and checks the skip in every reply (also `SET_BREAKPOINT`,
`START_JAVA_APPLICATION`, `WAIT_FOR_STOP`).

`breakpoint-filter-2.zip` (30 Nov 21:50): Ayan's run of -1 21:33: unit tests all green (83/41/135/23), UI-06a..e
"Connection refused" (5 errors). Cause: the filter was registered in `earlyStartup`, which loaded Eclipse's Java debugger
before the bridge job was scheduled, so the bridge started later; and UI-06 read the token file left in
`target/home` by an earlier run and connected before the bridge was up. Fix: registration moved into the startup job,
right after the bridge starts; `AgentActivityUiTest.token()` now waits until the bridge's port answers.

`breakpoint-filter-1.zip` (30 Nov 19:50, OPEN-85, includes `readme-install-1`; not built or run here): the agent's
breakpoints are kept out of classes generated at runtime (Spring proxies such as `ConfirmationService$$SpringCGLIB$$0`),
which have no line numbers and made Eclipse open its modal "Unable to install breakpoint" dialog, holding up the debugger
(order-confirmation run v2 hung 18 min). New `debug/GeneratedClassBreakpointFilter` (JDT breakpoint listener, registered
in `AgentDebugStartup`) and `bridge/GeneratedClassSkips` (name rule, pending skips, the note added by `BridgeDispatcher`
to the next reply of an agent command). `SessionReport.withSkipped` writes one reader line (`ReportEvent.SKIPPED_GENERATED`);
`activity-app.js` shows it under the breakpoints in Preparation and under the call in All tool calls (`skipsOf`,
`skipNote`; style `.list li .skip`). Tests GS-U1..U3, SR-U19, AA-U6, debugger test
`SpringBootStartupTests#generatedSubclassSkipped`. Not in it yet: the glowing running row in All tool calls (Ayan 19:20;
mockup first).

Before that: `readme-install-1.zip` (30 Nov 18:20, docs only, no build or test change): README **Install** split into *Online* and
*Offline* (zip from Releases → Add → Archive; no Check for Updates for a zip install; certutil check), the trust step
spelled out (Trust Selected), Updating names both ways, two Troubleshooting rows (update site blocked; *Source code
(zip)* picked). `docs/install-from-github-releases.md`: release names `v1.0.0-build.N` (was `-preview.N`), zip updates
not found by Check for Updates. STATUS OPEN-45: signing decision (unsigned now, PGP when public).

Before that: `activity-app-24.zip` (30 Nov 16:30, replaces -23, includes everything since the CI branch). From Ayan's 30 Nov
mockup rounds (15:44-16:11, `end-notice-and-call-log-mockup.html`, `agent-activity-mockup-r3.html`):
- End notice: OK instead of Close (closes only the card); coloured header; took / tool calls / pauses; root cause as a
  link that opens the file; cleanup as chips; the report file with Open and Copy path (new model field `reportPath`,
  live only; new action `copyReportPath` in `ActivityPanel`, SWT clipboard).
- Call log: twice its old visible height (220 px), no scroll bar of its own, whole entries only, "Show all N";
  hop lines as sender chip -> receiver chip + message (class `hps` kept, so UI-06 still counts them).
- Messages: the pill by default; checkbox "Messages as dots" (off) shows a dot on the wire and the text under the diagram.
- All tool calls grows to the bottom of the agent diagram; Debugging keeps at least 40 % of the column.
- One chip "Agent | Claude Code 2.1.332" (Version chip removed); legend "Colour = sender:" on one line; plugin status
  "Waiting" (tooltip says for a stop).
- Dark theme: only the diagram boxes (grey border, coloured left edge, no shadow, calmer glow); sender chips with dark text.
- Window: first place already bottom left since 30 Nov 00:05 (`PerspectivePolicy.floatingBounds`); unchanged.
- Tests: AA-U5 (reportPath live only), AA-U4 (copyReportPath), UI-06 checks the OK button. Not compiled here:
  `ActivityPanel` (Eclipse).

`activity-app-23.zip` (30 Nov 13:55, replaces -22, includes everything since the CI branch). Agent Activity and the
report, from Ayan's 30 Nov mockups (11:10-13:31):
- Layout: left = All tool calls (grows to the middle of the agent diagram, at most half the column, then scrolls;
  "Show all") then Debugging; right = prompt (2 lines, "show all"), agent chips (first chip "Agent | Claude Code",
  "REPORTED BY THE AGENT" removed), Agent and debugger, Runtime sequence. Wide window: the page never scrolls, each
  column does; Follow never moves the page in a small window.
- Diagram: style A (dashed sides, white cards with a coloured left edge), status beside each title, the "not visible
  to the debugger" line removed, agent colour pink (#db2777 light, #f472b6 dark; was purple).
- Message flow: one hop at a time, in the colour of the box that sends it, tag (REQUEST/ANSWER/EVENT + link), what it
  is and details in brackets; answers go back hop by hop; MCP client glows while the agent thinks. Each call-log row
  lists its hops.
- End notice: when the investigation ends while the window is open, the page blurs and a card says Completed (root
  cause), Stopped by you (cleanup), or Ended (why). Once per investigation; never in a report.
- Backend: the MCP server adds "Bridge: <command>" (what it sent) and "TargetVM: used" (Eclipse's bridge marks a
  command that launched, ended, read or controlled the program's JVM: TargetVmUse, "targetVm":true, removed again
  before the agent sees the reply) to each step's technical lines; the diagram uses them. Older reports: tool name on
  hop 2 and the old guess for the VM hop.
- Tests: SR-U18 (MCP), BR-U14 (plugin), UI-06a..e also check the end notice and the call-log hops.
Checked here: report tests 40/40 (activity), SR 18/18, BR 14/14, the UI-06 page scripts on all five runs at two widths
in Chrome; the plugin's EclipseAgentOperations and the MCP server's DebugMcpServer/ReportingTools were not compiled here
(need Eclipse and the MCP SDK). Not included: the GitHub 2026-09 workflow fixes (no answer yet).

`activity-app-22.zip` (30 Nov 10:30, replaces -21, includes everything since the CI branch): Ayan's local round
10:11-10:20 on -21: report tests 81/81; UI tests 10 run, **UI-06a..e all skipped** (about 15 s each), UI-01..05 pass;
debugger tests 26/27 (`BreakpointTests.conditionalStopsOnlyOnMatch` stopped at orderId 1000, not 1057; code it
exercises unchanged since 27/27, to be re-run alone). Cause of the skips: the test looked for the page with SWTBot's
finder, which searches only the active window, and Agent Activity opens without taking the keyboard; it found no
browser and took that for "no embedded browser". `AgentActivityUiTest`: browsers are now collected from every
window (`Display.getShells()`, recursively); it skips only when the Agent Activity title says "no embedded browser",
otherwise it fails and lists the open windows. Compiled here against stubs; not run in Eclipse.

`activity-app-21.zip` (30 Nov 09:50, replaces -20, includes everything since the CI branch): Ayan: "simulate this
kind of scenario … and also the scenarios where this does not happen". Five recorded runs as event files (one
base64url event per line, as the MCP server sends them, plus the steps they must give): `spring-parallel-and-timeout`
(v2, 03:36), `spring-wait-ends-program-ended` (v2 with "Program ended"), `java-orderbatch`, `spring-four-pauses` (demo
v1), `spring-one-pause` (v3); in `report/src/test/resources/activity-runs/` and `eclipse-plugin-ui-tests/src/activity-runs/`
(same files). Report `ActivityRunsTest`: AR-U1 every run gives each call once, in order, with its status and title,
nothing left running, a start for every step in the model after every event; AR-U2 the wait keeps its own result;
AR-U3 the parallel reads get their own results. UI test `AgentActivityUiTest` UI-06a..e: the events through the bridge
(port 21799) into the real Agent Activity page; after each event the page is drawn and must show the right steps and
running calls; at the end FINISHED, one row per call, the Conclusion, every replay step and back, and the Timeline's
wait / "Program ended" lines counted. Checked here: AR-U1..U3 8/8 and ActivityStore/App tests pass, and 3 of 8 fail on
the old store; the UI-06 page scripts run in Chrome on all five runs at two widths pass, and on the old script the two
crash runs fail at the wait's result (event 14, "reading '0'"); the UI test compiles against stubs only, not run in
Eclipse here. No product code changed since -20.

`activity-app-20.zip` (30 Nov 04:30, replaces -19, includes `ci-auto-release-1` and everything since the CI branch),
Ayan's Spring Boot run 03:36 (DebuggingDemoApplication-v2): the page crashed ("reading '0'") on a wait_for_stop that
ended without a pause (also on "Program ended"), so Agent Activity stayed at 0:31 under FINISHED and the report's replay
ended at 0:00. `activity-app.js`: a wait without a pause is one Timeline line (with the resume after it); a failed resume
reads "Resume refused"; a step without a start takes end minus duration; the root-cause mark goes to the last pause
inside the agent's lines (else the nearest within 15); pill as wide as its text; source keeps relative indentation.
`ActivityStore`: a result completes the newest running step of the same kind and title, else same kind, else any, in
place (parallel calls); every step still running is closed at the end (the agent's cleanup as OK). Tests AS-U12..U14.
Checked here: report tests 62 (+ the 2 classes the local stub cannot run); a harness on 4 real reports (OrderBatch,
demo v1, Spring v2, v3) + a program-ended variant, report and live, 2 widths, every replay step, popups, folds, theme,
and 34 live states call by call: no script errors; the old script crashes on v2, program-ended and the live states.

`ci-auto-release-1.zip` (30 Nov 03:10, includes everything since the CI branch): OPEN-83, the simple CI/CD agreed 30 Nov:
"Windows tests" on every push to a work branch (required check "All Windows tests passed", docs-only skipped),
auto-merge, `release.yml` releases every merge into main (pre-release, tag `v<version>-build.<N>`) and rebuilds the
update site; Linux/macOS only by hand. Order: merge `ci/open-73…` into main first, then this zip on `work/ci-auto-release`,
then the settings (docs/ci.md "One-time setup"). Local round 30 Nov 02:15-02:29 green (unit 70/39/131/23, UI 5,
debugger 27, install 27).

`activity-app-18.zip` (30 Nov 02:50, replaces -17; code as -17): OPEN-82 recorded (STATUS.md row,
[design/verify-conclusion.md](design/verify-conclusion.md), design README row): verify the agent's conclusion and later
the fix with the debugger; scenarios plain Java (OrderBatchApplication) and Spring Boot (quote service); mockups only.

`activity-app-17.zip` (30 Nov 02:15, replaces -16): -16 did not help (white window again 02:03 on -16; the page
likely loads but Edge does not draw it in a window created hidden). The prepared window is no longer hidden: it is
created visible and parked off-screen (`ActivityWindow.park`, x/y -32000), moved into place by `open()`, parked again
on close while kept ready; `remember()` ignores parked moves. `ActivityPanel.reload()` also toggles the browser's
visibility and re-lays out before loading. Plugin code not compiled here; trial needed.

`activity-app-16.zip` (30 Nov 02:05, replaces -15), Ayan's trial 01:56: the Agent Activity window was white (page
never shown) after an investigation. `ActivityPanel`: if the page is not ready about 3 s while visible it is loaded
again (before, it waited for ever), new `reload()`; `ActivityWindow.open`: a window that was hidden (prepared at
start, or closed while kept ready) reloads its page when shown. Cause not confirmed; plugin code not compiled here.

`activity-app-15.zip` (30 Nov 01:30, replaces -14): FINISHED shows only the badge (no sentence); the Conclusion
starts open again; each status has its own colour (`CHIPC`: STARTED indigo, SETTING UP teal, STARTING sky, WAITING
amber, PAUSED red, RESUMING cyan, AGENT WORKING violet, WORKING blue, FINISHING lime, FINISHED green, STOPPED slate,
ENDED orange, READY blue). Fix: in the live view the clock kept counting after the finish (3:47 for a 14 s run); it now
stops at the finish time.

`activity-app-14.zip` (30 Nov 01:10, replaces -13): Open report and Clear also during a replay (they were hidden
then; Clear stops the replay); the call log no longer scrolls sideways, long names wrap.

`activity-app-13.zip` (30 Nov 01:00, replaces -12), layout A (Ayan 00:51, from mockups 1-4): left column "Agent and
debugger" then "Debugging"; right column "All tool calls" (own foldable section, current call highlighted in replay)
then "Runtime sequence"; about 58/42. Drag bar under the status row ("Drag to any moment", red ticks at breakpoint
hits, label with time and call), in the view and the report. Conclusion starts closed and glows ("click to open").
Replay speeds 0.5x/1x/2x/4x/8x. All tool calls names `finish_debug_investigation` on its last row.

`activity-app-12.zip` (30 Nov 00:25, replaces -10 and -11, includes everything since the CI branch): the Agent Activity tabs in
the top-right stacks are removed again (`plugin.xml`). New preference "Open Agent Activity when an investigation starts"
(on by default, Ayan 00:09; `PerspectivePolicy.OPEN_ACTIVITY_ON_START`, test PP-U9): the own window opens by itself at the start
(release check D1 updated) without taking the keyboard (`ActivityViewOpener.show`); while it is on, the window is prepared hidden at Eclipse start
and closing only hides it (`ActivityWindow.prepare`, `keptReady`), so no Edge browser is created when the agent starts.
First place bottom left instead of the right edge (`floatingBounds`, PP-U5). Plugin code not compiled here (no Eclipse
jars); PerspectivePolicyTest 9/9 ran here. Trial needed.

`activity-app-10.zip` (29 Nov 23:58, replaces -9): empty view reads "WAITING · No active investigation" (was a sentence
naming Claude Code); after Clear "READY · Ready for the next investigation".

`activity-app-9.zip` (29 Nov 23:50, replaces -8): in the Agent Activity view (not the report file), after the finish,
"Open report" and "Clear" in the status row at the top. Clear empties the view ("Ready for the next investigation")
until the agent starts a new one, which then shows live; "Show the last one again" undoes it. Fix: before the agent's
first wait call the Preparation block did not show in the live view.

`activity-app-8.zip` (29 Nov 23:45, replaces -7), Ayan's trial in Eclipse: status text in the diagram boxes wraps
inside the box ("Suspended · OrderCalculator.calculate:6" ran out of it); a suspended Target VM is highlighted and blinks.
Agent Activity opened on a finished investigation starts at the top (it jumped to the end of the Conclusion), and stays at
the top when maximized until the user scrolls; watching a run finish shows the Conclusion from its start.

`activity-app-7.zip` (29 Nov 23:25, replaces -6): "REPORTED BY THE AGENT (Claude Code)" on its own line as a filled box
with white text; Version / Model / Skill on one line under it (compact in the narrow view, wrapping only below about 500 px).

`activity-app-6.zip` (29 Nov 23:15, replaces -5), Ayan's first look in Eclipse: in the narrow docked view the agent
diagram was squeezed beside the call log (the two-column rule applied at every width); now diagram on top at full width,
call log below (300 px, scrolls). Timeline block titles wrap instead of being cut. The replay filter reads "Replay all
calls" / "Replay debugger events only" (it chooses what replay steps through; the call log always lists everything).

`activity-app-4.zip` (29 Nov 23:00, replaces -3): Agent Activity as the last tab of the top-right stack: with Outline (Java perspective, changed
from Problems 22:51) and with Variables/Breakpoints (Debug perspective), `plugin.xml` perspectiveExtensions, `visible="true"`, never activated by
the plugin; applies to a new or reset perspective. Fix: "Exit replay" drew an empty moment (`window.__liveT` was never
set); now back to the latest state. Replay works the same in the Eclipse view after the finish (checked here on the
live page).

`activity-app-3.zip` (29 Nov 22:50, replaces -2), Ayan's review of the report: prompt as a wrapping box of limited width
(5 lines, "show all" for longer); "REPORTED BY THE AGENT (Claude Code)" first, then coloured boxes Version / Model / Skill
(Effort only when reported), the repeated "Debugging session report · product · application" removed; replay controls
in the status row at the top; Runtime sequence is its own section, folding separately from Agent and debugger;
Conclusion folds with an arrow (open by default). Only `activity-app.js` and `activity-app.css` changed.

`activity-app-2.zip` (29 Nov 22:30, replaces -1): after Ayan's OrderBatchApplication report: root cause marked on the pause
nearest the agent's root-cause line in the same class ("ROOT CAUSE · LINE 5" on the pause at line 6); "first pause reported
2.1 s after the launch" instead of the wait call's 30 ms; the agent's `code` shown as code; no empty "effort"; no raw
"Action: CLEANUP" line. Only `activity-app.js` and `activity-app.css` changed.

`activity-app-1.zip` (29 Nov, includes everything since the CI branch, so also `install-into-1`): OPEN-81, Agent Activity and the HTML
report are one page (layout C4) drawn by one script from one JSON model: `report/.../activity/ActivityApp.java`, resources
`activity-app.js` and `activity-app.css`; used by `ActivityPanel` (shell + `adUpdate`), `HtmlReportWriter` and `ReportReplay`.
Design: [design/activity-layout.md](design/activity-layout.md). Report tests 59/59 here (AA-U1 to AA-U4 new); plugin not compiled
here; trial needed in Eclipse (Edge rendering, actions, theme) and of a report written by the MCP server.

`install-into-1.zip` (29 Nov 14:30, includes everything since the CI branch): OPEN-80, `java dev-e2e/DevE2E.java
install-into <eclipse folder>` installs or updates the last build in any closed Eclipse (local-commands.md §5).

`report-versions-2.zip` (29 Nov 14:15, includes everything since the CI branch; -1 missed the MCP server test SR-U11): OPEN-78, report files named
`<application>-v<n>.html` (`ReportFiles`; tests RM-U9 to RM-U11, HW-U2; report tests ran here). The update site did not
get preview.4 although runs #4 and #5 were green (OPEN-79, to find: the composite still lists preview.1 to 3).

`open-77-server-refresh-2.zip` (29 Nov 03:20): adds Previous / Next / Replay to the Sequence view (report and Agent
Activity; `SequencePage` live() controls, SCRIPT `sqKeys`, `sqGo`, `sqReplay`, `sqNum`, CSS `.sqctl`; test SQ-U4).
Checked here in a browser on the loyalty sample: Next and → move through 10 places (5 pauses, 5 moves).

`open-77-server-refresh-1.zip` (29 Nov 02:55, includes everything since the CI branch): OPEN-77, Claude Code started an
old MCP server in the test Eclipse. `AgentDebugStartup`: the Claude runtime refresh no longer skipped when
`AGENTDEBUG_FIXTURE_SOURCE` is set. `ClaudeIntegration.registration()` / `status()`: for our current entry, the jar and
launcher are put in place where they differ (`refreshRuntime`), else "Couldn't check" with the reason. Not compiled
here; trial needed.

Before it:

`sample-reports-1.zip` (29 Nov 02:20): seven sample HTML reports from invented runs (3 core Java, 2 Spring Boot,
2 JUnit) in `docs/samples/`, the scenarios to build in `docs/design/sample-report-scenarios.md`, the generator
`report/src/test/java/.../activity/SampleReports.java`. Made with the report code of `report-sequence-1.zip`.

Before it:

`report-sequence-1.zip` (29 Nov 01:55, includes `no-view-moves-2.zip`): OPEN-76, the HTML report gets the Sequence
view, like Agent Activity (Ayan: "both should be in sync"). `ActivityPage.report`: `SequencePage.CSS`, `.SCRIPT` and
`<div id="seq">` with `SequencePage.live(inv)`, report CSS for the view; `FlowPage.render`: button Sequence between
Program flow and All steps; `FlowPage.SCRIPT`: `flView('flow'|'seq'|true)`, keys only in the flow, flow sections
counted as `.fdetail .fd` (the Sequence blocks reuse class `fd`). Test SQ-U6. Report and its tests ran here.

Before it:

`no-view-moves-1.zip` (29 Nov 01:10, includes `no-terminal-handling-1.zip`), on `ci/open-73-test-names-all-platforms`:
the plugin no longer rearranges views (OPEN-75, Ayan 00:58 and 01:02). Agent Activity (docked): `ensureOwnArea` and
its calls (`ActivityViewOpener.place`, `keepInView`, the perspective listener, `AgentStatusControl`) removed, and its
places in plugin.xml (Java and Debug perspectives) removed; it opens wherever Eclipse or the user put it. Terminal: `PerspectivePolicy.carriedView` is Copilot's Chat only (test PP-U8 changed);
`TerminalCarrier.carry` no longer places terminals; `ActivityViewPlacement.giveTerminalItsArea` removed; the terminal
placeholders in the Debug perspective removed from plugin.xml. The OPEN-75 attempt (`open-75-terminal-front-1..4`,
terminal in the Console's tab group, Console buttons switched off during an investigation) was dropped unmerged.
`no-view-moves-2.zip` adds: Agent Activity no longer opens by itself (Ayan 01:15): `ActivityViewOpener` only switches
the perspective (if set) and closes pre-25-Nov floating leftovers; the user opens it from the agent status in the
status bar (`AgentStatusControl`, unchanged). Release check D1 and the preference tooltip updated.

Before it:

`ci-cross-platform-7.zip` (28 Nov 22:40), docs only: run #6 (with -6) was green on every job, all three systems
(6 min 55 s); STATUS rows OPEN-54/55, test-plan §2, this file. Next: pull request `ci/open-73-test-names-all-platforms`
→ `main` ("CI and release" must pass), squash merge, then the `main` ruleset (docs/ci.md).

Before it:

`ci-cross-platform-6.zip` (28 Nov 22:25): with -5 the macOS build resolved (the macOS-only fragment is gone), and the
full error appeared: Maven on the macOS runner rejects the dependency classifiers Tycho makes for the jars nested in
`org.eclipse.m2e.maven.runtime` ("Invalid classifier: must not contain '/': jars/aopalliance-1.0.jar"); the same
build passes on Windows and Linux, so the macOS runner most likely has a newer Maven with a stricter check (not
proven). The workflow now installs one Maven version on every system (`MAVEN_VERSION` 3.9.11) and prints `mvn -v`.
If macOS still fails, the next steps: find which bundle pulls in m2e, or a newer Tycho.

Before it:

`ci-cross-platform-5.zip` (28 Nov 22:10): with `-e` the macOS log showed that the -4 filter broke resolution:
`org.eclipse.jdt.launching` requires `org.eclipse.jdt.launching.macosx` on macOS unless `org.eclipse.jdt.buildtime=true`.
`eclipse-plugin/pom.xml` now sets that profile property (Tycho `dependency-resolution/profileProperties`) instead of
the filter. First full run (-3) for reference: unit, UI, debugger and install tests all green on Windows and Linux;
every macOS job failed in the plugin build.

Before it:

`ci-cross-platform-4.zip` (28 Nov 22:00), after the first full run (Ayan 21:53): unit tests on macOS (JDK 21 and 25)
failed in `eclipse-plugin` before any test ran: "Invalid Collect Request: null", the dependency list included the
macOS-only fragment `org.eclipse.jdt.launching.macosx`. Fix attempt: `eclipse-plugin/pom.xml` filters that fragment out
of the module's target platform (a guess, not proven); the workflow runs Maven with `-e`, so a failure shows its
cause. Seen green at that point: unit tests on Linux (JDK 21, 25), UI tests on Windows and Linux.

Before it:

`ci-cross-platform-3.zip` (28 Nov 21:30), for branch `ci/open-73-test-names-all-platforms`, every change since `main`
(also OPEN-71/72, local commands, test plan): Ayan 21:14 chose Windows as the only gate, Linux/macOS from time to time.
`tests-all-platforms.yml`: a `plan` job picks systems and kinds (push to a work branch: Windows unit + UI; push to
`ci/…`, Run workflow, Sundays 02:00 IST: chosen/all systems with debugger and install tests); docs-only pushes skip
it. `release-readiness.yml`: new stage 2b UI tests (Windows), the candidate waits for it. Docs: ci.md "What runs
when", test-plan §2/§3.

Before it:

`ci-cross-platform-2.zip` (28 Nov 21:40): one way to run every test, `mvn verify -Drun=<name>` (Ayan 20:51-21:04
chose the names: what is tested, the kind, and `-without-eclipse` / `-with-temporary-eclipse` / `-with-test-eclipse`).
Ten names: root `pom.xml` "What to test" (profiles activated by the property `run`; `testing` moved last in the module
list so its runs install the update site just built), the same profiles in `report`, `mcp-server`, `testing` (no
parent pom); `testing` runs close, install, start through the exec plugin and the tests through Failsafe.
`.github/ci/CiTools.java` became `dev-e2e/TestSteps.java` (new: `close-test-eclipse` for all systems,
`claude-code-registration`; the test Eclipse from `e2e.properties`); the workflow uses the names. `-Pui-tests` replaced
everywhere. Not run here: Maven (no access to Maven Central from the assistant's machine).

Before it:

`ci-cross-platform-1.zip` (28 Nov 21:10): new workflow `tests-all-platforms.yml` (four jobs × three systems, each job
alone), new `.github/ci/CiTools.java` (Eclipse download per system with cache, test settings, zip install/uninstall/
reinstall, result tables, logs, screenshots); `release-readiness.yml` on pull requests into `main` and pushes to `main`
only (no longer `ci/**`), stage names without stale counts; `DevE2E.java` knows the macOS layout
(`Eclipse.app/Contents/Eclipse`, started by `Contents/MacOS/eclipse`); UI tests get `-XstartOnFirstThread` on macOS;
`e2e.properties.example` comment; docs: test-plan (plain names for the six kinds, where and when, agent trials on
GitHub, rename options), ci.md (branches and pull requests, `main` ruleset clicks, undo a bad change), STATUS rows
OPEN-54, OPEN-55, OPEN-73. Checked here: YAML parses, `CiTools` and `DevE2E` compile, the report mode on sample
files. Not run: any workflow.

Before it:

`test-plan-1.zip` (28 Nov 20:50): new `docs/test-plan.md` (six kinds of test, must per moment, OS table, order of
work, proposed rename OPEN-73, count mismatches noticed); STATUS row OPEN-73; CONTRIBUTING index; this file §5. Docs
only.

Before it:

`open-71-72-5.zip` (28 Nov 20:40): docs and a helper, after F15 passed and Ayan asked (20:27) for one page with all
local commands. New `docs/local-commands.md` (every command as one line, by scenario: delivery, test Eclipse, tests,
Claude Code, another Eclipse); new `dev-e2e/close-test-eclipse.cmd` + `.ps1` (the graceful close, reads the Eclipse
folder from `e2e.properties`); working-agreement §4 now one-line commands joined with `&&` and points to
local-commands.md; this file (date, §2, AC result, §5, §7); STATUS rows OPEN-71 and OPEN-72 done; CONTRIBUTING doc
index. Not run here: the close script (no PowerShell on the assistant's machine).

Before it: `open-71-72-4.zip` (28 Nov 19:59): UI tests on JUnit 5 (`Import-Package org.junit.jupiter.api [5,6)`);
`open-71-72-1..3`: OPEN-71 and OPEN-72, see item AC.

Older:

`open-60-shorter-texts.zip` (27 Nov 15:05): after Ayan's check (build 54/38/23/114, regression 27/27 at 14:42; F1
page OK, "too much text"): short texts, one idea per line, on the GitHub Copilot page, the consent and setup-check
parts of the main page, the Add message, the status lines of `CopilotIntegration`/`CopilotSettings` and the skill
messages of `CopilotSkill` (CS-U3 expects the shorter remove message). No behaviour changed.

Before it:

`open-60-copilot-agent-only.zip` (27 Nov 15:30, on `feature/all-final`), one round as Ayan asked (14:12 "go"):
- **OPEN-60 (P0):** only the Agentic Debugger agent uses our tools in Copilot, and nothing blocks it there. Agent
  template: `disable-model-invocation: true`, `x-github-copilot-invoke-policy: [user]`, a `tools:` list (our 36 tools +
  read_file, file_search, grep_search, list_dir). Preference (on by default) applied to Copilot's workspace settings
  when Copilot asks for our server: our tools off for `agent-mode` (`mcpToolsModeStatus`, `mcpToolsStatus`), then our
  server auto-approved. Consent question for expressions/tracepoints off by default (preference to turn it on).
  Skill v0.1.7, tool descriptions and server instructions say "asks only if the user turned that on".
- **OPEN-23 (d):** Install / Remove for all workspaces on the new page Preferences → Agentic Debugger → GitHub Copilot
  (skill buttons moved there); duplicate note there and in the Add message.
- **OPEN-61:** Check setup + Copy report on the main page; quiet check 30 s after start; "check setup" in the status
  bar; Error Log entry.
- Docs: README (status update, Copilot section steps 3, 5, 6, FAQ, OPEN-60, OPEN-61, OPEN-23 a/b/d, OPEN-58 default),
  release checks B reversed and F new, Copilot notes §8, this file.
- Checked here: the changed pure classes and their tests with JUnit and Eclipse stand-ins, 49/49 (CT, CS2, SC, CA,
  EC, CS, CP). Not checked: the Maven build, the Eclipse UI code (two preference pages, status bar, Add handler,
  start-up check), every Copilot run.

Before it:

`open-59-chat.zip` (27 Nov 03:05, on `main`): Copilot's Chat view carried into the Debug perspective (OPEN-59), README
(OPEN-12 and OPEN-58 done, OPEN-57 cases, OPEN-59 new), release checks D6, this file. PP-U1..U8 ran with a JUnit
stand-in; the carrier itself and plugin.xml in Eclipse not checked.

Before it, `open-58-23b-12-fix2.zip` (27 Nov 02:45): `thread()` says "This program has ended" when the launch's
process has ended or its target has no threads.

Before it, `open-58-23b-12-fix1.zip` (27 Nov 02:40): after Ayan's run 02:33 (build and unit tests passed, regression 25/27),
`EclipseAgentOperations.control` and `target` messages, `ExecutionControlTests.refusesStepsOnRunningThreads` waits
until the program runs. Details in the README OPEN-12 row.

Before it, `open-58-23b-12.zip` (27 Nov 2026, on `main`): see the README rows OPEN-58, OPEN-23, OPEN-12, OPEN-36 and
`docs/release-checks.md` (new). Not checked by the assistant: the build (Maven Central and the Eclipse p2 sites are
not reachable from its machine; `EvaluationConsent` and its test ran with a JUnit stand-in, the testing module
compiled against stand-ins, the plugin and MCP server code did not compile there), the dialog, every integration test,
any Copilot run.

## 8. Noticed, not started

- Copilot approval asked again when the test workspace is opened from the desktop shortcut: that start has no
  `AGENTDEBUG_PORT`, so the launcher path differs (port 8765 folder vs `port-21766`) and Copilot sees a new command.
  Ayan uses `java dev-e2e/DevE2E.java start` only (28 Nov 00:04). Real users start one way, so not a product issue.
- Copilot run 28 Nov 00:10 (model MAI Code 2 Flash via Auto): it mistyped its investigationId twice (refused, as
  designed); `wait_for_stop` ended with "MCP error -32001: Request timed out" (Copilot's tool timeout is shorter
  than our wait), and the agent ended its turn while the program waited for the HTTP request. Fix idea: wait in
  shorter slices that answer "still waiting, call again" before Copilot's limit.

- Red PowerShell error at start-up (`$env:COPILOT_POWERSHELL_INTEGRATION_SCRIPT`): Eclipse restores the Terminal tab
  of a Copilot shell from the last session; with the Terminal view closed before a restart it does not appear (Ayan
  27 Nov 19:02). Not ours; Copilot issue.
- Copilot's Chat mode list can come up blank after a restart (seen 27 Nov 19:01); known, OPEN-51.

- Copilot Agent mode reads our skill files (`SKILL.md`, references) although it cannot use our tools (27 Nov step 8).

- Copilot's stored approval in the test workspace (27 Nov 14:06, `mcpExtensionPointContrib`) names
  `C:\Users\vmadmin\.eclipse-agentdebug\start-mcp-server.cmd` without `port-21766` and without `env`, although the
  test Eclipse runs on 21766 (at 00:09 the dialog showed both). Check setup (OPEN-61) shows it as "Copilot approved a
  different command"; find out which start wrote it (DevE2E start without `AGENTDEBUG_PORT`?).

- `SessionReportTest` (mcp-server unit tests) writes report files into the user's home folder
  (`%USERPROFILE%\.eclipse-agentdebug\reports\...`, seen in CI run #1); unit tests should use a temporary folder.
- `dev-e2e/e2e.properties` is tracked in git although `.gitignore` lists it and the working agreement says it is never
  committed (added before the ignore rule); removing it from git needs a commit that deletes it from the index.
- After the project menu **Remove Agentic Debugger Agent**, `spring-boot-debugging` still has a `.github` folder
  (27 Nov); Remove should delete the folders it created when empty (planned with (d), section 5).
- The "Confirm MCP Server Registration" dialog (27 Nov 01:37): explained, Copilot opens it only on a click
  (copilot-integration-notes §6); release checks E watches whether Copilot sees our server as changed at a start.
- Red PowerShell tabs in the Terminal view at start: `. $env:COPILOT_POWERSHELL_INTEGRATION_SCRIPT` fails because the
  variable is empty. Copilot's own terminal (tab "Copilot") works. I think these are Copilot terminals from earlier
  chats restored by Eclipse without Copilot's variable; not checked (close them all, restart, see if they return). Our
  plugin only moves the Terminal view (`TerminalCarrier`), it never starts a shell.
- Agent Activity banner while the consent dialog waits says "Running: Evaluated expression: ..." (past tense);
  clearer: "Waiting for your answer in Eclipse" (27 Nov 02:50).
- The report shows the source lines the agent names in `rootCause` even when its sentence is about another line
  (27 Nov 02:58: `OrderService.java:22` for the code of line 23); the report could check that the quoted code is on
  that line (OPEN-57/OPEN-37).
- `examples/README.md` has two dead links to deleted documents; left unchanged (examples/ rule) until Ayan decides.
