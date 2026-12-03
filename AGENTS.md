# Agent instructions — Agentic Debugger for Eclipse IDE

Applies to this repository and to **any** coding assistant working on it. The repository's current files and tests
override earlier chat summaries. How to build, test and work: [CONTRIBUTING.md](CONTRIBUTING.md).

## Reading order before touching code

Read in this order; stop reading a document once it no longer concerns the task.

| # | Read | Why |
|---|---|---|
| 1 | [Handoff](docs/developer/handoff.md) | Where the work stands: environment, what is in flight, what is next, the last delivery |
| 2 | [STATUS.md](STATUS.md) | The single list of open and finished items (OPEN-nn) with their latest evidence |
| 3 | [Features](docs/user/features.md) | What the product does, by feature ID (A1 … I5) |
| 4 | [Feature-to-code map](docs/developer/feature-code-map.md) | For the feature you touch: its classes, settings, tests, design notes, and what must change with it; recipes for common changes |
| 5 | The design note for that feature ([designs](docs/design/README.md)) and [architecture decisions](docs/developer/decisions.md) | Agreed behaviour and the safety and ownership contracts (ADRs) |
| 6 | [CONTRIBUTING.md](CONTRIBUTING.md) | Build, test Eclipse, tests, everyday commands, how changes are made |
| 7 | The code itself | The truth; fix any document above that disagrees with it, in the same change |

Working with the owner (Ayan) in a chat: also [working agreement](docs/developer/working-agreement.md) and
[local commands](docs/developer/local-commands.md). Debugger evidence per capability:
[capabilities](docs/testing/capabilities.md). Raw `evaluation/reports/` is ignored by Git; never invent missing
evidence.

## Before changing anything

- Check `git status --short` and the current branch and commit; respect uncommitted edits.
- State the requested behaviour, the feature ID, the safety boundary, how you will know it works, and the smallest
  relevant test.
- Find the real cause before changing code. Separate MCP server, Eclipse plugin and bridge, report, test harness,
  deliberately broken fixture and documentation problems. Do not patch a guess.

## Implementation and safety

- **Safety is enforced in code**, never only by the skill or prompts. Preserve personal Eclipse projects, the user's
  breakpoints, JVMs and launch configurations, and unrelated Claude MCP entries. Never edit `~/.claude.json`, delete a
  workspace, kill a user's JVM or enable a permission bypass.
- `examples/` holds deliberately buggy fixtures: never change them without the owner's approval.
- Tests use the untracked `dev-e2e/e2e.properties` (never commit it), a disposable workspace and a non-default bridge
  port.
- Fixture HTTP requests need `-Dfixture.post.approved=true`; Claude trials need `-Dclaude.approved=true` and cost
  usage: run one only when the agent-facing behaviour changed (CONTRIBUTING §7).
- UI changes start with an HTML mockup agreed by the owner. Prefer small, complete files; no automatic deletions.

## Validation order

1. Build with `clean` and run the unit tests of the module you changed (`mvn verify -Drun=<name>`,
   [local-commands.md](docs/developer/local-commands.md) §3).
2. For runtime behaviour, the integration tests: the class you touched, then `RegressionSuite` (28 tests).
3. For UI, the SWTBot UI tests.
4. Before a commit, the full round (CONTRIBUTING §6).
5. Report what passed, failed, was blocked or was not run. A successful build, an installed plugin or a finished
   Claude run is not proof that the behaviour is right.

## Handoff and documentation

At the end of a piece of work, update in the same change: the STATUS.md row, [features.md](docs/user/features.md) and
the [feature-to-code map](docs/developer/feature-code-map.md) if a feature changed, the
[handoff](docs/developer/handoff.md) (current state and last delivery, not a log), decisions and capabilities only as
the evidence warrants. Give exact files, commands, results, remaining gaps and the next step.
