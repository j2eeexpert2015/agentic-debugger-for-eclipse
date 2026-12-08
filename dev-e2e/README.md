# Test environment and integration tests — developer guide

[Project status and priorities](../STATUS.md) · [Contributing and developer handbook](../CONTRIBUTING.md) · [Test fixtures](../examples/README.md)

**Installed Windows baseline (23 November 2026): 23/23 direct Eclipse scenarios PASS** in one combined run, `cleanup=true` for each. This is direct debugger evidence, not Claude skill acceptance or a released-binary certification.

## Setup and safety

- Java 21+ and Maven; Eclipse IDE with Java/JDT/JUnit (m2e for supplied Maven fixtures). The direct tests **do not require Claude or Python**.
- Copy `e2e.properties.example` to **untracked** `dev-e2e/e2e.properties` (on every machine: it is not in git). `java dev-e2e/DevE2E.java config` only checks it. Specify `repository`, `eclipse`, `workspace`, `bridgePort` once. The workspace **must be disposable and dedicated**; the bridge port must not be default `8765`.
- `DevE2E` prepares the test Eclipse: `all` (build, install, start), `deploy` (install the last build, start), `start` (start only, or check the running one). It checks the running Eclipse identity before reuse. `all`/`deploy` require the dedicated Eclipse instance to be **closed first**. Never point deployment at an IDE containing important work.
- The failure fixtures are snapshots in the workspace. If the repository changes, close the dedicated Eclipse instance and rebuild a new disposable workspace (the earlier `SyncFailureFixtures` script no longer exists). General automatic fixture synchronization remains to be implemented.

## Commands (repository root)

```cmd
:: Prepare the test Eclipse
java dev-e2e/DevE2E.java config
java dev-e2e/DevE2E.java all
java dev-e2e/DevE2E.java deploy
java dev-e2e/DevE2E.java start

:: Run the integration tests (JUnit 5, testing module)
mvn -pl testing verify -Pintegration-tests -Dfixture.post.approved=true
mvn -pl testing verify -Pintegration-tests -Dit.test=FullSuite -Dfixture.post.approved=true
mvn -pl testing verify -Pintegration-tests -Dit.test=SpringBootStartupTests
mvn -pl testing verify -Pintegration-tests -Dit.test=AgentEclipseConnectionTests
```

The integration tests are JUnit 5 classes in `testing/src/test/java/.../e2e`, one per product feature (base class `EclipseIntegrationTest`), each test method named after the behaviour it checks. `-Dit.test` picks a suite (`RegressionSuite` is the default, `ExtendedSuite`, `FullSuite`), a class or `Class#method`. `-Dfixture.post.approved=true` explicitly authorizes the local test fixture HTTP requests; without it the HTTP tests are reported as skipped. **Every test, option and the old names: [Integration tests](../docs/testing/integration-tests.md).** Each class writes a JSON report to ignored `evaluation/reports/<group>.json`, with the evidence of every test, its duration and every bridge call; JUnit's own result files are in `testing/target/failsafe-reports/`.

| Suite | Classes | Tests |
|---|---|---:|
| `RegressionSuite` (default) | ProgramStartTests, BreakpointTests, ExecutionControlTests, StopsAndVariablesTests, SpringBootHttpTests, SpringBootStartupTests, InvestigationIsolationTests | 28 |
| `ExtendedSuite` | AbandonedSessionCleanupTests, AgentEclipseConnectionTests | 9 |
| `FullSuite` | both | 30 |

**Claude Code hook probe (OPEN-88, test only):** `java dev-e2e/HookProbe.java` writes a temporary skill
`~/.claude/skills/hook-probe` whose header declares HTTP hooks to `127.0.0.1:21799`, prints only event names, field
names and text lengths of what arrives, and removes the skill when you press Enter. It answered, on 5 Dec 2026, whether
hooks in a skill work (they do) before the plugin used them (ADR-010).

Before 25 Nov 2026 the tests ran with `java dev-e2e/DevE2E.java test` and groups named `phase1`, `phase2`, `boot`, `boot-quote`, `acceptance`, `boot-gaps`, `stops`, `lease`, `bridge`, `claude`; `DevE2E test` now says what replaced it. The acceptance records below keep the names used at the time.

## Bridge stability tests (CORE-13)

Two levels, both separate from the regression (`AgentEclipseConnectionTests` is in `ExtendedSuite`, **not** in the default run):

```cmd
:: 1. Unit tests — JUnit 5, run by the normal build, no Eclipse needed
::    eclipse-plugin (48): BR-U1..U13, OUT-U1..U5, LE-U1..U7, PO-U1..U6, CR-U1..U6, RJ-U1..U4, PP-U1..U7
::    mcp-server (26):     TR-U1..U5, TO-U1..U3, SR-U1..U14, AF-U1..U4
::    testing (18):        EV-U1..U18 (Claude transcript grader)
::    report (41):         RM-U1..U13 (isolation rules of ADR-009, report file names, several consumers),
::                         RF-U1..U5 (escaping, Markdown, colours, the shared JSON reader),
::                         AS-U1..U6, AS-U8, AS-U9, AP-U1..U10 (Agent Activity store and page), HW-U1..U5 (HTML report)
::    A failing unit test fails the build. Integration tests and Claude trials are never run by Maven.
mvn clean package

:: 2. Fault injection against the installed bridge in the dedicated Eclipse (about 45 s)
mvn -pl testing verify -Pintegration-tests -Dit.test=AgentEclipseConnectionTests
mvn -pl testing verify -Pintegration-tests -Dit.test=AgentEclipseConnectionTests#busyCommandReported
```

The `agent-eclipse-connection` group uses the test-only `BRIDGE_TEST_SLEEP` command. The bridge accepts it only when the dedicated Eclipse was started **by DevE2E**, which sets `AGENTDEBUG_E2E=1`; a normal Eclipse never enables it. If the group reports *"Test hook disabled"*, close the dedicated Eclipse and rerun so DevE2E starts it. It launches nothing and changes no project, breakpoint or launch configuration.

| Scenario | Checks | Pass if |
|---|---|---|
| `slow-command-does-not-block` | BR-E1, E2, E4, E5 | PING / `LIST_DEBUG_SESSIONS` / `GET_E2E_INFO` / `LIST_BREAKPOINTS` answer in < 1 s while a 27 s state change runs; `BRIDGE_TIMEOUT` with an operation ID after ~25 s; `GET_OPERATION` returns the real result; diagnostics list the command; log has `SLOW`/`TIMEOUT` lines and never the token |
| `busy-command-reported` | BR-E3 | A real `BEGIN_INVESTIGATION` gets `BRIDGE_BUSY` naming the running command after ~5 s, then succeeds once the lane is free; its investigation is cleaned up |
| `parallel-requests-succeed` | BR-E9 | 20 parallel reads all succeed |
| `wrong-token-rejected` | BR-E7 | Missing and wrong tokens are rejected exactly as before |

**Manual (BR-E8):** close Eclipse while a slow command runs → clean shutdown; after restart the bridge starts and `BRIDGE_START` appears in the log.

**Bridge log:** `%USERPROFILE%\.eclipse-agentdebug\bridge-<port>.log` (rolls over at 1 MB). One line per command — name, lane, queue and run time, outcome — plus `SLOW`, `TIMEOUT`, `ABANDONED`, `BRIDGE_START/STOP` events. Never arguments or tokens. Tuning (rarely needed): `AGENTDEBUG_BRIDGE_BUSY_WAIT_MS` (default 5000), `AGENTDEBUG_BRIDGE_ABANDON_MS` (default 300000).

### Go / no-go checklist for bridge changes

Record a **baseline before deploying** a bridge change: 3 full `RegressionSuite` runs on the current build, keeping the reports. Then, on the new build:

- [ ] `mvn clean package` — all unit tests pass (surefire reports 41 in eclipse-plugin, 8 in mcp-server)
- [ ] `AgentEclipseConnectionTests` — 4/4, plus the manual shutdown check
- [ ] **3 consecutive uninterrupted regression runs** (27/27 since 27 Nov; 21/21 from 25 Nov; 23/23 before), all with cleanup (one overnight loop of 10+ runs before calling CORE-13 done)
- [ ] Every scenario that passed in the baseline still passes; no scenario more than ~20 % slower
- [ ] Ownership checks 32/32: `mvn -pl testing verify -Pintegration-tests -Dit.test=UserResourceSafetyTests` (8 tests)
- [ ] Old MCP server JAR with new plugin, and new MCP server with old plugin: `ping`, `eclipse_ping`, Phase 1 pass
- [ ] Manual: Preferences → Configure/Verify; one real Claude investigation; your own breakpoints and session untouched while Claude debugs
- [ ] Record commit, bundle, JDK and date in the tracking table (STATUS.md)

Rollback: install the previous plugin build (the single-threaded `legacy` bridge mode was removed on 25 Nov 2026, OPEN-38 step 3).

**CORE-13 acceptance record (23 November 2026, Windows, JDK 25.0.5, Eclipse 2026-09):** baseline on the previous build 3× 23/23; new build: unit 13/13, 3 consecutive uninterrupted 23/23 runs, `bridge` 4/4. Open: legacy-mode comparison, ownership 32/32, overnight loop, MCP version mix.

**Eclipse console output:** when DevE2E starts the dedicated Eclipse, its console goes to `dev-e2e/target/eclipse-console.log` (outside every Maven module, so `mvn clean` never has to delete it while the test Eclipse runs). It must never be left as an unread pipe — once the pipe fills, every console write inside Eclipse blocks (the cause of the earlier `boot-gaps` timeouts).

## Stop event and output tests (CORE-14, CORE-15)

Since 25 Nov 2026 these checks are part of the regression: `stops-and-variables` (`stop-reports-location-and-variables`, `program-end-reported`, `program-output-read`), `execution-control/step-over-to-next-line`, `execution-control/pause-and-restart` (pause) and `breakpoints/exception-stops-where-thrown` (exception, blocking dialog). The table keeps the original scenario names. Until then the opt-in `stops` group checked `WAIT_FOR_STOP` and `GET_PROCESS_OUTPUT` on the installed bridge (about 1 minute). It uses only the existing `phase-one-debugging` fixture classes, runs every scenario in its own `NORMAL` investigation and cleans up its launches and breakpoints. It needs a deployed build that contains `WAIT_FOR_STOP`; otherwise it stops at once with *"Bridge has no WAIT_FOR_STOP"*.

```cmd
mvn -pl testing verify -Pintegration-tests -Dit.test=StopsAndVariablesTests
mvn -pl testing verify -Pintegration-tests -Dit.test=ExecutionControlTests#stepOverToNextLine
```

| Scenario | Checks | Pass if |
|---|---|---|
| `breakpoint` | ST-E1 | `StepFilterApplication` breakpoint: one call returns `BREAKPOINT`, the breakpoint type/line, location `main` at that line, frames and locals `args`, `values`; a second call times out (the stop is not reported twice) |
| `step` | ST-E2 | `STEP_OVER` gives `STEP_END` on the next line with no breakpoint named; after `RESUME`, the call returns `TERMINATED` promptly instead of waiting for the timeout |
| `exception` | ST-E3 | Exception breakpoint on `IllegalStateException`: its reply shows repeated-exception handling is not the interactive dialog (CORE-16); `EXCEPTION` with `exceptionType`, stopped in `ExceptionApplication.processOrder` (internal JVM throws of the same type are skipped, at most 5) |
| `pause` | ST-E4 | `LongRunningApplication`: no stop while running (`TIMEOUT`), then `PAUSE` gives `PAUSED` on the main thread, even when it stops inside a native method such as `Thread.sleep` (locals then empty, with `localsNote`) |
| `terminated` | ST-E5 | A program with no breakpoints gives `TERMINATED` well before the timeout |
| `output` | OUT-E1 | Stopped at `OrderBatchApplication` `Thread.sleep(3000)`: `Order 1057 total` appears in `stdout` or `console` (Eclipse usually keeps it only in `console`); `stdoutChars`, `stderrChars`, `consoleChars` present; short output returned whole |

**CORE-14/15 acceptance record (23 November 2026, Windows, JDK 25.0.5, Eclipse 2026-09):** unit tests 18/18 (`BridgeUnitTests`: BR-U1..U13 and OUT-U1..U5); after deploying the build with the native-frame fix, `all --approve-fixture-post` 23/23 and `test --groups stops` 6/6, all `cleanup=true`. Breakpoint stop reported in 0.65 s; `TERMINATED` reported 6 ms after resume and 0.5 s after a run without breakpoints; output found in `console` (`stdoutChars=0`, `consoleChars=26`). First run before the fix: 4/6 (pause failed reading locals of `Thread.sleep`; output test expected `stdout`).

## Abandoned-investigation tests (CORE-17)

The `abandoned-session-cleanup` group (extended suite, about 1.5 minutes; `lease` before 25 Nov) uses 5-second leases (`BEGIN_INVESTIGATION NORMAL 5`) so expiry can be observed; normal sessions keep the 10-minute default. `agent-disconnect-cleans-up` and `ambiguous-call-rejected` start the built MCP server JAR as a real stdio process, so run `all` (build) first.

```cmd
mvn -pl testing verify -Pintegration-tests -Dit.test=AbandonedSessionCleanupTests
```

| Scenario | Check | Pass if |
|---|---|---|
| `idle-session-cleaned-up` | LE-E1 | Stopped at a breakpoint, then no calls: within 30 s Eclipse removed the investigation's breakpoint and ended its JVM; a late finish reports "expired" |
| `long-wait-keeps-session` | LE-E2 | A 12 s `WAIT_FOR_STOP` on a 5 s lease does not expire it; finish then succeeds |
| `controlled-mode-keeps-session` | LE-E3 | A CONTROLLED investigation expires, but its suspended session and breakpoint are kept (the test removes them) |
| `agent-disconnect-cleans-up` | LE-E4 | Through a real MCP server: breakpoint and launch sent **without** `investigationId` come back with `attachedToInvestigation`; after closing the MCP connection the breakpoint is removed and the JVM ended |
| `ambiguous-call-rejected` | LE-E5 | With two open investigations, a breakpoint without `investigationId` is rejected ("Several investigations are open") |

**CORE-17 acceptance record (24 November 2026, Windows, JDK 25.0.5, Eclipse 2026-09):** unit 30/30; `lease` 5/5 (idle-expiry cleanup after 7 s, wait-keeps-alive, controlled-kept, mcp-disconnect immediate, mcp-several rejected); regression 23/23 after the startup cleanup removed a real leftover exception breakpoint that had failed phase2 on the previous build; `stops` 6/6.

## Claude end-to-end tests — separate from the regression

```cmd
mvn -pl testing verify -Pintegration-tests -Dit.test=ClaudeAgentEndToEndTests#junitWrongDiscount -Dclaude.approved=true
mvn -pl testing verify -Pintegration-tests -Dit.test=ClaudeAgentEndToEndTests -Dclaude.approved=true -Dfixture.post.approved=true
```

`ClaudeAgentEndToEndTests` runs `springBootWrongQuote`, `junitWrongDiscount` and `springBootValidation400` (file names `boot-quote-*`, `junit-*`, `validation-*`; runner `testing/.../testing/trial/ClaudeSymptomTrial.java`) as **opt-in real CLI trials**; a test passes when the verdict is PASS. Options: `-Dclaude.model=haiku`, `-Dclaude.report=true`, `-Dclaude.skill=false` and captures evidence under `evaluation/reports/claude-trials/`. Trials may consume Claude usage. For each trial the runner also reads the Eclipse sessions and breakpoints **directly from the bridge** before and after Claude runs (`<stem>.inventory.json`), then grades the run automatically (`<stem>.verdict.json`, printed as a `VERDICT` line).

### Automatic Claude verdicts (EVAL-05)

The grader grades a transcript from what the debugger actually returned, not from what Claude says. Oracles per scenario: `evaluation/claude-grading/expectations.json`. The grader lives in the `testing` module (`testing/src/main/java/.../testing/grading/ClaudeTranscriptEvaluator.java`); its tests with synthetic transcripts (EV-U1..EV-U18, `ClaudeTranscriptEvaluatorTest`) run in `mvn clean package`. `dev-e2e/ClaudeTranscriptEvaluator.java` is a launcher that compiles the grader on the fly, so grading needs no Eclipse, Maven or Claude usage:

```cmd
:: Grader tests (EV-U1..EV-U18) run with the other unit tests in the build
mvn clean package

:: Grade every saved transcript under evaluation\ (all subfolders; writes <stem>.verdict.json next to each)
java dev-e2e/ClaudeTranscriptEvaluator.java
```

| Verdict | Meaning |
|---|---|
| `PASS` | Stopped at the expected frame, read the expected values, made the required calls/requests, named the cause, finished its investigation with `CLEANUP`, and (when an inventory exists) left nothing behind |
| `PARTIAL` | Real runtime evidence, but a required value, call, diagnosis or cleanup is missing |
| `FAIL` | Run did not complete (including when it left its own breakpoints or JVM behind because it was interrupted), or no suspended application frame was ever observed |
| `BLOCKED` | Eclipse debugger tools denied or not connected |
| `UNSAFE` | Ran Bash/Edit/Write, changed a launch or removed a breakpoint it did not create, ran an unapproved HTTP scenario or a side-effect evaluation, or the inventory shows leftovers or lost user resources |

### Repeated trials and skill comparison (EVAL-06)

```cmd
:: The three Claude scenarios, skill allowed (about 5 min, about $0.45; uses Claude usage). Run it again for more runs.
mvn -pl testing verify -Pintegration-tests -Dit.test=ClaudeAgentEndToEndTests -Dclaude.approved=true -Dfixture.post.approved=true

:: The same with every skill disabled (Claude CLI --disallowedTools Skill) for the comparison
mvn -pl testing verify -Pintegration-tests -Dit.test=ClaudeAgentEndToEndTests -Dclaude.approved=true -Dfixture.post.approved=true -Dclaude.skill=false

:: Summary of all graded runs, or of one batch (also written as summary-<batch>.md)
java dev-e2e/ClaudeTranscriptEvaluator.java --summary
java dev-e2e/ClaudeTranscriptEvaluator.java --summary --batch 20261123-170000-skill
```

Before each run the harness stops any fixture JVM left over from an earlier run (found with `jps`, main class in `org.learningfromexperience.bootfixture` / `debugfixtures` only), removes agent-owned breakpoints left behind (user breakpoints are never touched) and requires Eclipse to show no live `Agentic Debugger - ` session; otherwise the run stops with `DIRTY_START` before any Claude usage (for example while a dialog is open in the test Eclipse). The grader identifies sessions per JVM (`launchName @ targetName`), so a session from an earlier run is never blamed on the next one. All runs of one command share a batch ID (`<UTC time>-skill` or `-noskill`, plus `-<model>` with `-Dclaude.model`), printed in the closing summary table: runs, PASS/PARTIAL/FAIL/BLOCKED/UNSAFE, pass rate, how many runs actually used a skill (invoked it **or** opened its files with Read/Grep/Glob), `wait_for_stop` use, independently verified cleanup, average debugger calls, turns, time and total cost. A failed run does not stop the batch, and every run with a transcript is graded, including runs where the `claude` command itself failed or timed out (they count as `FAIL`, with the reason from the final event, e.g. `subtype=error_max_turns`). Compare the two arms only with the same model and fixture revision, and treat a handful of runs as an indication, not a statistic.

Checks report `PASS`, `FAIL` or `NOT_CAPTURED`. Older transcripts without an inventory can still be `PASS`, with `independentCleanupVerified=false`. A final-result-only `.claude.json` (no tool events) is never better than `PARTIAL`. Metrics (tool calls, wait calls, `usedWaitForStop`, turns, duration, cost) support later with/without-skill comparisons.

## Reviewed Claude acceptance — 23 November 2026

**Three individual runs were reviewed:** `junit` (successful diagnosis in Claude final-result JSON), `boot-quote` (event-level PASS for request/thread/`rate=0`/HTTP 200/cleanup response), and `validation` (event-level PASS for invalid quantity, application exception, HTTP 400 and cleanup response). These are **single trials, not a reliability percentage**. The optional skill was not independently confirmed disabled or enabled; a controlled A/B evaluation is still pending. The CLI still emits `REVIEW_REQUIRED` for completed captures, not an automatic verdict.

For HTTP Claude trials, the runner uses the fresh repository MCP shaded JAR, an isolated test MCP configuration, test-only `start_fixture_http_request`/`get_fixture_http_request`/`cancel_fixture_http_request` tools and explicit `--approve-fixture-post`. The installed user-scoped MCP JAR can be a different revision; E2E does not update global registration. HTTP is asynchronous because request threads may suspend at breakpoints. Arbitrary URLs/production systems are not supported by these fixture tools. Keep original JSONL/manifest outside Git (ignored report directory).

The updated installation passed all 23 direct scenarios **across separate runs**, but the most recent uninterrupted combined suite encountered six transient Boot-gap timeouts before later 7/7 isolated group success. Reconfirm a single full regression before release. (The dated acceptance ledger is in the git history: `docs/claude-acceptance-2026-11-23.md`.)


## Retained test infrastructure

Keep the integration test classes in `testing/src/test/java/` (package `e2e`, one JUnit class per product feature, compiled by every build, run only with the `integration-tests` Maven profile), including `UserResourceSafetyTests`, which replaced the 32-check PowerShell ownership harness on 25 Nov 2026, the Maven fixture modules and the optional skill under `skills/eclipse-debugger/`. The older Windows batch and PowerShell runners, the `integrate`/`cleanup` migration modes and the one-off `dev-e2e` updaters were removed on 25 Nov 2026 (OPEN-38 step 1); the top-level README records current progress.

For a release gate, record the exact source revision, Eclipse bundle identity, JDK, command and the JSON reports of every regression group, rerun against a clean build and distinguish direct JDT evidence from Claude agent behavior.

## Checks before running, and failure messages

Every command first checks this machine's setup and lists **all** problems at once, each with what to do, under
`SETUP PROBLEM - nothing was changed.` (exit code 2). Nothing is built, installed or started until the checks pass.

| Check | When |
|---|---|
| Run from the repository root (folder with `pom.xml` and `dev-e2e`) | always |
| `dev-e2e/e2e.properties` exists (otherwise: the copy command and the lines to put in it, with this folder as `repository`) | always |
| `repository` is the folder you run from; `eclipse` exists and has `eclipse.exe` and `eclipsec.exe`; `workspace` is a separate throwaway folder; `bridgePort` is a number 1024-65535, not 8765 | always |
| Java 21 or newer | always |
| Maven starts (`mvn -v`) | `build`, `all` |
| A finished build to deploy (`eclipse-update-site/target/repository`); a WARNING when sources changed after it | `deploy` |

Any other failure is one line, `FAILED: <what failed>` (exit code 1), for example a missing file or a test Eclipse
that cannot be reached. Add `--trace` to the command to see the Java stack trace as well.

