package org.learningfromexperience.agentdebug.report.activity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.learningfromexperience.agentdebug.report.format.Json;

/**
 * Unit tests (JUnit 5) for {@link ClaudeHookEvents} and the {@code hookStep} event of {@link ActivityStore}
 * (CH-U1 to CH-U6, OPEN-88): what Claude Code's hooks send becomes steps of the right investigation. The hook bodies
 * have the fields seen with {@code dev-e2e/HookProbe.java} on 5 Dec 2026. No Claude, no Eclipse.
 *
 * @author Ayan Dutta
 */
class ClaudeHookEventsTest {

    private static final String OK = "{\"status\":\"success\"}";
    private static final Instant T0 = Instant.parse("2026-12-05T06:50:00Z");

    private static String enc(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static ActivityStore storeWith(String id, String client) {
        ActivityStore store = new ActivityStore();
        assertEquals(OK, store.accept(enc("{\"type\":\"investigationStarted\",\"investigationId\":\"" + id + "\",\"at\":\""
                + T0.plusSeconds(10) + "\",\"mode\":\"NORMAL\",\"client\":\"" + client + "\",\"request\":\"confirm fails\","
                + "\"requestExact\":false}")));
        return store;
    }

    private static Map<String, Object> hook(String json) {
        return Json.obj(Json.parse(json));
    }

    private static int feed(ActivityStore store, ClaudeHookEvents.Outcome outcome) {
        for (String e : outcome.events()) assertEquals(OK, store.accept(enc(e)), e);
        return outcome.events().size();
    }

    private static ActivityStore.Investigation inv(ActivityStore store, String id) {
        return store.investigations().stream().filter(i -> i.id().equals(id)).findFirst().orElseThrow();
    }

    private static final String BEGIN = "{\"session_id\":\"s1\",\"hook_event_name\":\"PostToolUse\","
            + "\"tool_name\":\"mcp__eclipse-debugger__begin_debug_investigation\",\"tool_input\":{\"request\":\"x\"},"
            + "\"tool_response\":[{\"type\":\"text\",\"text\":\"{\\\"status\\\":\\\"success\\\",\\\"investigationId\\\":\\\"inv-1\\\"}\"}]}";

    @Test
    @DisplayName("CH-U1 the begin ties the conversation; the prompt sent before it becomes 'your prompt'; replies, answers and shell commands follow")
    void chU1() {
        ClaudeHookEvents hooks = new ClaudeHookEvents();
        // The prompt arrives before the investigation exists: kept.
        ActivityStore empty = new ActivityStore();
        assertEquals(0, feed(empty, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"UserPromptSubmit\","
                + "\"prompt\":\"Confirming ORD-1001 fails. Debug it.\"}"), empty, T0)));
        ActivityStore store = storeWith("inv-1", "claude-code 2.1.337");
        assertEquals(1, feed(store, hooks.handle(hook(BEGIN), store, T0.plusSeconds(11))), "the kept prompt");
        assertEquals(1, feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"Stop\","
                + "\"last_assistant_message\":\"Shall I send the request?\"}"), store, T0.plusSeconds(20))));
        assertEquals(1, feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"UserPromptSubmit\","
                + "\"prompt\":\"Send it yourself.\"}"), store, T0.plusSeconds(30))));
        assertEquals(1, feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"PostToolUse\","
                + "\"tool_name\":\"Bash\",\"tool_input\":{\"command\":\"curl -H 'Authorization: Bearer abc123' -X POST "
                + "http://localhost:8085/api/orders/ORD-1001/confirm\"},\"tool_response\":{\"stdout\":\"{\\\"status\\\":500}\","
                + "\"stderr\":\"\",\"interrupted\":false},\"duration_ms\":8100}"), store, T0.plusSeconds(40))));
        List<ActivityStore.Step> steps = inv(store, "inv-1").steps();
        assertEquals(4, steps.size());
        assertEquals("You: Confirming ORD-1001 fails. Debug it.", steps.get(0).title());
        assertEquals(T0.toString(), steps.get(0).startedAt(), "at the time it was sent");
        assertTrue(steps.get(0).details().contains("Message: from you, your prompt"));
        assertTrue(steps.get(0).details().contains(ClaudeHookEvents.SOURCE));
        assertTrue(steps.get(1).details().contains("Message: from agent (Claude), answer, waiting for you"));
        assertTrue(steps.get(2).details().contains("Message: from you, your reply"));
        ActivityStore.Step shell = steps.get(3);
        assertEquals("OK", shell.status());
        assertEquals(8100, shell.durationMs());
        assertTrue(shell.title().startsWith("Shell: curl -H 'Authorization: Bearer ******' -X POST"), shell.title());
        assertFalse(String.join("\n", shell.details()).contains("abc123"), "the token is masked everywhere");
        assertEquals("{\"status\":500}", shell.details().get(0), "the output first");
    }

    @Test
    @DisplayName("CH-U2 the first answer after the finish says so and asks for the report to be written again; then the conversation is free")
    void chU2() {
        ActivityStore store = storeWith("inv-1", "claude-code 2.1.337");
        ClaudeHookEvents hooks = new ClaudeHookEvents();
        feed(store, hooks.handle(hook(BEGIN), store, T0.plusSeconds(11)));
        assertEquals(OK, store.accept(enc("{\"type\":\"investigationFinished\",\"investigationId\":\"inv-1\",\"at\":\""
                + T0.plusSeconds(60) + "\",\"outcome\":\"FINISHED\",\"conclusion\":\"c\",\"cleanup\":[],\"reportFile\":\"r.html\"}")));
        ClaudeHookEvents.Outcome last = hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"Stop\","
                + "\"last_assistant_message\":\"Root cause: the audit call marks the transaction rollback-only.\"}"), store, T0.plusSeconds(65));
        assertEquals("inv-1", last.rewriteReportOf());
        feed(store, last);
        assertTrue(inv(store, "inv-1").steps().get(0).details().contains("Message: from agent (Claude), answer, the investigation is finished"));
        // Later: nothing more is added to the finished investigation.
        assertEquals(0, feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"UserPromptSubmit\","
                + "\"prompt\":\"thanks\"}"), store, T0.plusSeconds(70))));
        assertEquals(0, feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"Stop\","
                + "\"last_assistant_message\":\"You're welcome\"}"), store, T0.plusSeconds(71))));
        assertEquals(1, inv(store, "inv-1").steps().size());
    }

    @Test
    @DisplayName("CH-U3 a missed begin: tied to the only open investigation of Claude Code, never to Copilot's or one of two")
    void chU3() {
        String reply = "{\"session_id\":\"s9\",\"hook_event_name\":\"UserPromptSubmit\",\"prompt\":\"go on\"}";
        ActivityStore claude = storeWith("inv-c", "claude-code 2.1.337");
        assertEquals(1, feed(claude, new ClaudeHookEvents().handle(hook(reply), claude, T0.plusSeconds(30))));
        ActivityStore copilot = storeWith("inv-g", "github-copilot 0.22");
        assertEquals(0, feed(copilot, new ClaudeHookEvents().handle(hook(reply), copilot, T0.plusSeconds(30))));
        ActivityStore two = storeWith("inv-a", "claude-code 2.1.337");
        two.accept(enc("{\"type\":\"investigationStarted\",\"investigationId\":\"inv-b\",\"at\":\"" + T0.plusSeconds(12)
                + "\",\"mode\":\"NORMAL\",\"client\":\"claude-code 2.1.337\",\"request\":\"r\",\"requestExact\":false}"));
        assertEquals(0, feed(two, new ClaudeHookEvents().handle(hook(reply), two, T0.plusSeconds(30))));
    }

    @Test
    @DisplayName("CH-U4 a hook step never completes a running tool call, and is not added to an unknown investigation")
    void chU4() {
        ActivityStore store = storeWith("inv-1", "claude-code 2.1.337");
        assertEquals(OK, store.accept(enc("{\"type\":\"stepStarted\",\"investigationId\":\"inv-1\",\"at\":\""
                + T0.plusSeconds(20) + "\",\"kind\":\"STOP\",\"title\":\"Waiting for the program to pause\"}")));
        String shell = ClaudeHookEvents.message("inv-1", T0.plusSeconds(25), false, "send it", "your reply");
        assertEquals(OK, store.accept(enc(shell)));
        List<ActivityStore.Step> steps = inv(store, "inv-1").steps();
        assertEquals(2, steps.size());
        assertTrue(steps.get(0).running(), "the wait is still running");
        assertEquals(OK, store.accept(enc(ClaudeHookEvents.message("inv-x", T0, false, "x", "your reply"))));
        assertEquals(1, store.investigations().size(), "no investigation made up");
    }

    @Test
    @DisplayName("CH-U5 secrets in shell commands are masked; long texts are cut with a note")
    void chU5() {
        assertEquals("curl -u x -H \"Authorization: Bearer ******\" ?token=****** password=******",
                ClaudeHookEvents.mask("curl -u x -H \"Authorization: Bearer ey.J.x\" ?token=abc password=p4ss"));
        assertEquals("echo hi", ClaudeHookEvents.mask("echo hi"));
        ActivityStore store = storeWith("inv-1", "claude-code 2.1.337");
        ClaudeHookEvents hooks = new ClaudeHookEvents();
        feed(store, hooks.handle(hook(BEGIN), store, T0.plusSeconds(11)));
        feed(store, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"Stop\",\"last_assistant_message\":\""
                + "a".repeat(5000) + "\"}"), store, T0.plusSeconds(20)));
        String text = inv(store, "inv-1").steps().get(0).details().get(0);
        assertTrue(text.endsWith("(1000 more characters)"), text.substring(text.length() - 40));
    }

    @Test
    @DisplayName("CH-U6 anything unexpected is ignored: no session, no event name, other tools, garbage")
    void chU6() {
        ActivityStore store = storeWith("inv-1", "claude-code 2.1.337");
        ClaudeHookEvents hooks = new ClaudeHookEvents();
        assertEquals(0, hooks.handle(hook("{\"hook_event_name\":\"Stop\",\"last_assistant_message\":\"x\"}"), store, T0).events().size());
        assertEquals(0, hooks.handle(hook("{\"session_id\":\"s1\"}"), store, T0).events().size());
        assertEquals(0, hooks.handle(hook("{\"session_id\":\"s1\",\"hook_event_name\":\"PostToolUse\",\"tool_name\":\"Read\"}"),
                store, T0).events().size());
        assertEquals(0, hooks.handle(Map.of("session_id", List.of(1)), store, T0).events().size());
        assertNull(hooks.handle(hook("{}"), store, T0).rewriteReportOf());
    }
}
