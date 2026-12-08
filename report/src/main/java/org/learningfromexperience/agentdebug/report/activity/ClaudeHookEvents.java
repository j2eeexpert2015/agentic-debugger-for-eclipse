package org.learningfromexperience.agentdebug.report.activity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.learningfromexperience.agentdebug.report.ActivityEvents;
import org.learningfromexperience.agentdebug.report.Redaction;
import org.learningfromexperience.agentdebug.report.ReportEvent;
import org.learningfromexperience.agentdebug.report.format.Json;

/**
 * OPEN-88 (Ayan, 5 Dec 2026; mockup {@code hooks-mockup-2.html}): turns what Claude Code's hooks send into steps of the
 * investigation they belong to: your prompts and replies, the agent's answers, and the shell commands it ran itself.
 * The hooks are declared in the eclipse-debugger skill, so they only fire in a conversation that used the skill
 * (checked with {@code dev-e2e/HookProbe.java} on 5 Dec: HTTP hooks in a skill's header work and keep firing for later
 * prompts; the prompt that loads the skill itself is not sent).
 *
 * <p><b>Which investigation.</b> A conversation ({@code session_id}) is tied to an investigation when its call of
 * {@code begin_debug_investigation} returns (PostToolUse, the result holds the investigation's ID). If that was missed,
 * and exactly one investigation of Claude Code is open, that one. A prompt sent before that is kept and becomes "your
 * prompt" when the tie is made (the exact words, which the agent otherwise passes on in its own words).
 *
 * <p><b>What becomes a step</b> (type {@code hookStep}, never a tool call, see {@link ActivityStore}):
 * <ul>
 *   <li>UserPromptSubmit while the investigation is open: "your reply";</li>
 *   <li>Stop: the agent's answer; "waiting for you" while open, "the investigation is finished" for the first answer
 *       after the finish, after which the conversation is no longer tied (a new prompt waits for the next begin) and
 *       the report is to be written again ({@link Outcome#rewriteReportOf()});</li>
 *   <li>PostToolUse of Bash while open: "Shell: command", with the first output line and the time it took.</li>
 * </ul>
 * Texts are kept whole up to {@value #MAX_TEXT} characters; in shell commands, values after words such as token or
 * password are masked ({@link Redaction}). Anything unexpected is ignored, never an error.
 *
 * <p>Thread-safe; plain Java, unit tests CH-U1.. in {@code ClaudeHookEventsTest}.
 *
 * @author Ayan Dutta
 */
public final class ClaudeHookEvents {

    /** The technical line that marks a step as coming from the hooks; the page looks for it. */
    public static final String SOURCE = "Source: Claude Code hook (eclipse-debugger skill)";
    static final String YOUR_PROMPT = "your prompt";
    static final String YOUR_REPLY = "your reply";
    static final String ANSWER_OPEN = "answer, waiting for you";
    static final String ANSWER_FINISHED = "answer, the investigation is finished";
    static final String AGENT = "agent (Claude)";
    static final int MAX_TEXT = 4_000;
    static final int MAX_TITLE = 160;
    /** A prompt kept before the tie counts only when it came this soon before the investigation began. */
    static final long PROMPT_BEFORE_MILLIS = 30 * 60 * 1000L;

    private static final Pattern INVESTIGATION_ID = Pattern.compile("investigationId\\\\?\"\\s*:\\s*\\\\?\"([^\"\\\\]+)");
    private static final Pattern SECRET_ARG = Pattern.compile(
            "(?i)((?:authorization|token|password|passwd|secret|api[_-]?key|credential)[\\w-]*\"?\\s*[:=]\\s*(?:bearer\\s+|basic\\s+)?)([^\\s\"'&,;]+)");

    /** What one hook gave: events for {@link ActivityStore#accept} (plain JSON) and a report to write again. */
    public record Outcome(List<String> events, String rewriteReportOf) {
        static final Outcome NOTHING = new Outcome(List.of(), null);
    }

    private record Pending(String text, Instant at) { }

    /** session_id -> investigation ID */
    private final Map<String, String> tied = new HashMap<>();
    /** session_id -> the last prompt sent while the conversation was not tied */
    private final Map<String, Pending> pending = new HashMap<>();

    /** One hook call (its JSON body, already parsed). Never throws. */
    public synchronized Outcome handle(Map<String, Object> hook, ActivityStore store, Instant now) {
        try {
            return handleOrThrow(hook, store, now);
        } catch (RuntimeException unexpected) {
            return Outcome.NOTHING;
        }
    }

    private Outcome handleOrThrow(Map<String, Object> hook, ActivityStore store, Instant now) {
        String session = Json.str(hook.get("session_id"));
        String event = Json.str(hook.get("hook_event_name"));
        if (session == null || event == null) return Outcome.NOTHING;
        List<String> events = new ArrayList<>();
        String tool = Json.str(hook.get("tool_name"));

        // 1. Tie the conversation to an investigation.
        ActivityStore.Investigation inv = find(store, tied.get(session));
        if ("PostToolUse".equals(event) && tool != null && tool.endsWith("__begin_debug_investigation")) {
            Matcher m = INVESTIGATION_ID.matcher(String.valueOf(hook.get("tool_response")));
            ActivityStore.Investigation begun = m.find() ? find(store, m.group(1)) : null;
            if (begun != null) {
                tie(session, begun, events);
                return new Outcome(events, null);
            }
        }
        if (inv == null) {
            ActivityStore.Investigation only = onlyOpenOfClaude(store);
            if (only != null && !tied.containsValue(only.id()) && !"Stop".equals(event)) {
                tie(session, only, events);
                inv = only;
            }
        }

        // 2. The step.
        switch (event) {
            case "UserPromptSubmit" -> {
                String text = text(hook.get("prompt"));
                if (text == null) break;
                if (inv != null && !inv.finished()) {
                    events.add(message(inv.id(), now, false, text, YOUR_REPLY));
                } else {
                    if (inv != null) tied.remove(session);   // a new prompt after the finish: wait for the next begin
                    pending.put(session, new Pending(text, now));
                }
            }
            case "Stop" -> {
                String text = text(hook.get("last_assistant_message"));
                if (inv == null || text == null) break;
                if (!inv.finished()) {
                    events.add(message(inv.id(), now, true, text, ANSWER_OPEN));
                } else {
                    events.add(message(inv.id(), now, true, text, ANSWER_FINISHED));
                    tied.remove(session);
                    return new Outcome(events, inv.id());
                }
            }
            case "PostToolUse" -> {
                if (inv == null || inv.finished() || !"Bash".equals(tool)) break;
                events.add(shell(inv.id(), now, hook));
            }
            default -> { }
        }
        return events.isEmpty() ? Outcome.NOTHING : new Outcome(events, null);
    }

    private void tie(String session, ActivityStore.Investigation inv, List<String> events) {
        tied.put(session, inv.id());
        Pending p = pending.remove(session);
        if (p == null) return;
        Instant began = instant(inv.startedAt());
        if (began != null && p.at().isAfter(began.minusMillis(PROMPT_BEFORE_MILLIS)) && !p.at().isAfter(began.plusSeconds(5)))
            events.add(message(inv.id(), p.at(), false, p.text(), YOUR_PROMPT));
    }

    private static ActivityStore.Investigation find(ActivityStore store, String id) {
        if (id == null) return null;
        for (ActivityStore.Investigation inv : store.investigations()) if (id.equals(inv.id())) return inv;
        return null;
    }

    private static ActivityStore.Investigation onlyOpenOfClaude(ActivityStore store) {
        ActivityStore.Investigation only = null;
        for (ActivityStore.Investigation inv : store.investigations()) {
            if (inv.finished()) continue;
            if (only != null) return null;
            only = inv;
        }
        if (only == null || only.client() == null) return null;
        return only.client().strip().toLowerCase(Locale.ROOT).startsWith("claude-code") ? only : null;
    }

    static String message(String id, Instant at, boolean fromAgent, String text, String kind) {
        String line = text.strip().replaceAll("\\s+", " ");
        if (line.length() > MAX_TITLE) line = line.substring(0, MAX_TITLE) + "…";
        String title = (fromAgent ? "Agent (Claude): " : "You: ") + line;
        return ActivityEvents.hookStep(id, at.toString(), ReportEvent.StepKind.OTHER.name(),
                ReportEvent.StepStatus.INFO.name(), title,
                List.of(text, ReportEvent.TECHNICAL_DETAILS,
                        "Message: " + (fromAgent ? "from " + AGENT + ", " : "from you, ") + kind, SOURCE), 0);
    }

    private static String shell(String id, Instant now, Map<String, Object> hook) {
        Map<String, Object> input = Json.obj(hook.get("tool_input"));
        String command = mask(String.valueOf(input.getOrDefault("command", "")).strip());
        String oneLine = command.replaceAll("\\s+", " ");
        if (oneLine.length() > 200) oneLine = oneLine.substring(0, 200) + "…";
        Object response = hook.get("tool_response");
        String out;
        boolean failed = false;
        if (response instanceof Map<?, ?> r) {
            String stdout = Json.str(r.get("stdout")), stderr = Json.str(r.get("stderr"));
            out = stdout != null && !stdout.isBlank() ? stdout : stderr == null ? "" : stderr;
            failed = Boolean.TRUE.equals(r.get("interrupted"));
        } else {
            out = response == null ? "" : String.valueOf(response);
        }
        out = Redaction.shorten(mask(out.strip()));
        long ms = hook.get("duration_ms") instanceof Number n ? Math.max(0, n.longValue()) : 0;
        List<String> details = new ArrayList<>();
        if (!out.isEmpty()) details.add(out);
        details.add(ReportEvent.TECHNICAL_DETAILS);
        details.add("Tool: Bash");
        details.add("Command: " + command);
        details.add(SOURCE);
        return ActivityEvents.hookStep(id, now.toString(), ReportEvent.StepKind.OTHER.name(),
                (failed ? ReportEvent.StepStatus.FAILED : ReportEvent.StepStatus.OK).name(),
                oneLine.isEmpty() ? "Shell command" : "Shell: " + oneLine, details, ms);
    }

    /** Values after a secret-sounding word ("Authorization: Bearer x", "token=x", "password: x") become ******. */
    static String mask(String text) {
        return text == null ? "" : SECRET_ARG.matcher(text).replaceAll("$1" + Redaction.MASK);
    }

    private static String text(Object value) {
        String s = Json.str(value);
        if (s == null || s.isBlank()) return null;
        s = s.strip();
        return s.length() > MAX_TEXT ? s.substring(0, MAX_TEXT) + "… (" + (s.length() - MAX_TEXT) + " more characters)" : s;
    }

    private static Instant instant(String value) {
        try {
            return value == null ? null : Instant.parse(value);
        } catch (RuntimeException unparsable) {
            return null;
        }
    }
}
