package org.learningfromexperience.eclipse.agentdebug.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests (JUnit 5) for the small HTTP reader of {@link ClaudeHookServer} (CHR-U1 to CHR-U3, OPEN-88): Claude Code's
 * hook POSTs, with a length or in chunks; anything else is refused. No Eclipse needed. Run by {@code mvn clean package}.
 *
 * @author Ayan Dutta
 */
class ClaudeHookServerTest {

    private static ClaudeHookServer.Request read(String raw) throws IOException {
        return ClaudeHookServer.Request.read(new ByteArrayInputStream(raw.getBytes(StandardCharsets.ISO_8859_1)));
    }

    @Test
    @DisplayName("CHR-U1 a POST with Content-Length: method, path without query, headers in lower case, the whole body")
    void chrU1() throws IOException {
        ClaudeHookServer.Request r = read("POST /claude-hooks?x=1 HTTP/1.1\r\nHost: 127.0.0.1:8766\r\n"
                + "X-Agentic-Debugger-Token: abc\r\nContent-Type: application/json\r\nContent-Length: 13\r\n\r\n{\"a\":\"b\"}xyz!");
        assertNotNull(r);
        assertEquals("POST", r.method());
        assertEquals("/claude-hooks", r.path());
        assertEquals("abc", r.headers().get("x-agentic-debugger-token"));
        assertEquals("{\"a\":\"b\"}xyz!", new String(r.body(), StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("CHR-U2 a chunked body is put together")
    void chrU2() throws IOException {
        ClaudeHookServer.Request r = read("POST /claude-hooks HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n"
                + "4\r\n{\"a\"\r\n5;x=y\r\n:\"b\"}\r\n0\r\n\r\n");
        assertNotNull(r);
        assertEquals("{\"a\":\"b\"}", new String(r.body(), StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("CHR-U3 refused: not HTTP, a body cut short, too large, a bad length")
    void chrU3() throws IOException {
        assertNull(read("hello\r\n\r\n"));
        assertNull(read(""));
        assertNull(read("POST /claude-hooks HTTP/1.1\r\nContent-Length: 50\r\n\r\nshort"));
        assertNull(read("POST /claude-hooks HTTP/1.1\r\nContent-Length: " + (ClaudeHookServer.MAX_BODY + 1) + "\r\n\r\n"));
        assertNull(read("POST /claude-hooks HTTP/1.1\r\nContent-Length: x\r\n\r\n"));
        assertNull(read("POST /claude-hooks HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\nzz\r\n"));
    }
}
