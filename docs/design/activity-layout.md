# Agent Activity and report: one page (layout C4)

**OPEN-81, 29 Nov 2026.** Agreed with Ayan through mockups A, B, C and finally C4 (`claude/live-view-redesign.md` in
the claude.ai project holds the history). This file describes what is built.

## One renderer, two outputs

The Agent Activity view and the HTML report are the **same JavaScript app** drawing the **same JSON model**.

| Output | Java | What it contains |
|---|---|---|
| Live view (Eclipse, SWT Browser) | `ActivityApp.shell(dark)` once, then `ActivityApp.update(inv, dropped, zone)` on every change | shell: CSS + empty page + script; update: `adUpdate({...});` |
| HTML report (MCP server, `ReportReplay`) | `ActivityApp.report(inv, dropped, zone, product)` | one self-contained file: CSS, `window.AD_MODEL = {...}`, script, and a `<noscript>` copy of the old report |

Files: `report/src/main/java/.../report/activity/ActivityApp.java`, resources `activity-app.js` and
`activity-app.css` next to it (packed in the report jar, which is on the plugin's Bundle-ClassPath and a dependency of
the MCP server). Tests: `ActivityAppTest` AA-U1 to AA-U4.

`ActivityPage`, `FlowPage` and `SequencePage` stay for now: `ActivityPage.report` gives the `<noscript>` fallback and
the page title, `ActivityPage.text` the text-only view, `ActivityPage.js` the toast. The rest of them is removed after
the trial.

## Model

Written by `ActivityApp.model`. `<`, `>` and `&` are written as `<`, `>`, `&`, so the model is safe
inside `<script>`. Fields: `live`, `dropped`, `product`, `none` (no investigation yet), `id`, `mode`, `client`,
`request`, `requestExact`, `skill`, `model`, `effort`, `title`, `startedAt`, `finishedAt`, `outcome`, `conclusion`,
`cleanup`, `analysis` (the agent's JSON, re-serialized), `program`, `programWhere`, `lastActivity` (live only, so a
report rebuilt from the events is identical, HW-U6), `hasReport`, `droppedSteps`, `steps[]` (`kind`, `title`,
`status`, `ms`, `start`, `end` when finished, `details`). Times are epoch milliseconds.

The script derives everything else from the steps (`build()`): pauses (thread, frames, variable tables), inspected
fields, the call log, the timeline blocks and the runtime sequence. Nothing is specific to one application.

## Layout

Layout A (30 Nov 2026; until then C4 with the Timeline on the left and the agent part on the right):

- **Top (sticky):** the status row (badge with blinking dot, text, time, replay controls and speed 0.5x to 8x after the
  finish, *Stop investigation & clean up* while live, *Open report* / *Clear* in the view after the finish, Follow,
  Dark/Light), and under it the **drag bar** ("Drag to any moment": a slider over the call-log rows, red ticks at
  breakpoint hits, a label with time and call; dragging moves the whole page). Below: the prompt in a wrapping box and
  "REPORTED BY THE AGENT (agent)" with Version / Model / Skill / Effort boxes.
- **Left (about 58 %):** *Agent and debugger* (agent diagram with the call log beside it, fixed height, scrolls inside),
  then *Debugging* (Timeline of one-line blocks with time ranges; the current pause blinks; the Conclusion is open
  and folds with its arrow; folded it glows). Each status in the top row has its own colour; FINISHED is the badge alone.
- **Right (about 42 %):** *All tool calls* (one row per call with result, tool, time and duration; the current call is
  highlighted during replay), then *Runtime sequence* with *Pauses* and *Call path*.
- **Narrow (the docked view):** one column in that order.
- Every section folds on its own. A click on a block, box or row opens a movable, resizable popup; a call-log row also
  highlights its Timeline block.
- **Call log columns:** time with tenths, direction, kind (Request / Response / Event / Idle), route (short in the row,
  full in the tooltip and popup), tool, duration; the first two rows are `begin_debug_investigation`.
- **Style:** light by default, six font sizes 20 / 17 / 14 / 13 mono / 12 / 10.5; blinking 1.6 s, synced to the clock.

## Where the view is

Own window (default) or the docked view (Preferences > Agentic Debugger). Opened from the agent status in the status
bar (bottom left), or **by itself when an investigation starts** unless "Open Agent Activity when an investigation
starts" is off (on by default since 30 Nov 00:09; `PerspectivePolicy.OPEN_ACTIVITY_ON_START`). With that on, the own window is prepared at Eclipse start
(created visible but parked off-screen; created hidden, Edge drew nothing) and closing it only parks it, so it shows at once without a new browser; it never takes the keyboard. It
first opens at the bottom left of the Eclipse window, then where the user last put it. (The tabs in the top-right
stacks, `activity-app-4` to `-10`, were removed again on 30 Nov.)

Replay works in the view too, after the investigation finishes. In the view only (never in the report file), the status
row also has *Open report* and *Clear* after the finish: Clear empties the view until the agent starts the next
investigation, which then shows live; *Show the last one again* undoes it. Clear works per window.

## Contract with ActivityPanel

`adUpdate` must exist (the panel checks `typeof adUpdate` before sending updates), `adToast(text)`, and
`adAction(name, a, b)` with `open` (class, line), `openReport`, `stop`, `theme` (`light`/`dark`). In a report file
`adAction` does not exist: source links are plain text and Stop/Follow/Open report are not shown.

## Not checked yet (trial)

Eclipse's Edge/WebView2 rendering (CSS `zoom`, `color-mix`), the theme preference, the actions, the MCP server's report
output, CI. Debugger events have no own timestamps yet; their times come from the steps.
