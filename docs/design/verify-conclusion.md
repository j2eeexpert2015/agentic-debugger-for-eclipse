# Verify the conclusion with the debugger (OPEN-82, proposed 30 Nov 2026)

**Status: design and mockup only, not implemented.** Agreed with Ayan on 30 Nov 2026 (02:35–02:46); mockup agreed 02:50; **parked** 02:51, to be taken up later.

## Idea

At the end of an investigation the agent states a root cause and a wrong value ("`discountRate` is 0.0, expected
0.1"). Today that is the agent's word. **Verify** lets the plugin check it **itself**, independently of the agent: it
repeats the agent's key step (same program, same breakpoint and condition, same input), reads the value at the stop and
compares it with what the agent claimed. After the user fixes the code, the same check compares with the **expected**
value and the program's result, so the fix is confirmed too.

Everything a check needs is already recorded in the investigation:

| Needed | Recorded today |
|---|---|
| Which program | the launch step (`start_java_application`: project, main type; JUnit: test class/method; Boot: launch) |
| Where to stop, for which case | the agent's breakpoint (`set_conditional_breakpoint`: type, line, condition) |
| Which value, claimed and expected | the agent's analysis: `trackedValue` (name, expected, actual) |
| The input that triggers it (Boot) | the recorded HTTP request (method, path, body) |

## Flow (both scenarios)

1. **Debug with the agent** (as today): prompt, investigation, Conclusion.
2. **Verify the cause** (button in the Conclusion, live view only): runs the check, compares with the agent's wrong value.
3. **Fix** the code (the user, or the agent if allowed), save.
4. **Verify the fix** (same button): runs the check again, compares with the expected value and the program's result.

The Conclusion gets a **Verification** block (by the debugger): one row per check (Cause, Fix) with time and
result: ✓ Confirmed / ✗ Not confirmed (with the value the debugger saw) / not checked yet. The HTML report is written
again with that block, so the record shows it.

## Scenario 1: plain Java (examples `phase-one-debugging`, OrderBatchApplication)

Bug: order 1057 gets no 10 % discount; prints `Order 1057 total: 120.00`.

- Agent: breakpoint `OrderCalculator:6` when `orderId == 1057`; `discountRate = 0.0`; root cause line 5, `discountPercent / 100`
  is integer division; expected 0.1.
- Verify the cause: launch OrderBatchApplication in debug, same breakpoint and condition, read `discountRate` → 0.0 →
  ✓ Confirmed. Breakpoint removed, launch terminated.
- Fix: line 5 → `discountPercent / 100.0`.
- Verify the fix: same check → `discountRate = 0.1` (expected) and the output contains `Order 1057 total: 108.00` → ✓.

## Scenario 2: Spring Boot (examples `spring-boot-debugging`, quote service)

Bug: `POST /orders/quote` `{"quantity":2,"unitPrice":50,"discountPercent":10}` returns `{"total":100.00}`, expected
`90.00`; `OrderService.quote`: `int rate = percent / 100;` is integer division.

- Agent: starts the app in debug, breakpoint in `OrderService.quote` after the `rate` line, sends the request; `rate = 0`.
- Verify the cause: start (or reuse) the app in debug, same breakpoint, **send the recorded request again**, read `rate`
  → 0 → ✓, and the response `total 100.00`.
- Fix: a decimal rate.
- Verify the fix: same request → rate 0.1 and response `{"total":90.00}` → ✓.

## Rules

- **Asks first:** the program runs again (files, services, data). Same kind of confirmation as OPEN-58.
- **Save first:** Verify the fix runs the saved code; unsaved editors are reported.
- **Plain Java and JUnit first;** Spring Boot (the recorded HTTP request) second.
- **No pause at the claimed place:** the check uses the line after the agent's root-cause line; reported as such.
- **Own breakpoints and launch only;** removed and terminated afterwards, the user's are left alone.
- **Live view only** (the HTML file cannot run anything); the report file shows the results once a check ran.

## Mockups (in the chat session, 30 Nov)

`verify-a-before.png` (not checked yet, "Verify the cause"), `verify-b-cause.png` (cause confirmed, "Verify the fix"),
`verify-c-fix.png` (both confirmed), `verify-d-notconfirmed.png` (the debugger saw a different value).
