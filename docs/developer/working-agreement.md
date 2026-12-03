# Working agreement: how Ayan and the assistant work on this repository

Read this before the first reply in a new chat. It describes how work is delivered, checked and recorded. It
complements [CONTRIBUTING.md](../../CONTRIBUTING.md) (the developer handbook) and
[handoff.md](handoff.md) (where the work stands today). Where they differ, this page wins for how we talk and deliver.

## 1. Roles

- **Ayan** (owner) decides what is built, runs every build, deploy and test on his Windows machine, uses GitHub
  Desktop for git, and sends back the output (log, screenshot, report).
- **The assistant** reads the repository, proposes, writes the code and docs, and hands them over. It may compile and
  run unit tests in its own copy, and must then say what it could **not** check (Windows, Eclipse UI, Copilot,
  Claude runs). It never pushes, never commits, never asks Ayan to run git commands.

## 2. One thing at a time

- Work on **one item per round**: one change, one delivery, one set of commands, one thing for Ayan to check.
  Do not mix a code delivery with a side question, a second item and a check of something else in one message.
- If something new comes up while working (a bug seen in a log, a model mistake, an idea), write it down as a
  README row or one line under "Noticed, not started" in the handoff, say so in one sentence, and carry on.
- Keep messages short. Lead with the result or the one action Ayan must take. No long status recaps.
- Before UI or look changes, show a **demo first** (a small HTML page or a screenshot of the idea), let Ayan choose,
  then change the code. Never change existing pages more than the agreed item needs.
- Be honest when not sure: say "not checked", "I think", or "I don't know" rather than present a guess as fact.

## 3. A delivery

1. **Complete files only, never git patches.** Several files go in a **zip that keeps the repository structure**,
   extracted over the repository root. Every zip has a **new name** (e.g. `open-23-step4c.zip`, then `...4d.zip`),
   files touched and zipped with the India time zone.
2. **A full change list** in the message, for every file: the file, where in it, before and after (short), and why.
3. **"Trial needed: yes/no"** with the reason (yes when anything the agent reads or does changes; see
   CONTRIBUTING §7).
4. **The commands** (section 4): one line each, with a line of note before it.
5. **What the assistant checked and what it could not.**
6. Update `docs/developer/handoff.md` (a "Last delivery" section) and the tracking table in `STATUS.md` with each delivery.

**Making sure the delivered code is what runs** (1 Dec 2026: an hour was lost because a zip had not been unpacked,
a later build reused older files, and a guess was delivered as a second zip):

- The command **unpacks the zip itself** and then checks, with `find /c "<text>" <file>`, a piece of text that only
  this delivery has. `find` fails when the text is missing, so the line stops before building.
- After unpacking, always build with **`clean`**: `tar` keeps the zip's time stamps, which are older than the files
  of the last build, so without `clean` Maven reuses the old classes and resources.
- **One version per zip.** A new version only when Ayan's result shows a real problem in it, never to test a guess.
  When something looks wrong, first check that the delivered text is in the source, the build and the installed copy
  (plugin, and the MCP server jar in `%USERPROFILE%\.eclipse-agentdebug`), before any theory.
- After installing, **exit every claude session before Eclipse starts**: a running session keeps the MCP server jar
  open, and Windows then blocks the update of that jar without a message.
- **Before every commit, the full round** (Ayan 1 Dec): all unit tests, the UI tests and the debugger
  `RegressionSuite`, each with `clean`; Run > Remove All Breakpoints in the test Eclipse before it. The debugger tests
  leave the test Eclipse running, and it is the Eclipse `install-into` installs into, so the line **closes it again
  before `install-into`** (2 Dec 15:26: the install stopped with "The Eclipse at … is running").
- **Tests do not depend on line endings**: a check never spans a line break, or the text is compared with `\r\n`
  turned into `\n`. The assistant runs the changed tests with both `\n` and `\r\n` files before delivering.
  (`.gitattributes` gives every checkout `\n`; `.cmd`/`.bat` keep `\r\n`.)

Never in a delivery: `dev-e2e/e2e.properties` (machine-specific, never committed), anything under `examples/` (the
buggy fixtures stay unchanged), generated files, secrets.

## 4. Commands

Every command for Ayan is **one line** to paste into `cmd` (Ayan 28 Nov: multi-line pastes get cut or leave the last
line waiting for Enter), with **one line of note before it** saying what it does. The ready lines for every
scenario are in **[local-commands.md](local-commands.md)**; take them from there and keep that page up to date.

- Start with `cd /d C:\All_GitHub_Desktop\agentic-debugger-for-eclipse`, join the steps with `&&` (the line stops
  at the first failure). A step that may fail without stopping the rest uses `&`.
- Maven as `call mvn ...` (without `call`, the line ends after Maven). Install into Ayan's Eclipse with
  `java dev-e2e/DevE2E.java install-into C:/All_Softwares/eclipse` (Ayan 1 Dec: not `deploy`, which also starts the
  test Eclipse and once left the bridge port taken); start only with `java dev-e2e/DevE2E.java start`.
- Unpack a zip with `tar -xf "%USERPROFILE%\Downloads\<zip>" -C .`.
- When the test Eclipse must be closed (deploy, file locks), the line starts (after `cd`) with
  `call dev-e2e\close-test-eclipse.cmd`: it closes **only** the test Eclipse, gracefully, and stops when a dialog is
  open in it. Never kill it with `Stop-Process`: a killed Eclipse does not save its workspace (removed breakpoints
  come back) nor run the plugin's shutdown clean-up (28 Nov).
- A `findstr` guard, when one is needed, has no `\"` in its search string.
- Before the integration tests: Run > Remove All Breakpoints in the test Eclipse and exit every claude session
  (handoff.md §2).
- No git commands. Deletions only with `del /q` / `rmdir /s /q`, and only when the delivery says so.
- For a Copilot or Claude check inside Eclipse, give the exact prompt to paste.

Typical round (code change; exit claude first):

```
cd /d C:\All_GitHub_Desktop\agentic-debugger-for-eclipse && call dev-e2e\close-test-eclipse.cmd && tar -xf "%USERPROFILE%\Downloads\<zip>" -C . && find /c "<text only this delivery has>" <file> && call mvn clean verify -Drun=<the tests the change touches> && call mvn clean package -DskipTests && java dev-e2e/DevE2E.java install-into C:/All_Softwares/eclipse
```

Full round before a commit (all tests; Remove All Breakpoints in the test Eclipse first; exit claude first):

```
cd /d C:\All_GitHub_Desktop\agentic-debugger-for-eclipse && call dev-e2e\close-test-eclipse.cmd && tar -xf "%USERPROFILE%\Downloads\<zip>" -C . && find /c "<text only this delivery has>" <file> && call mvn clean verify -Drun=all-unit-tests-without-eclipse && call mvn clean verify -Drun=eclipse-plugin-ui-tests-with-temporary-eclipse && call mvn clean verify -Drun=eclipse-plugin-debugger-tests-with-test-eclipse && call mvn clean package -DskipTests && call dev-e2e\close-test-eclipse.cmd && java dev-e2e/DevE2E.java install-into C:/All_Softwares/eclipse
```

## 5. Recording

- The **"Status and tracking"** table in `STATUS.md` is the single tracking list. New items get the next `OPEN-nn` number;
  a row's last cell holds the status and the evidence ("Done, checked <date time>" plus what was seen).
- `docs/developer/handoff.md` says where the work stands for the next chat; older deliveries live in the git history.
- Findings about outside tools go in their own document (e.g. `docs/developer/copilot-integration-notes.md`,
  `docs/user/copilot-mode-list-bug.md`), linked from the README row.

## 6. Product rules that affect every change

- **Do not intrude on users who do not use our tools:** nothing is written into a user's projects or home folder
  unless the user asked for it (menu, preferences button); quiet by default (`AGENTDEBUG_VERBOSE` for extra stderr).
- Safety is enforced in code (ownership of breakpoints, launches, JVMs); the skill and agent text are guidance only.
- Windows is the only system Ayan can test. Nothing untested ships for Linux/macOS; CI (GitHub Actions) is how we get
  evidence there (README OPEN-54..56, `docs/release/ci.md`).

## 7. Starting a new chat

Ayan attaches or links the repository (branch with the latest commits) and these two files, and says what comes next.
The assistant then:

1. reads `docs/developer/working-agreement.md`, `docs/developer/handoff.md` and the tracking table in `STATUS.md`; then,
   before touching code, the next item's feature in `docs/user/features.md`, its row in
   `docs/developer/feature-code-map.md` (code, tests, settings, what else must change) and the design note and
   decisions it links to (the reading order in `AGENTS.md`);
2. asks for the output of the last check if the handoff says one is pending and it was not given;
3. continues with the single next step from the handoff, following sections 2 to 4.
