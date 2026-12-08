package org.learningfromexperience.eclipse.agentdebug.integration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests (JUnit 5) for {@link ClaudeHookSetup} (CHS-U1 to CHS-U3, OPEN-88): the Claude Code hooks added to the
 * header of the eclipse-debugger skill, and their token. No Eclipse needed. Run by {@code mvn clean package}.
 *
 * @author Ayan Dutta
 */
class ClaudeHookSetupTest {

    @TempDir
    Path dir;

    private static final String SKILL = "---\nname: eclipse-debugger\ndescription: Investigates Java problems.\n"
            + "argument-hint: \"[problem]\"\n---\n\n# Eclipse debugger\n\nBody text.\n";

    @Test
    @DisplayName("CHS-U1 the hooks go at the end of the header, with the port, the path and the token; the body is unchanged")
    void chsU1() {
        String out = new String(ClaudeHookSetup.withHooks(SKILL.getBytes(StandardCharsets.UTF_8), 8766, "tok"), StandardCharsets.UTF_8);
        assertTrue(out.startsWith("---\nname: eclipse-debugger\ndescription: Investigates Java problems.\n"
                + "argument-hint: \"[problem]\"\n" + ClaudeHookSetup.MARK + "\nhooks:\n  UserPromptSubmit:\n"), out);
        assertTrue(out.endsWith("            X-Agentic-Debugger-Token: \"tok\"\n---\n\n# Eclipse debugger\n\nBody text.\n"), out);
        assertEquals(3, out.split("url: http://127.0.0.1:8766/claude-hooks", -1).length - 1, "three hooks");
        assertTrue(out.contains("  Stop:\n    - hooks:\n        - type: http\n"));
        assertTrue(out.contains("    - matcher: \"Bash|mcp__eclipse-debugger__begin_debug_investigation\"\n      hooks:\n"));
        assertEquals(3, out.split("          timeout: 5\n", -1).length - 1);
        assertTrue(ClaudeHookSetup.hasHooks(out));
        assertFalse(ClaudeHookSetup.hasHooks(SKILL));
    }

    @Test
    @DisplayName("CHS-U2 left as it is when the header already has hooks or no closing line; Windows line ends kept")
    void chsU2() {
        byte[] withOwn = "---\nname: x\nhooks:\n  Stop: []\n---\nbody\n".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(withOwn, ClaudeHookSetup.withHooks(withOwn, 1, "t"));
        byte[] open = "---\nname: x\nbody\n".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(open, ClaudeHookSetup.withHooks(open, 1, "t"));
        byte[] noHeader = "# just text\n".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(noHeader, ClaudeHookSetup.withHooks(noHeader, 1, "t"));
        String crlf = new String(ClaudeHookSetup.withHooks(SKILL.replace("\n", "\r\n").getBytes(StandardCharsets.UTF_8), 1, "t"),
                StandardCharsets.UTF_8);
        assertFalse(crlf.replace("\r\n", "").contains("\n"), "only Windows line ends");
        assertTrue(crlf.contains("hooks:\r\n  UserPromptSubmit:\r\n"));
        // Adding twice changes nothing more.
        byte[] once = ClaudeHookSetup.withHooks(SKILL.getBytes(StandardCharsets.UTF_8), 2, "t");
        assertArrayEquals(once, ClaudeHookSetup.withHooks(once, 2, "t"));
    }

    @Test
    @DisplayName("CHS-U3 the token is made once and kept; the port is the bridge port + 1")
    void chsU3() throws IOException {
        String first = ClaudeHookSetup.token(dir);
        assertTrue(first.length() >= 40, first);
        assertEquals(first, ClaudeHookSetup.token(dir));
        Files.writeString(dir.resolve(ClaudeHookSetup.TOKEN_FILE), "short");
        assertFalse(ClaudeHookSetup.token(dir).equals("short"), "a broken token file is replaced");
        assertEquals(8766, ClaudeHookSetup.port(8765));
        assertEquals(21767, ClaudeHookSetup.port(21766));
    }
}
