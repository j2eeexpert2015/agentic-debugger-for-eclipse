package org.learningfromexperience.eclipse.agentdebug.ui;

import java.nio.file.Path;

import org.learningfromexperience.agentdebug.report.BuildStamp;
import org.learningfromexperience.eclipse.agentdebug.integration.CopilotRegistration;

/**
 * OPEN-95: the build stamps of this plugin and of the MCP server jar Claude Code and Copilot start (the staged copy in
 * {@code ~/.eclipse-agentdebug}), for the setup check and the line under the Agent Activity page. Never throws.
 *
 * @author Ayan Dutta
 */
public final class Builds {

    /** This plugin's stamp, from its lib/report.jar ("3f2c1a9", "3f2c1a9 + changes", "unknown"). */
    public static final String PLUGIN = BuildStamp.current();

    private Builds() {
    }

    /** The staged MCP server jar (the one the agents start). */
    public static Path stagedJar() {
        return CopilotRegistration.runtimeFolder(Path.of(System.getProperty("user.home")), System.getenv("AGENTDEBUG_PORT"))
                .resolve("agentic-debugger-mcp.jar");
    }

    /** The staged MCP server jar's stamp, "unknown" when it is missing or has none (a jar from before OPEN-95). */
    public static String server() {
        try {
            return BuildStamp.of(stagedJar());
        } catch (RuntimeException | LinkageError unknown) {
            return BuildStamp.UNKNOWN;
        }
    }

    /** "Agentic Debugger for Eclipse · plugin build 3f2c1a9 · MCP server build 3f2c1a9". */
    public static String line() {
        return BuildStamp.line(PLUGIN, server());
    }
}
