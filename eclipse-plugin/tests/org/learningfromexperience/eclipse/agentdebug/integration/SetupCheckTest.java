package org.learningfromexperience.eclipse.agentdebug.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JUnit 5 unit tests for the setup check, OPEN-61 (SC-U1 to SC-U6). No Eclipse, no Copilot: a map stands in for
 * Copilot's settings, a temporary folder for home and projects, and a small Java program for the MCP server.
 *
 * @author Ayan Dutta
 */
class SetupCheckTest {

    @TempDir Path home;

    private static final String SERVER = CopilotAgentTools.SERVER_GROUP;
    private static final String TEMPLATE = "---\nname: Agentic Debugger\ntools:\n  - \"" + SERVER + "/eclipse_ping\"\n  - \""
            + SERVER + "/wait_for_stop\"\n  - \"read_file\"\n" + CopilotAgentTools.NO_MODEL_INVOCATION + "\n"
            + CopilotAgentTools.USER_ONLY_POLICY + "\n---\nbody\n";

    private static final class MapStore implements CopilotSettings.Store {
        final Map<String, String> values = new HashMap<>();
        @Override public String get(String key) { return values.get(key); }
        @Override public void put(String key, String value) { values.put(key, value); }
    }

    private MapStore approved() {
        MapStore store = new MapStore();
        store.values.put("mcpExtensionPointContrib", "{\"p\":{\"isApproved\":true,\"mcpServers\":{\"eclipse-debugger\":"
                + "{\"command\":\"" + home.resolve("start-mcp-server.cmd").toString().replace("\\", "\\\\") + "\"}}}}");
        return store;
    }

    private SetupCheck.Snapshot snapshot(boolean copilot, MapStore store, boolean agentOnly, Map<String, Path> agents,
                                         boolean claude, SetupCheck.Probe probe) {
        return snapshot(copilot, store, agentOnly, agents, claude, probe, false);
    }

    private SetupCheck.Snapshot snapshot(boolean copilot, MapStore store, boolean agentOnly, Map<String, Path> agents,
                                         boolean claude, SetupCheck.Probe probe, boolean isolatedAtStart) {
        return new SetupCheck.Snapshot(8765, true, true, TEMPLATE, copilot, "0.22.0.v1", agentOnly, store, "p", null,
                agents, claude, claude ? "0.1.7" : null, "0.1.7", null, probe, isolatedAtStart);
    }

    private static boolean has(List<SetupCheck.Row> rows, SetupCheck.Level level, String text) {
        for (SetupCheck.Row row : rows) if (row.level() == level && row.text().contains(text)) return true;
        return false;
    }

    @Test @DisplayName("SC-U1 the quiet check says nothing to users who use neither Copilot nor Claude Code")
    void scU1() {
        Map<String, Path> agents = Map.of("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        assertEquals(List.of(), SetupCheck.rows(snapshot(false, null, true, agents, false, null)));
        assertEquals(List.of(), SetupCheck.rows(snapshot(true, new MapStore(), true, agents, false, null)),
                "Copilot installed, but no agent and our server never offered");
    }

    @Test @DisplayName("SC-U2 Copilot in use, isolated and auto-approved: OK; auto-approved without isolation: FAIL")
    void scU2() throws Exception {
        CopilotAgentInstaller.installForUser(home, TEMPLATE);
        Map<String, Path> agents = Map.of("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        MapStore store = approved();
        CopilotSettings.agentModeTools(store, SERVER, List.of("eclipse_ping", "wait_for_stop"), false);
        CopilotSettings.autoApprove(store, SERVER);
        List<SetupCheck.Row> rows = SetupCheck.rows(snapshot(true, store, true, agents, false, null));
        assertEquals(SetupCheck.Level.OK, SetupCheck.worst(rows), SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.OK, "only our agent uses them"));
        MapStore leaky = approved();
        CopilotSettings.autoApprove(leaky, SERVER);
        List<SetupCheck.Row> bad = SetupCheck.rows(snapshot(true, leaky, true, agents, false, null));
        assertEquals(SetupCheck.Level.FAIL, SetupCheck.worst(bad));
        assertTrue(has(bad, SetupCheck.Level.FAIL, "auto-approved while Agent mode"));
    }

    @Test @DisplayName("SC-U3 the agent in several places, and an edited agent without the user-only lines, are warned")
    void scU3() throws Exception {
        Path project = Files.createDirectories(home.resolve("proj"));
        CopilotAgentInstaller.installForUser(home, TEMPLATE);
        CopilotAgentInstaller.install(project, TEMPLATE);
        Map<String, Path> agents = new LinkedHashMap<>();
        agents.put("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        agents.put("proj", project.resolve(CopilotAgentInstaller.AGENT_FILE));
        List<SetupCheck.Row> rows = SetupCheck.rows(snapshot(true, approved(), true, agents, false, null));
        assertTrue(has(rows, SetupCheck.Level.WARN, "installed 2 times"));
        Files.writeString(project.resolve(CopilotAgentInstaller.AGENT_FILE), "---\nname: Agentic Debugger\n---\nmine\n",
                StandardCharsets.UTF_8);
        rows = SetupCheck.rows(snapshot(true, approved(), true, agents, false, null));
        assertTrue(has(rows, SetupCheck.Level.WARN, "lacks our tool list or the user-only lines"));
    }

    @Test @DisplayName("SC-U4 a server whose tools differ from the agent's list fails, naming the differences")
    void scU4() {
        Map<String, Path> agents = Map.of();
        SetupCheck.Probe probe = new SetupCheck.Probe(List.of("eclipse_ping", "new_tool"), null);
        List<SetupCheck.Row> rows = SetupCheck.rows(snapshot(false, null, true, agents, false, probe));
        assertTrue(has(rows, SetupCheck.Level.FAIL, "not offered: [wait_for_stop]"), SetupCheck.report(rows, ""));
        assertTrue(has(rows, SetupCheck.Level.FAIL, "not in the agent: [new_tool]"));
        SetupCheck.Probe same = new SetupCheck.Probe(List.of("wait_for_stop", "eclipse_ping"), null);
        assertTrue(has(SetupCheck.rows(snapshot(false, null, true, agents, false, same)), SetupCheck.Level.OK, "match"));
    }

    @Test @DisplayName("SC-U5 tool names come only from the tool objects, not from their schemas")
    void scU5() {
        String reply = "{\"jsonrpc\":\"2.0\",\"id\":2,\"result\":{\"tools\":[{\"name\":\"a_tool\",\"inputSchema\":"
                + "{\"properties\":{\"name\":{\"type\":\"string\"}}},\"description\":\"has \\\"name\\\" in it\"},"
                + "{\"description\":\"x\",\"name\":\"b_tool\"}]}}";
        assertEquals(List.of("a_tool", "b_tool"), SetupCheck.toolNames(reply));
    }

    @Test @DisplayName("SC-U6 probeServer starts a program, sends initialize and tools/list, and reads the tool names")
    void scU6() throws Exception {
        Path fake = home.resolve("FakeServer.java");
        Files.writeString(fake, """
                import java.io.*;
                public class FakeServer {
                    public static void main(String[] a) throws Exception {
                        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
                        String line;
                        while ((line = in.readLine()) != null) {
                            if (line.contains("\\"id\\":1")) System.out.println("{\\"jsonrpc\\":\\"2.0\\",\\"id\\":1,\\"result\\":{}}");
                            if (line.contains("\\"id\\":2")) System.out.println("{\\"jsonrpc\\":\\"2.0\\",\\"id\\":2,\\"result\\":{\\"tools\\":[{\\"name\\":\\"eclipse_ping\\"},{\\"name\\":\\"port_\\" }]}}"
                                    .replace("port_", System.getenv("AGENTDEBUG_PORT")));
                            System.out.flush();
                        }
                    }
                }
                """, StandardCharsets.UTF_8);
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Map<String, String> env = new HashMap<>();
        env.put("AGENTDEBUG_PORT", "x9");
        SetupCheck.Probe probe = SetupCheck.probeServer(List.of(java.toString(), fake.toString()), env, Duration.ofSeconds(60));
        assertNull(probe.error(), String.valueOf(probe.error()));
        assertEquals(List.of("eclipse_ping", "x9"), probe.tools());
        SetupCheck.Probe broken = SetupCheck.probeServer(List.of(home.resolve("missing-program").toString()), env,
                Duration.ofSeconds(5));
        assertTrue(broken.error() != null && broken.tools().isEmpty());
    }

    @Test @DisplayName("SC-U7 skill version from SKILL.md; an older installed skill is a WARN; Claude's answer once")
    void scU7() {
        assertEquals("0.1.7", SetupCheck.skillVersion("---\nname: x\n---\n\n# Eclipse debugger — skill v0.1.7 (candidate)\n"));
        assertEquals("", SetupCheck.skillVersion("# no version here"));
        assertNull(SetupCheck.skillVersion(null));
        SetupCheck.Snapshot older = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.6", "0.1.7", "Configured (user scope)", null, false);
        List<SetupCheck.Row> rows = SetupCheck.rows(older);
        assertTrue(rows.stream().anyMatch(r -> r.level() == SetupCheck.Level.WARN && r.text().contains("0.1.6")
                && r.text().contains("0.1.7")), rows::toString);
        assertTrue(rows.stream().anyMatch(r -> r.text().equals("Configured (user scope)")), rows::toString);
        SetupCheck.Snapshot same = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false);
        assertTrue(SetupCheck.rows(same).stream().anyMatch(r -> r.level() == SetupCheck.Level.OK
                && r.text().equals("eclipse-debugger skill 0.1.7 installed.")));
    }

    @Test @DisplayName("SC-U8 tools on again after an approval in this session: one calm WARN to restart, no FAIL")
    void scU8() throws Exception {
        CopilotAgentInstaller.installForUser(home, TEMPLATE);
        Map<String, Path> agents = Map.of("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        MapStore approvedOn = approved();
        CopilotSettings.autoApprove(approvedOn, SERVER);
        List<SetupCheck.Row> rows = SetupCheck.rows(snapshot(true, approvedOn, true, agents, false, null, true));
        assertEquals(SetupCheck.Level.WARN, SetupCheck.worst(rows), SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.WARN, "Restart Eclipse to finish the Copilot setup."));
        assertTrue(rows.stream().noneMatch(r -> r.text().contains("still on for Copilot's Agent mode")));
        SetupCheck.Row calm = rows.stream().filter(r -> r.text().startsWith("Restart Eclipse to finish")).findFirst().orElseThrow();
        assertTrue(!calm.fix().contains("Until then"), "still auto-approved: no 'asks' sentence");
        MapStore withdrawn = approved();
        rows = SetupCheck.rows(snapshot(true, withdrawn, true, agents, false, null, true));
        calm = rows.stream().filter(r -> r.text().startsWith("Restart Eclipse to finish")).findFirst().orElseThrow();
        assertTrue(calm.fix().contains("Until then Copilot asks before each of our tools."), calm.fix());
        assertEquals(1, rows.stream().filter(r -> r.level() == SetupCheck.Level.WARN || r.level() == SetupCheck.Level.FAIL)
                .count(), "one row, not two: " + rows);
    }

    private MapStore denied() {
        MapStore store = new MapStore();
        store.values.put("mcpExtensionPointContrib", "{\"p\":{\"isApproved\":false,\"mcpServers\":{\"eclipse-debugger\":"
                + "{\"command\":\"" + home.resolve("start-mcp-server.cmd").toString().replace("\\", "\\\\") + "\"}}}}");
        return store;
    }

    @Test @DisplayName("SC-U9 Copilot installed, our agent never installed, server Denied in Copilot: the quiet check says nothing about Copilot")
    void scU9() {
        Map<String, Path> agents = Map.of("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        assertEquals(List.of(), SetupCheck.rows(snapshot(true, denied(), true, agents, false, null)),
                "Copilot only: denying Copilot's offer is not a problem when our agent is not used (OPEN-93)");
        List<SetupCheck.Row> claudeUser = SetupCheck.rows(snapshot(true, denied(), true, agents, true, null));
        assertTrue(claudeUser.stream().noneMatch(r -> r.area().equals("GitHub Copilot")), SetupCheck.report(claudeUser, "rows"));
        assertTrue(claudeUser.stream().noneMatch(r -> r.level() == SetupCheck.Level.WARN || r.level() == SetupCheck.Level.FAIL),
                "nothing for the status bar: " + claudeUser);
    }

    @Test @DisplayName("SC-U10 full check without our agent: Copilot warnings are information, the auto-approve FAIL stays; with our agent Denied is a WARN")
    void scU10() throws Exception {
        Map<String, Path> agents = Map.of("all workspaces", CopilotAgentInstaller.userAgentFile(home));
        SetupCheck.Probe same = new SetupCheck.Probe(List.of("eclipse_ping", "wait_for_stop"), null);
        SetupCheck.Snapshot untested = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, true, "0.99.0.v1", true, denied(),
                "p", null, agents, false, null, "0.1.7", null, same, false);
        List<SetupCheck.Row> rows = SetupCheck.rows(untested);
        assertTrue(has(rows, SetupCheck.Level.INFO, "Server not approved (Denied) in Copilot. Only needed if you use our Copilot agent."),
                SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.INFO, "Copilot 0.99.0.v1 has not been verified"), SetupCheck.report(rows, "rows"));
        assertTrue(rows.stream().noneMatch(r -> r.area().equals("GitHub Copilot") && r.level() == SetupCheck.Level.WARN),
                "no Copilot warning without our agent, so 'Check setup' does not bring the status bar note back: "
                        + SetupCheck.report(rows, "rows"));
        MapStore leaky = approved();
        CopilotSettings.autoApprove(leaky, SERVER);
        List<SetupCheck.Row> risky = SetupCheck.rows(new SetupCheck.Snapshot(8765, true, true, TEMPLATE, true, "0.22.0.v1", true,
                leaky, "p", null, agents, false, null, "0.1.7", null, same, false));
        assertTrue(has(risky, SetupCheck.Level.FAIL, "auto-approved while Agent mode"),
                "the safety FAIL stays without our agent: " + SetupCheck.report(risky, "rows"));
        CopilotAgentInstaller.installForUser(home, TEMPLATE);
        rows = SetupCheck.rows(snapshot(true, denied(), true, agents, false, null));
        assertTrue(has(rows, SetupCheck.Level.WARN, "Server not approved (Denied) in Copilot."), SetupCheck.report(rows, "rows"));
        assertTrue(rows.stream().noneMatch(r -> r.text().contains("Only needed if")), "our agent is used: no 'only needed' note");
    }

    @Test @DisplayName("SC-U11 quiet check, Claude Code set up, the staged jar is older than the plugin's: a WARN that says how to fix it")
    void scU11() {
        SetupCheck.Snapshot older = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false, false, null, null, null);
        List<SetupCheck.Row> rows = SetupCheck.rows(older);
        assertTrue(has(rows, SetupCheck.Level.WARN, "Claude Code still starts an older MCP server"), SetupCheck.report(rows, "rows"));
        assertTrue(rows.stream().anyMatch(r -> r.fix().startsWith("Exit every Claude Code session (claude), then click Check again")),
                SetupCheck.report(rows, "rows"));
        SetupCheck.Snapshot current = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false, true, null, null, null);
        assertTrue(SetupCheck.rows(current).stream().noneMatch(r -> r.text().contains("older MCP server")), "current jar: no row");
        SetupCheck.Snapshot noClaude = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), false, null, "0.1.7", null, null, false, false, null, null, null);
        assertEquals(List.of(), SetupCheck.rows(noClaude), "Claude Code not set up by the plugin: the quiet check says nothing");
        SetupCheck.Snapshot full = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", "Needs an update: the jar could not be replaced", null, false, false, null, null, null);
        List<SetupCheck.Row> deep = SetupCheck.rows(full);
        assertTrue(deep.stream().noneMatch(r -> r.text().contains("older MCP server")),
                "the full check reports it once, in Claude Code's row: " + SetupCheck.report(deep, "rows"));
        assertTrue(has(deep, SetupCheck.Level.WARN, "Needs an update"), SetupCheck.report(deep, "rows"));
    }

    @Test @DisplayName("SC-U12 build stamps (OPEN-95): the plugin's build, the server jar's build, the same or older")
    void scU12() {
        SetupCheck.Snapshot same = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false, true, "1.0.0.202612021405", "3f2c1a9", "3f2c1a9");
        List<SetupCheck.Row> rows = SetupCheck.rows(same);
        assertTrue(has(rows, SetupCheck.Level.OK, "Plugin 1.0.0.202612021405, build 3f2c1a9."), SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.OK, "Server jar staged, build 3f2c1a9 (the same as the plugin)."),
                SetupCheck.report(rows, "rows"));
        SetupCheck.Snapshot older = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false, false, null, "3f2c1a9 + changes", "1b7e004");
        rows = SetupCheck.rows(older);
        assertTrue(has(rows, SetupCheck.Level.OK, "Plugin build 3f2c1a9 + changes."), SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.OK, "Server jar staged, build 1b7e004."), SetupCheck.report(rows, "rows"));
        assertTrue(has(rows, SetupCheck.Level.WARN, "Claude Code still starts an older MCP server (build 1b7e004; the plugin"
                + " is build 3f2c1a9 + changes): its jar"), SetupCheck.report(rows, "rows"));
        SetupCheck.Snapshot unknown = new SetupCheck.Snapshot(8765, true, true, TEMPLATE, false, null, true, null, "p", null,
                Map.of(), true, "0.1.7", "0.1.7", null, null, false, true, null, "unknown", "unknown");
        rows = SetupCheck.rows(unknown);
        assertTrue(has(rows, SetupCheck.Level.OK, "Server jar staged, build unknown."), "never 'the same' when unknown: "
                + SetupCheck.report(rows, "rows"));
    }

    @Test @DisplayName("SC-U13 the builds on the Checked at line (2 Dec): the same, different, unknown, none")
    void scU13() {
        assertEquals("Checked at 15:51 · plugin build 8a57d2c · MCP server build 8a57d2c",
                SetupCheck.checkedAt("15:51", "8a57d2c", "8a57d2c"));
        assertEquals("Checked at 15:51 · plugin build 3f2c1a9 · MCP server build 1b7e004 (different)",
                SetupCheck.checkedAt("15:51", "3f2c1a9", "1b7e004"));
        assertEquals("Checked at 15:51 · plugin build 8a57d2c + changes · MCP server build unknown",
                SetupCheck.checkedAt("15:51", "8a57d2c + changes", "unknown"), "unknown is never 'different'");
        assertEquals("Checked at 15:51", SetupCheck.checkedAt("15:51", null, null));
    }
}
