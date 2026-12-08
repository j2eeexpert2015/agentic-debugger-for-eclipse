package org.learningfromexperience.eclipse.agentdebug.bridge;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.learningfromexperience.agentdebug.report.ActivityEvents;
import org.learningfromexperience.agentdebug.report.activity.ActivityApp;
import org.learningfromexperience.agentdebug.report.activity.ActivityStore;
import org.learningfromexperience.agentdebug.report.activity.ClaudeHookEvents;
import org.learningfromexperience.agentdebug.report.format.Json;
import org.learningfromexperience.eclipse.agentdebug.integration.ClaudeHookSetup;
import org.learningfromexperience.eclipse.agentdebug.ui.ActivityLook;

/**
 * OPEN-88 (Ayan, 5 Dec 2026): receives the Claude Code hooks declared in the eclipse-debugger skill
 * ({@link ClaudeHookSetup}) on {@code 127.0.0.1:<bridge port + 1>/claude-hooks} and turns them into steps of Agent
 * Activity ({@link ClaudeHookEvents}). When the agent's last answer arrives after the finish, the report file the MCP
 * server wrote is written again from Eclipse's copy of the investigation, so it holds the conversation too.
 *
 * <p>A deliberately small HTTP/1.1 reader (POST with Content-Length or chunked body, at most 1 MB, 5 s to send it)
 * instead of the JDK's HTTP server, whose package an Eclipse plugin cannot rely on. Answers 200 with an empty body
 * at once (Claude Code: success, nothing added to the conversation), 403 without the token, 404 elsewhere. Loopback
 * only. Never disturbs debugging: every failure is swallowed.
 *
 * @author Ayan Dutta
 */
public final class ClaudeHookServer implements AutoCloseable {

    static final int MAX_BODY = 1024 * 1024;
    private static final int READ_TIMEOUT_MS = 5_000;
    private static final int REPORT_WAIT_MS = 10_000;

    private final int port;
    private final String token;
    private final ClaudeHookEvents hooks = new ClaudeHookEvents();
    private ServerSocket socket;
    private ThreadPoolExecutor workers;

    public ClaudeHookServer(int port, String token) {
        this.port = port;
        this.token = token;
    }

    /** Starts listening; throws when the port is taken (then the conversation is simply not shown). */
    public synchronized void start() throws IOException {
        if (socket != null) return;
        socket = new ServerSocket(port, 20, InetAddress.getLoopbackAddress());
        workers = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(64), r -> {
            Thread t = new Thread(r, "Eclipse-AgentDebug-ClaudeHooks");
            t.setDaemon(true);
            return t;
        });
        workers.allowCoreThreadTimeOut(true);
        Thread accept = new Thread(this::acceptAll, "Eclipse-AgentDebug-ClaudeHooks-Accept");
        accept.setDaemon(true);
        accept.start();
        System.out.println("[Eclipse Agentic Debugger] Claude Code hooks: listening on 127.0.0.1:" + port);
    }

    private void acceptAll() {
        ServerSocket server = socket;
        while (server != null && !server.isClosed()) {
            try {
                Socket client = server.accept();
                try {
                    workers.execute(() -> serve(client));
                } catch (RejectedExecutionException busy) {
                    client.close();
                }
            } catch (IOException closedOrFailed) {
                if (server.isClosed()) return;
            }
        }
    }

    private void serve(Socket client) {
        Request request = null;
        try (client) {
            client.setSoTimeout(READ_TIMEOUT_MS);
            request = Request.read(client.getInputStream());
            int status = request == null ? 400 : !"POST".equals(request.method()) || !ClaudeHookSetup.PATH.equals(request.path())
                    ? 404 : !sameToken(request.headers().get(ClaudeHookSetup.HEADER.toLowerCase(Locale.ROOT))) ? 403 : 200;
            answer(client.getOutputStream(), status);
            if (status != 200) request = null;
        } catch (IOException | RuntimeException broken) {
            request = null;
        }
        if (request != null) take(request.body());
    }

    /** One hook's body: steps into Agent Activity; the report again after the last answer. Never throws. */
    private void take(byte[] body) {
        try {
            Map<String, Object> hook = Json.obj(Json.parse(new String(body, StandardCharsets.UTF_8)));
            ActivityStore store = ActivityStore.global();
            ClaudeHookEvents.Outcome outcome = hooks.handle(hook, store, Instant.now());
            for (String event : outcome.events()) store.accept(ActivityEvents.encode(event));
            if (outcome.rewriteReportOf() != null) rewriteReport(store, outcome.rewriteReportOf());
        } catch (RuntimeException | LinkageError ignored) {
            // The conversation is extra; debugging goes on.
        }
    }

    /** Writes the investigation's report again with the conversation, once the MCP server has written it. */
    private static void rewriteReport(ActivityStore store, String id) {
        try {
            long until = System.currentTimeMillis() + REPORT_WAIT_MS;
            while (System.currentTimeMillis() < until) {
                ActivityStore.Investigation inv = store.investigations().stream().filter(i -> i.id().equals(id))
                        .findFirst().orElse(null);
                if (inv == null) return;
                Path file = inv.reportFile() == null ? null : Path.of(inv.reportFile());
                if (file != null && Files.isRegularFile(file)) {
                    Thread.sleep(500);   // the MCP server's own write has surely ended
                    Files.writeString(file, ActivityApp.report(inv, store.droppedEvents(), ZoneId.systemDefault(),
                            "Agentic Debugger for Eclipse", ActivityLook.dark()), StandardCharsets.UTF_8);
                    return;
                }
                Thread.sleep(250);
            }
        } catch (IOException | RuntimeException | LinkageError notWritten) {
            System.err.println("[Eclipse Agentic Debugger] Report not updated with the conversation: " + notWritten);
        } catch (InterruptedException stop) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean sameToken(String given) {
        return given != null && MessageDigest.isEqual(given.strip().getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }

    private static void answer(OutputStream out, int status) throws IOException {
        String reason = switch (status) {
            case 200 -> "OK";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            default -> "Bad Request";
        };
        out.write(("HTTP/1.1 " + status + " " + reason + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

    @Override
    public synchronized void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
            // closing anyway
        }
        socket = null;
        if (workers != null) workers.shutdownNow();
        workers = null;
    }

    /** One HTTP request: method, path, headers (names in lower case) and body. */
    record Request(String method, String path, Map<String, String> headers, byte[] body) {

        /** Reads one request; null when it is not a readable HTTP/1.x request or its body is too large. */
        static Request read(InputStream in) throws IOException {
            String first = line(in);
            if (first == null) return null;
            String[] parts = first.split(" ");
            if (parts.length < 3 || !parts[2].startsWith("HTTP/1.")) return null;
            Map<String, String> headers = new LinkedHashMap<>();
            for (int n = 0; n < 100; n++) {
                String h = line(in);
                if (h == null) return null;
                if (h.isEmpty()) break;
                int colon = h.indexOf(':');
                if (colon > 0) headers.put(h.substring(0, colon).strip().toLowerCase(Locale.ROOT), h.substring(colon + 1).strip());
            }
            byte[] body;
            if ("chunked".equalsIgnoreCase(headers.getOrDefault("transfer-encoding", ""))) {
                body = chunked(in);
            } else {
                long length;
                try {
                    length = Long.parseLong(headers.getOrDefault("content-length", "0"));
                } catch (NumberFormatException bad) {
                    return null;
                }
                if (length < 0 || length > MAX_BODY) return null;
                body = in.readNBytes((int) length);
                if (body.length != length) return null;
            }
            if (body == null) return null;
            String path = parts[1];
            int q = path.indexOf('?');
            return new Request(parts[0], q < 0 ? path : path.substring(0, q), headers, body);
        }

        private static byte[] chunked(InputStream in) throws IOException {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            while (true) {
                String size = line(in);
                if (size == null) return null;
                int semi = size.indexOf(';');
                int n;
                try {
                    n = Integer.parseInt((semi < 0 ? size : size.substring(0, semi)).strip(), 16);
                } catch (NumberFormatException bad) {
                    return null;
                }
                if (n == 0) {
                    while (true) {
                        String trailer = line(in);
                        if (trailer == null || trailer.isEmpty()) return out.toByteArray();
                    }
                }
                if (n < 0 || out.size() + n > MAX_BODY) return null;
                byte[] chunk = in.readNBytes(n);
                if (chunk.length != n) return null;
                out.write(chunk);
                line(in);   // the CRLF after the chunk
            }
        }

        /** One line without its CRLF; null at the end of the stream or for a line over 8 KB. */
        private static String line(InputStream in) throws IOException {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            int c;
            while ((c = in.read()) != -1) {
                if (c == '\n') break;
                if (b.size() > 8192) return null;
                b.write(c);
            }
            if (c == -1 && b.size() == 0) return null;
            String s = b.toString(StandardCharsets.ISO_8859_1);
            return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
        }
    }
}
