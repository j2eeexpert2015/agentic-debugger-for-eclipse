package org.learningfromexperience.eclipse.agentdebug.bridge;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * OPEN-85 (30 Nov): agent breakpoints that Eclipse was told not to put into a class generated at runtime, and the note
 * that tells the agent and the report about it.
 *
 * <p>Eclipse puts a line breakpoint of {@code a.b.Service} into every loaded class named {@code a.b.Service$...},
 * because such a name usually means a nested class. A framework's runtime subclass has such a name too, for example
 * Spring's proxy {@code a.b.Service$$SpringCGLIB$$0}. It has no line numbers, so the install fails and Eclipse opens a
 * modal "Unable to install breakpoint ... Absent Line Number Information" dialog from its debugger event thread: the
 * program and every debug event wait until someone clicks OK (seen 30 Nov, order-confirmation run v2: 18 minutes, no
 * stop). {@code GeneratedClassBreakpointFilter} answers "do not install" for those classes and records the skip here;
 * the next reply the agent reads carries it ({@link #withNote}).
 *
 * <p>Plain Java on purpose: no Eclipse imports, so it can be unit-tested without Eclipse.
 *
 * @author Ayan Dutta
 */
public final class GeneratedClassSkips {

    /** The JSON field of a reply that lists the skips. */
    public static final String FIELD = "skippedInGeneratedClasses";

    /**
     * Replies that carry the note: the commands of the agent's own tool calls during a run. Commands the MCP server
     * sends by itself (status checks, the report's lookups) do not take it, so the agent never misses it.
     */
    static final Set<String> CARRIERS = Set.of(
            "WAIT_FOR_STOP", "GET_PROCESS_OUTPUT", "GET_THREADS", "GET_STACK", "GET_VARIABLES", "EXPAND_VARIABLE",
            "GET_DEBUG_STATE", "GET_JUNIT_RESULTS", "CONTROL_DEBUG", "EVALUATE_EXPRESSION", "SET_BREAKPOINT",
            "SET_CONDITIONAL_BREAKPOINT", "SET_TRACEPOINT", "SET_EXCEPTION_BREAKPOINT", "REMOVE_BREAKPOINT",
            "START_JAVA_APPLICATION", "START_JUNIT_TEST", "START_DEBUG", "RESTART_DEBUG");

    /** Markers of runtime subclasses that use a single '$' (Hibernate, Byte Buddy, Mockito). */
    private static final String[] SINGLE_DOLLAR_MARKERS = {"$HibernateProxy$", "$ByteBuddy$", "$MockitoMock$"};

    private record Skip(String breakpointClass, Set<Integer> lines) { }

    private static final Map<String, Skip> PENDING = new LinkedHashMap<>();

    private GeneratedClassSkips() {
    }

    /**
     * Whether {@code loadedClass} is a class generated at runtime as a subclass of {@code breakpointClass} (both
     * fully qualified): {@code Service$$...} (Spring CGLIB, older {@code $$EnhancerBySpringCGLIB$$}), or
     * {@code Service$HibernateProxy$...}, {@code $ByteBuddy$}, {@code $MockitoMock$}. A real nested or anonymous
     * class ({@code Service$Inner}, {@code Service$1}) is not.
     */
    public static boolean isGenerated(String breakpointClass, String loadedClass) {
        if (breakpointClass == null || loadedClass == null || breakpointClass.isEmpty()
                || loadedClass.length() <= breakpointClass.length() || !loadedClass.startsWith(breakpointClass))
            return false;
        String rest = loadedClass.substring(breakpointClass.length());
        if (rest.startsWith("$$")) return true;
        for (String marker : SINGLE_DOLLAR_MARKERS) if (rest.startsWith(marker)) return true;
        return false;
    }

    /** Records that the breakpoint at {@code line} of {@code breakpointClass} was not put into {@code generatedClass}. */
    public static synchronized void record(String breakpointClass, String generatedClass, int line) {
        if (breakpointClass == null || generatedClass == null) return;
        PENDING.computeIfAbsent(generatedClass, g -> new Skip(breakpointClass, new TreeSet<>())).lines().add(line);
    }

    /**
     * The reply with the pending skips added as the last field ({@value #FIELD}), when the command carries notes and
     * the reply is a JSON object; the skips are then forgotten. Any other reply is returned unchanged.
     */
    static synchronized String withNote(String command, String response) {
        if (PENDING.isEmpty() || response == null || !CARRIERS.contains(command)) return response;
        String r = response.strip();
        if (!r.startsWith("{") || !r.endsWith("}") || r.contains("\"" + FIELD + "\"")) return response;
        StringBuilder items = new StringBuilder();
        for (var entry : PENDING.entrySet()) {
            if (items.length() > 0) items.append(',');
            items.append("{\"generatedClass\":\"").append(json(entry.getKey()))
                    .append("\",\"breakpointClass\":\"").append(json(entry.getValue().breakpointClass()))
                    .append("\",\"lines\":").append(entry.getValue().lines().toString().replace(" ", "")).append('}');
        }
        PENDING.clear();
        String body = r.substring(0, r.length() - 1).stripTrailing();
        String field = "\"" + FIELD + "\":[" + items + "],\"" + FIELD + "Note\":\"Your breakpoints were not put into"
                + " these classes: they are generated at runtime (for example a Spring proxy) and have no line numbers."
                + " The breakpoints stay in the breakpoint class and stop there as usual.\"";
        return body + (body.endsWith("{") ? "" : ",") + field + "}";
    }

    /** Forgets every pending skip (tests). */
    static synchronized void clear() {
        PENDING.clear();
    }

    private static String json(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
