# Continuous integration and releases (GitHub Actions)

[Status and tracking](../../STATUS.md#status-and-tracking) · [Working agreement](../developer/working-agreement.md) · [Handoff](../developer/handoff.md) ·
[Release checklist](release-verification-checklist.md) · [Install guide](../user/install-from-github-releases.md)

Built on branch `ci/github-actions` (27-28 Nov, Windows first), merged into `main` on 28 Nov (README OPEN-54..56);
simplified on 30 Nov 2026 (OPEN-83): Windows tests on every push, automatic release on every merge into `main`.
GitHub's standard machines are free for this public repository.

## What runs when (30 Nov 2026)

Agreed with Ayan on 30 Nov: two kinds of branches, everything pushed is tested on Windows, every merge into `main` is
released by itself.

| Event | Workflow | What happens |
|---|---|---|
| **Push to a work branch** (any branch but `main`) | `release-readiness.yml` "Windows tests" | The full Windows round, the same as the local round: stage 1 build and unit tests (JDK 21, 25), 2b UI tests, 2 debugger tests (`FullSuite`), 3 install tests, 4 Eclipse 2026-09, 5 the tested zip with version and checksum; about an hour. A newer push to the same branch replaces a running round. Only docs or `.md` files changed: the stages are skipped. The last job, **"All Windows tests passed"**, is the one required check for merging. |
| **Pull request into `main`** | (none of its own) | Shows the result of "Windows tests" for its last commit; with **auto-merge** on, it merges by itself when that is green (squash). |
| **Merge into `main`** (not docs-only) | `release.yml` "Release" | Build and unit tests once more, then a **published GitHub Release** tagged `v<version>-build.<N>` with the update-site zip and its SHA-256, marked **pre-release** until 1.0.0 is called stable, then the **update site** rebuilt on GitHub Pages. Nothing to do by hand. |
| Actions → "Tests on Windows, Linux and macOS" → **Run workflow** | `tests-all-platforms.yml` | **Only by hand:** pick the branch and the systems (all, linux, macos, windows); unit, UI, debugger and install tests, each job alone. Never required. |
| Actions → "Update site (GitHub Pages)" → **Run workflow**, or a release published by hand | `update-site-pages.yml` | Rebuilds the update site from the newest 5 published releases. A fallback; `release.yml` calls it after every release. |

The stages of "Windows tests" (`release-readiness.yml` calls the others):

1. `ci.yml`: build and unit tests, Windows, JDK 21 and 25; a test-count table on the run page. Then, side by side:
   stage 2b, the UI tests (`-Drun=eclipse-plugin-ui-tests-with-temporary-eclipse`), and stages 2-4.
2. `integration-windows.yml`: debugger tests: Eclipse 2025-12 downloaded (cached), `DevE2E deploy`, `FullSuite` on a
   fresh Windows machine; logs and screenshots kept.
3. `zip-install-windows.yml`: install the built update-site zip into a clean Eclipse, uninstall, reinstall,
   `RegressionSuite` again.
4. `compatibility-windows.yml`: the same zip on Eclipse 2026-09, `RegressionSuite`.
5. The tested zip renamed with its version (`agentic-debugger-update-site-1.0.0.<qualifier>.zip`), its SHA-256 and
   notes, kept as the artifact `release-candidate-validated` (30 days).

A fresh machine for every run: no leftover breakpoints, no old window layout, nothing from earlier runs.

## Branches and the owner's steps (30 Nov 2026)

- **`main`:** the released code. Changed only by merging a pull request (the ruleset below).
- **`work/<what>`:** one branch per change, made from `main`. **Kept after the merge** (Ayan 30 Nov); deleted by hand
  whenever wanted. Start every new change from a fresh branch off `main`; to reuse an old one, first GitHub Desktop →
  Branch → Update from main.

Per change, in GitHub Desktop:

1. On `main`: **Fetch origin / Pull**, then **Branch → New branch** `work/<what>`.
2. Unzip the delivery into the repository, **Commit**, **Publish branch** (push). "Windows tests" starts.
3. **Create Pull Request** (opens GitHub) → Create → **Enable auto-merge** (squash).
4. Wait. If a stage fails: send the failing run; push the fix to the **same branch**; the round runs again and the
   pull request follows.
5. Green: it merges by itself, "Release" publishes the release and the update site.
6. Switch to `main`, **Pull**.

## Undo a bad change

- **Merged:** the merged pull request on GitHub → **Revert** → a new pull request that undoes it; tested and merged like
  any other, and released like any other, so Eclipse offers the reverted state as the next update (a newer version
  stamp). A downgrade to an older release cannot be pushed to users.
- **Stop new installs of a bad release at once:** GitHub → Releases → the release → Edit → set it back to draft (or
  delete it) → Actions → "Update site (GitHub Pages)" → Run workflow (the site lists only published releases).

## Versions and tags

- One version everywhere: every pom `1.0.0-SNAPSHOT`, plugin MANIFEST and feature `1.0.0.qualifier`. Each build gets a
  newer qualifier (date and time), so Eclipse's Check for Updates always sees the newest release as newer.
- Tags are made by "Release": `v1.0.0-build.<run number>`. The earlier hand-made `v1.0.0-preview.1` to `.4` and
  `v1.5.0-preview.1` stay as they are.
- **Pre-release:** releases are marked pre-release while `PRERELEASE: 'true'` in `release.yml`; set it to `'false'` when
  1.0.0 is called stable.
- **A new version** (e.g. 1.1.0): change all poms, the MANIFEST and `feature.xml` together (`1.1.0-SNAPSHOT` /
  `1.1.0.qualifier`) in a normal pull request; the tags follow (`v1.1.0-build.N`).

## Installing from Eclipse

- **Update site (one fixed URL):** Help → Install New Software → Add… → Location
  `https://j2eeexpert2015.github.io/agentic-debugger-for-eclipse/` → Agentic Debugger for Eclipse IDE → restart.
  Help → Check for Updates then finds later releases. The site offers the newest 5 releases made by the pipeline (a
  composite p2 repository, each release in `releases/<tag>/`); older ones stay on the Releases page.
- **Zip:** download `agentic-debugger-update-site-*.zip` from the release's Assets; Help → Install New Software →
  Add… → Archive….

## One-time setup (repository settings, 30 Nov 2026)

Done once by Ayan, after `release.yml` and the new "Windows tests" are on `main` (a required check can be chosen only
after it has run once). Exact steps are in the handoff of that delivery.

- **Settings → Rules → Rulesets → New branch ruleset:** name `main`, Enforcement **Active**, Target: **Include default
  branch**; **Restrict deletions**; **Require a pull request before merging** (required approvals 0; allowed merge
  method **Squash**); **Require status checks to pass** → add **"All Windows tests passed"**; **Block force pushes**.
  "Require branches to be up to date" stays off (it would rerun the hour-long round after every merge of another branch).
- **Settings → General → Pull Requests:** allow **squash merging** only; **Allow auto-merge** on; **Automatically delete
  head branches** **off** (work branches are kept).
- **Settings → Pages → Build and deployment → Source: GitHub Actions** (set already for the update site).
- **Settings → Environments → github-pages:** deployment branches must allow `main` (the default).
- Nothing else: "Release" writes with its own `contents: write` permission.

## Reading a run

GitHub → **Actions** → the run:

- each stage's **Summary** has its table (unit tests per module; integration tests per class);
- on failure: the red step's log, and the artifacts (`test-reports-...`, `integration-windows-logs` with
  `screen-after-start.png`, `screen-at-end.png`, `eclipse-console.log`, `eclipse-workspace.log`, `failsafe-reports/`);
- on success: `release-candidate-validated` (zip, checksum, notes); after a merge, the release on the Releases page.

## Not covered yet

| Step | What | Tracking |
|---|---|---|
| 1.3, 2.2 | Linux and macOS: all four kinds run by hand (`tests-all-platforms.yml`); not required (Ayan 30 Nov) | OPEN-54, OPEN-55 |
| 1.4 | Copilot launcher on Linux/macOS once CP-U7 passes there | OPEN-54 |
| — | Claude agent trials on GitHub (API key as a secret, Run workflow only; docs/testing/test-plan.md §4) | not decided |
| — | Signing the plugin (certificate as a GitHub secret) | OPEN-45 |
| — | Eclipse Marketplace entry | later |
