# Contributing and developer handbook

[README](README.md) · [Features](docs/user/features.md) · [Feature-to-code map](docs/developer/feature-code-map.md) · [Status and tracking](STATUS.md) · [Handoff](docs/developer/handoff.md) · [Changelog](CHANGELOG.md)

How to set up, build, test and change Agentic Debugger for Eclipse IDE, from a fresh machine to a merged change.
Coding agents start with [AGENTS.md](AGENTS.md), then come here.

> **Windows is the tested platform.** The build and unit tests also run on Linux and macOS (GitHub Actions, by hand);
> the test Eclipse, the integration tests and the commands below are written and checked for Windows `cmd`.

## 1. What you need

| Tool | Version | For |
|---|---|---|
| JDK | 21 or later (25 is used day to day) | Build and run; the code targets Java 21 |
| Maven | 3.9 or later, on `PATH` | Build (Tycho 5 for the Eclipse parts) |
| Git or GitHub Desktop | any | Getting the code, branches |
| An Eclipse to work in | 2025-12 or later, *Eclipse IDE for Java Developers* or *Enterprise Java and Web Developers* | Editing; import the modules as Maven projects |
| A **separate test Eclipse** | 2025-12 or later, in its own folder | Integration tests and trying your build. Never your working Eclipse: the tests close, update and restart it |
| Claude Code CLI | optional | Claude setup checks and Claude trials |
| GitHub Copilot for Eclipse | optional, 0.22 or later | The manual Copilot checks |

## 2. Get the code and open it

1. Clone `https://github.com/j2eeexpert2015/agentic-debugger-for-eclipse` (GitHub Desktop or `git clone`).
2. In your working Eclipse: File → Import → Maven → Existing Maven Projects → the repository folder. What each module
   holds: [feature-to-code map](docs/developer/feature-code-map.md#1-architecture-in-one-page).
3. Leave `examples/` alone: the projects there are deliberately buggy fixtures the tests depend on.

## 3. Build

From the repository root (Windows `cmd`; in a chained line write `call mvn …`, or cmd stops after Maven):

```
mvn clean package
```

Builds every module and runs all unit tests; a failing unit test fails the build. Add `-DskipTests` to build only.
Always build with `clean`: stale outputs have hidden real problems before. Use `package`, not `mvn test`: the plugin
needs the MCP server jar, which exists only after `package`.

| Output | Path |
|---|---|
| Update-site zip (install into any Eclipse) | `eclipse-update-site/target/agentic-debugger-update-site-1.0.0-SNAPSHOT.zip` |
| Update-site folder (used by `DevE2E`) | `eclipse-update-site/target/repository` |
| MCP server jar (also packed into the plugin) | `mcp-server/target/agentic-debugger-mcp-*.jar` |

Every build carries a **build stamp** (the git commit, plus "+ changes" when the working tree has uncommitted
changes). The setup check and Agent Activity show it, so you can see which code is running.

## 4. Set up the test Eclipse (once per machine)

1. Install a separate Eclipse, for example in `C:\All_Softwares\eclipse`.
2. Copy `dev-e2e/e2e.properties.example` to `dev-e2e/e2e.properties` and set `repository`, `eclipse`, a disposable
   `workspace` and a `bridgePort` other than 8765. **This file is per machine: never commit it.**
3. Check it, then build, install and start in one go:

```
java dev-e2e/DevE2E.java config
java dev-e2e/DevE2E.java all
```

Always start the test Eclipse with `java dev-e2e/DevE2E.java start`, not from a shortcut: only DevE2E sets the test
port and the test hooks. Close it with `call dev-e2e\close-test-eclipse.cmd` (graceful; never kill it, or removed
breakpoints come back and the status-bar item stays in the saved layout).

## 5. Tests

| Kind | What it checks | Needs | Run name |
|---|---|---|---|
| Unit tests (JUnit 5) | Logic without Eclipse, in every module | JDK, Maven | `all-unit-tests-without-eclipse` (or one module's name) |
| UI tests (SWTBot) | Preferences pages, welcome, setup check, Agent Activity window | Maven starts a temporary Eclipse; keep mouse and keyboard off | `eclipse-plugin-ui-tests-with-temporary-eclipse` |
| Integration tests | The installed plugin in the test Eclipse: launches, breakpoints, stops, variables, Spring Boot, cleanup | The test Eclipse (§4) | `eclipse-plugin-debugger-tests-with-test-eclipse` |
| Install tests | The update-site zip: install, uninstall, reinstall | The test Eclipse | `eclipse-plugin-install-tests-with-test-eclipse` |
| Claude trials | Real Claude Code debugs a planted bug, graded automatically | Claude CLI; **costs usage**, only when needed (§7) | `claude-agent-trial-with-test-eclipse` |
| Manual checks | Copilot runs and what no automated test reaches | A person | [release-checks.md](docs/release/release-checks.md) |

Every automated kind runs with one switch: `mvn verify -Drun=<run name>`. All names, which change needs which, and
options such as `-Dit.test=BreakpointTests`: [local-commands.md](docs/developer/local-commands.md) §3. More on each
kind: [test plan](docs/testing/test-plan.md), [integration tests](docs/testing/integration-tests.md),
[UI tests](docs/testing/ui-tests.md), [test tool](dev-e2e/README.md).

Before a `-with-test-eclipse` run: **Run → Remove All Breakpoints** in the test Eclipse, and exit every Claude Code
session (Claude Code keeps the MCP server jar open, so a new one cannot replace it).

Expected counts (3 Dec 2026): unit tests report 101, mcp-server 43, testing 23, eclipse-plugin 151; UI tests 14;
`RegressionSuite` 28, 0 failures.

## 6. Everyday scenarios

One line each, from the repository root. [local-commands.md](docs/developer/local-commands.md) has the same with the
owner's paths, ready to paste.

| You want to | Do |
|---|---|
| Try your change in the test Eclipse | `call dev-e2e\close-test-eclipse.cmd && call mvn clean package -DskipTests && java dev-e2e/DevE2E.java deploy` |
| Stop the test Eclipse | `call dev-e2e\close-test-eclipse.cmd` (stops with a message when a dialog is open in it) |
| Start it, or check the running one | `java dev-e2e/DevE2E.java start` |
| Install your build into another Eclipse (your own) | Close that Eclipse, then `java dev-e2e/DevE2E.java install-into C:/path/to/eclipse` (update or fresh install; it never starts or closes Eclipse) |
| Move the test Eclipse to a new Eclipse release | Install the new release in a new folder, point `eclipse=` in `e2e.properties` at it, then `java dev-e2e/DevE2E.java all` |
| Run one test class | `call mvn verify -Drun=eclipse-plugin-debugger-tests-with-test-eclipse -Dit.test=BreakpointTests` |
| Check the Agent Activity page or the report without Eclipse | `java dev-e2e/DevE2E.java report-replay` (rebuilds the newest trial report from its recorded events), or run `SampleReports` (report module tests) to write `docs/samples/` |
| Check your Claude Code entry | `claude mcp get eclipse-debugger`, or `call mvn verify -Drun=claude-code-registration-check-without-eclipse` |
| Set up Claude Code from scratch | `claude mcp remove eclipse-debugger -s user`, then Preferences → Agentic Debugger → Claude Code → Set up |
| See the welcome dialog again | Close Eclipse, delete `setupPromptShown=true` from `<workspace>\.metadata\.plugins\org.eclipse.core.runtime\.settings\org.learningfromexperience.eclipse.agentdebug.prefs`, start it |

**Before a commit, the full round** (unit, UI and debugger tests, then install into the test Eclipse; the debugger tests
leave the test Eclipse running, so it is closed again before `install-into`):

```
call dev-e2e\close-test-eclipse.cmd && call mvn clean verify -Drun=all-unit-tests-without-eclipse && call mvn clean verify -Drun=eclipse-plugin-ui-tests-with-temporary-eclipse && call mvn clean verify -Drun=eclipse-plugin-debugger-tests-with-test-eclipse && call mvn clean package -DskipTests && call dev-e2e\close-test-eclipse.cmd && java dev-e2e/DevE2E.java install-into C:/path/to/test/eclipse
```

## 7. How changes are made

1. **Find the feature first.** Look it up in [features.md](docs/user/features.md) and the
   [feature-to-code map](docs/developer/feature-code-map.md): the code, tests, settings and design notes that belong to
   it, and what else must change with it. Then read the code.
2. **Evidence before changes.** Reproduce the problem, find the real cause, and change only what that needs. Never
   patch a guessed cause; never change `examples/` to make a test pass.
3. **Safety is enforced in code**, not by the skill or prompts: the agent changes only what its investigation created,
   never the user's breakpoints, launches or other MCP entries ([decisions](docs/developer/decisions.md) ADR-005, ADR-008).
4. **UI changes start with an HTML mockup** that the owner agrees to.
5. **Tests do not depend on line endings** (`.gitattributes` keeps `\n`, and `\r\n` for `.cmd` files).
6. **Update the docs in the same change:** the row in [STATUS.md](STATUS.md); [features.md](docs/user/features.md) and
   the [feature-to-code map](docs/developer/feature-code-map.md) when a feature changes; the
   [handoff](docs/developer/handoff.md) at the end of a piece of work; the README only for what users see.

**Branches and commits.** `main` plus one short-lived branch per piece of work, named `work/<what>` (or `ci/<what>`).
Every push to a work branch runs the Windows tests on GitHub; a pull request into `main` needs the check "All Windows
tests passed". Never commit `dev-e2e/e2e.properties`, reports under `evaluation/reports/`, or secrets.

**Claude trials** cost Claude usage. Run one only when something the agent reads or does changed: the skill, tool
names, descriptions or arguments, tool replies, or the grader. Look, layout and docs never need one (use
`report-replay` instead).

## 8. Releases

Every merge into `main` builds, tests and publishes a pre-release `v1.0.0-build.N` (GitHub Release with the update-site
zip and `SHA256SUMS.txt`) and rebuilds the update site on GitHub Pages; a merge that changes only `*.md` or `docs/`
does not. Details: [CI and releases](docs/release/ci.md), [release checklist](docs/release/release-verification-checklist.md).

## 9. Troubleshooting

| Problem | Cause and fix |
|---|---|
| `install-into` or `deploy` stops: "The Eclipse at … is running" | Close it first: `call dev-e2e\close-test-eclipse.cmd` |
| The setup check says "Claude Code still starts an older MCP server" | A Claude Code session holds the old jar. Exit every Claude Code session, start Eclipse once, start a new session |
| Integration tests fail early about leftover breakpoints | Run → Remove All Breakpoints in the test Eclipse, then run again |
| Breakpoints you removed are back | The test Eclipse was killed instead of closed; close it with `close-test-eclipse.cmd` |
| "Scheme not supported" when installing the zip | Use Add → **Archive…**, not a typed path |
| A build seems to run old code | Compare the build stamp in the setup check ("Checked at … plugin build …") with your commit; rebuild with `clean` |
| UI tests fail at random | The mouse or keyboard was used while SWTBot was clicking |

## 10. Documentation

| For | Document |
|---|---|
| Users | [README](README.md) · [Features](docs/user/features.md) · [Install from GitHub Releases](docs/user/install-from-github-releases.md) · [Copilot mode list bug](docs/user/copilot-mode-list-bug.md) · [Changelog](CHANGELOG.md) |
| Starting work | [AGENTS.md](AGENTS.md) · [Handoff](docs/developer/handoff.md) · [Status and tracking](STATUS.md) |
| Changing code | [Feature-to-code map](docs/developer/feature-code-map.md) · [Architecture decisions](docs/developer/decisions.md) · [Feature catalog and research](docs/developer/feature-roadmap.md) · [Copilot integration notes](docs/developer/copilot-integration-notes.md) · [Designs](docs/design/README.md) |
| Commands and process | [Local commands](docs/developer/local-commands.md) · [Working agreement](docs/developer/working-agreement.md) (how the owner and an assistant work) |
| Testing | [Test plan](docs/testing/test-plan.md) · [Integration tests](docs/testing/integration-tests.md) · [UI tests](docs/testing/ui-tests.md) · [Debugger test evidence](docs/testing/capabilities.md) · [Test tool](dev-e2e/README.md) |
| Releases | [CI and releases](docs/release/ci.md) · [Release checks](docs/release/release-checks.md) · [Release checklist](docs/release/release-verification-checklist.md) |
