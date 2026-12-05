import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Test only (OPEN-88, 5 Dec 2026): do Claude Code HTTP hooks declared in a skill's frontmatter reach a local listener,
 * and which events keep firing after the skill was used? Answers that before the Eclipse plugin relies on it.
 *
 * <p>What it does, and nothing else:
 * <ol>
 *   <li>writes a temporary skill {@code ~/.claude/skills/hook-probe/SKILL.md} whose frontmatter declares HTTP hooks for
 *       UserPromptSubmit, Stop and PostToolUse (Bash and the eclipse-debugger tools) to {@code http://127.0.0.1:PORT};</li>
 *   <li>listens on 127.0.0.1 only and prints, for each hook call: the time, the event, the field names, the tool name,
 *       the length of the prompt or answer, and whether a tool result holds an investigation ID. It never prints the
 *       text of prompts, answers, commands or results;</li>
 *   <li>on Ctrl+C (or Enter) removes the temporary skill again. Claude Code's settings files are never touched.</li>
 * </ol>
 *
 * <p>Run from the repository root: {@code java dev-e2e/HookProbe.java} (optional: a port, default 21799).
 *
 * @author Ayan Dutta
 */
public class HookProbe {

    private static final String MARK = "Agentic Debugger hook probe";

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 21799;
        Path skillDir = Path.of(System.getProperty("user.home"), ".claude", "skills", "hook-probe");
        Path skill = skillDir.resolve("SKILL.md");
        if (Files.exists(skill) && !Files.readString(skill).contains(MARK)) {
            System.out.println("Stopped: " + skill + " exists and was not written by this probe. Nothing changed.");
            return;
        }
        String token = HexFormat.of().formatHex(new SecureRandom().generateSeed(16));
        String url = "http://127.0.0.1:" + port + "/hook";
        Files.createDirectories(skillDir);
        Files.writeString(skill, skillText(url, token), StandardCharsets.UTF_8);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> remove(skill, skillDir)));

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/hook", exchange -> handle(exchange, token));
        server.start();
        System.out.println("HOOK PROBE (prints event and field names and lengths only, never the texts)");
        System.out.println("Temporary skill written: " + skill);
        System.out.println("Listening on " + url);
        System.out.println();
        System.out.println("In a NEW Claude Code session (start claude in your test workspace folder):");
        System.out.println("  1. type: /hook-probe");
        System.out.println("  2. type any short prompt, e.g.: say hello");
        System.out.println("  3. type a prompt that runs a shell command, e.g.: run the command 'echo hi' with Bash");
        System.out.println("  4. optional: a short debugging prompt that uses the eclipse-debugger tools");
        System.out.println("  5. press Enter HERE to stop the probe, then type one more prompt in Claude and note whether");
        System.out.println("     Claude Code shows any hook notice or error (the listener is gone by then)");
        System.out.println("Press Enter to stop and remove the temporary skill.");
        System.out.println();
        System.in.read();
        server.stop(0);
        remove(skill, skillDir);
        System.out.println("Stopped. Now do step 5 in Claude, then paste everything above to Claude in chat.");
        System.exit(0);
    }

    private static String skillText(String url, String token) {
        String handler = "        - type: http\n"
                + "          url: " + url + "\n"
                + "          timeout: 5\n"
                + "          headers:\n"
                + "            X-Probe-Token: \"" + token + "\"\n";
        return "---\n"
                + "name: hook-probe\n"
                + "description: " + MARK + " (temporary test). Use only when the user types /hook-probe.\n"
                + "hooks:\n"
                + "  UserPromptSubmit:\n"
                + "    - hooks:\n" + handler
                + "  Stop:\n"
                + "    - hooks:\n" + handler
                + "  PostToolUse:\n"
                + "    - matcher: \"Bash|mcp__eclipse-debugger__.*\"\n"
                + "      hooks:\n" + handler
                + "---\n\n"
                + "This is a temporary test skill. Reply with exactly: Hook probe active.\n";
    }

    private static void remove(Path skill, Path dir) {
        try {
            if (Files.exists(skill) && Files.readString(skill).contains(MARK)) Files.delete(skill);
            Files.deleteIfExists(dir);
        } catch (IOException | RuntimeException ignored) {
            // Already gone, or someone else's file: leave it.
        }
    }

    private static void handle(HttpExchange exchange, String token) throws IOException {
        try (exchange) {
            String time = LocalTime.now().truncatedTo(ChronoUnit.SECONDS).toString();
            if (!token.equals(exchange.getRequestHeaders().getFirst("X-Probe-Token"))) {
                System.out.println(time + "  (call without the right token: ignored)");
                exchange.sendResponseHeaders(403, -1);
                return;
            }
            String body;
            try (InputStream in = exchange.getRequestBody()) {
                body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            exchange.sendResponseHeaders(200, -1);   // empty 2xx: success, nothing added to Claude's context
            Object parsed;
            try {
                parsed = new Json(body).value();
            } catch (RuntimeException notJson) {
                System.out.println(time + "  (body not JSON, " + body.length() + " characters)");
                return;
            }
            if (!(parsed instanceof Map<?, ?> m)) return;
            StringBuilder line = new StringBuilder(time).append("  ").append(m.get("hook_event_name"));
            if (m.get("tool_name") != null) line.append("  tool=").append(m.get("tool_name"));
            if (m.get("prompt") instanceof String p) line.append("  prompt: ").append(p.length()).append(" chars");
            if (m.get("last_assistant_message") instanceof String a) line.append("  answer: ").append(a.length()).append(" chars");
            if (m.get("tool_response") != null) {
                String r = String.valueOf(m.get("tool_response"));
                line.append("  result: ").append(r.length()).append(" chars")
                        .append(r.contains("investigationId") ? ", has investigationId" : "");
            }
            Object session = m.get("session_id");
            if (session != null) line.append("  session=").append(String.valueOf(session), 0, Math.min(8, String.valueOf(session).length()));
            if (m.get("agent_id") != null) line.append("  (inside a subagent)");
            System.out.println(line);
            System.out.println("          fields: " + new ArrayList<>(((Map<?, ?>) m).keySet()));
        }
    }

    /** Minimal JSON reader: objects, arrays, strings, numbers, true, false, null. */
    static final class Json {
        private final String s;
        private int i;

        Json(String s) {
            this.s = s;
        }

        Object value() {
            ws();
            char c = s.charAt(i);
            if (c == '{') {
                i++;
                Map<String, Object> m = new LinkedHashMap<>();
                ws();
                if (s.charAt(i) == '}') { i++; return m; }
                while (true) {
                    ws(); String k = str(); ws(); expect(':'); m.put(k, value()); ws();
                    if (s.charAt(i) == ',') { i++; continue; }
                    expect('}'); return m;
                }
            }
            if (c == '[') {
                i++;
                List<Object> l = new ArrayList<>();
                ws();
                if (s.charAt(i) == ']') { i++; return l; }
                while (true) {
                    l.add(value()); ws();
                    if (s.charAt(i) == ',') { i++; continue; }
                    expect(']'); return l;
                }
            }
            if (c == '"') return str();
            if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (s.startsWith("null", i)) { i += 4; return null; }
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (start == i) throw new IllegalArgumentException("bad value at " + i);
            return Double.parseDouble(s.substring(start, i));
        }

        private String str() {
            expect('"');
            StringBuilder b = new StringBuilder();
            while (true) {
                char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c != '\\') { b.append(c); continue; }
                char e = s.charAt(i++);
                switch (e) {
                    case 'n' -> b.append('\n');
                    case 't' -> b.append('\t');
                    case 'r' -> b.append('\r');
                    case 'b' -> b.append('\b');
                    case 'f' -> b.append('\f');
                    case 'u' -> { b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; }
                    default -> b.append(e);
                }
            }
        }

        private void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        private void expect(char c) {
            if (i >= s.length() || s.charAt(i) != c) throw new IllegalArgumentException("expected " + c + " at " + i);
            i++;
        }
    }
}
