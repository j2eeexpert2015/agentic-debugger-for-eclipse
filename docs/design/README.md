# Design documents

| Document | Content | Status |
|---|---|---|
| [verify-conclusion.md](verify-conclusion.md) | **Verify the conclusion with the debugger** (OPEN-82, 30 Nov 2026): the plugin repeats the agent's key step to confirm the cause, and after a fix the fix; scenarios plain Java and Spring Boot | Proposed, mockup agreed; parked |
| [activity-layout.md](activity-layout.md) | **Agent Activity and report as one page, layout C4** (OPEN-81, 29 Nov 2026): one script and one JSON model for the live view and the HTML report; layout, call log, popups, replay, contract with `ActivityPanel` | Implemented, trial needed |
| [flow-report.md](flow-report.md) | **Program-flow report** (OPEN-30 R4, 25 Nov 2026): phase 1 (flow from recorded data, Previous/Next/Replay) and the detailed design of phase 2 (the agent's reasons, findings, tracked value and root cause, cross-checked by the tool) | Phase 1 implemented, waiting for check; phase 2 designed |
| [sequence-view.md](sequence-view.md) | **Sequence view of Agent Activity** (OPEN-65, 28 Nov 2026): the runtime sequence drawn from the recorded stops, steps and the agent's analysis | Implemented; today part of the one-page layout (activity-layout.md) |
| [preferences-pages.md](preferences-pages.md) | **Preferences pages by agent** (OPEN-69, 28 Nov 2026): main page, Claude Code page, GitHub Copilot page, every case and which buttons are enabled | Implemented (`PreferenceStates`, PS-U tests) |
| [branding.md](branding.md) | **Logo, tagline and where they go** (OPEN-103, 3 Dec 2026): the Runtime Trace mark, colours, sizes, files, the place of each piece from the README to Eclipse, the repository About text; approved mockup in `branding/logo-mockup.html` | README header done; Eclipse icons and update-site page next |
| [sample-report-scenarios.md](sample-report-scenarios.md) | **Sample reports** (29 Nov 2026): the seven invented runs in `docs/samples/` and the programs and bugs that would make real runs look like them | Samples built; scenarios open |

What each feature does today: [features](../user/features.md); where its code is: [feature-to-code map](../developer/feature-code-map.md). The earlier outside design of the live view and report and the requirements of 24 Nov were removed on 3 Dec 2026 (built, then replaced by activity-layout.md); they are in the git history.
