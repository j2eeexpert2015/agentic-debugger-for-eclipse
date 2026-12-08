package org.learningfromexperience.eclipse.agentdebug.integration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * OPEN-88 (Ayan, 5 Dec 2026): the Claude Code hooks that let Agent Activity and the report show the conversation (your
 * prompts and replies, the agent's answers, the shell commands it runs). They are declared in the header of the
 * eclipse-debugger skill as Claude Code documents ("Hooks in skills and agents"), so they only fire in a conversation
 * that used the skill and end with /clear or exit. Claude Code's settings files are never written. Checked with
 * {@code dev-e2e/HookProbe.java} on 5 Dec: HTTP hooks in a skill's header reach a local listener and keep firing for
 * the later prompts of that conversation.
 *
 * <p>Three hooks, each an HTTP POST to {@code http://127.0.0.1:<bridge port + 1>/claude-hooks} with a private token in
 * a header, 5 s timeout: UserPromptSubmit, Stop, and PostToolUse for Bash and our begin call. When Eclipse is closed,
 * Claude Code shows "hook failed" lines in such a conversation (agreed by Ayan, 5 Dec 12:2x: accepted).
 *
 * <p>Pure Java; unit tests CHS-U1.. in {@code ClaudeHookSetupTest}.
 *
 * @author Ayan Dutta
 */
public final class ClaudeHookSetup {

    /** The path the hooks call. */
    public static final String PATH = "/claude-hooks";
    /** The header that carries the token. */
    public static final String HEADER = "X-Agentic-Debugger-Token";
    /** The preference (on by default): put the hooks into the skill. */
    public static final String PREFERENCE = "claudeHooks";
    /** The first line of the block this class adds; it also tells that the block is ours. */
    static final String MARK = "# Agentic Debugger for Eclipse: Claude Code hooks for Agent Activity and the report (OPEN-88)";
    static final String TOKEN_FILE = "claude-hooks.token";

    private ClaudeHookSetup() { }

    /** The hooks' port: the one after this Eclipse's bridge port (8766 by default). */
    public static int port(int bridgePort) {
        return bridgePort + 1;
    }

    /** The private token, created once in {@code dir} and kept (so the installed skill stays the same). */
    public static String token(Path dir) throws IOException {
        Path file = dir.resolve(TOKEN_FILE);
        if (Files.isRegularFile(file)) {
            String existing = Files.readString(file, StandardCharsets.UTF_8).strip();
            if (existing.length() >= 32) return existing;
        }
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Files.createDirectories(dir);
        Files.writeString(file, token, StandardCharsets.UTF_8);
        return token;
    }

    /**
     * The skill's SKILL.md with the hooks added at the end of its header (before the closing {@code ---}). Returned
     * unchanged when the header already declares hooks or has no closing line.
     */
    public static byte[] withHooks(byte[] skill, int port, String token) {
        String text = new String(skill, StandardCharsets.UTF_8);
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        if (!text.startsWith("---")) return skill;
        int close = text.indexOf(nl + "---", 3);
        if (close < 0) return skill;
        String header = text.substring(0, close);
        if (header.contains(nl + "hooks:")) return skill;
        String handler = "        - type: http" + nl
                + "          url: http://127.0.0.1:" + port + PATH + nl
                + "          timeout: 5" + nl
                + "          headers:" + nl
                + "            " + HEADER + ": \"" + token + "\"" + nl;
        String block = MARK + nl
                + "hooks:" + nl
                + "  UserPromptSubmit:" + nl
                + "    - hooks:" + nl + handler
                + "  Stop:" + nl
                + "    - hooks:" + nl + handler
                + "  PostToolUse:" + nl
                + "    - matcher: \"Bash|mcp__eclipse-debugger__begin_debug_investigation\"" + nl
                + "      hooks:" + nl + handler;
        String result = header + nl + block.substring(0, block.length() - nl.length()) + text.substring(close);
        return result.getBytes(StandardCharsets.UTF_8);
    }

    /** True when the installed SKILL.md carries our hooks. */
    public static boolean hasHooks(String skill) {
        return skill != null && skill.contains(MARK);
    }
}
