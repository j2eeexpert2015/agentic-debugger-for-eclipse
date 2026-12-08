package org.learningfromexperience.eclipse.agentdebug.integration;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.osgi.framework.Bundle;
import org.osgi.framework.FrameworkUtil;

/** Manages ONLY the user-scoped eclipse-debugger entry through the official Claude CLI.
 *  Never parses/writes ~/.claude.json, never touches project .mcp.json.
 *
 * @author Ayan Dutta
 */
public final class ClaudeIntegration {
    public static final String SERVER = "eclipse-debugger";
    private static final String PAYLOAD = "lib/agentic-debugger-mcp.jar";
    /** The skill packed into the plugin by the build (OPEN-32), copied from {@code skills/eclipse-debugger}. */
    private static final String SKILL_PAYLOAD = "lib/skill/eclipse-debugger";
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private final Path directory;

    public ClaudeIntegration() {
        this(Path.of(System.getProperty("user.home"), ".eclipse-agentdebug"));
    }

    ClaudeIntegration(Path directory) { this.directory = directory; }

    private Path jar() { return directory.resolve("agentic-debugger-mcp.jar").toAbsolutePath(); }
    private Path marker() { return directory.resolve("claude-registration.properties"); }
    /** OPEN-71: the launcher Claude Code starts on Windows, the same file GitHub Copilot starts. */
    private Path launcher() { return directory.resolve(CopilotRegistration.launcherName(true)).toAbsolutePath(); }

    /**
     * Called on Eclipse startup, silently refreshes only an already-managed payload: the MCP server jar and (OPEN-32)
     * the Claude Code skill. Only for users who let the plugin configure Claude (the marker file exists).
     */
    public void refreshBundledRuntime() throws Exception {
        if (!Files.isRegularFile(marker())) return;
        stageJar();
        writeLauncher(); // OPEN-71: names the Java Eclipse runs on now, so Claude Code's entry keeps working
        stageSkill();
    }

    /**
     * Bug of 29 Nov (Ayan's test Eclipse): Claude Code's entry is right, but the server jar it starts is older than this
     * plugin's (the start-up refresh had been skipped in the test Eclipse), so a new Claude session still ran the old
     * server. A check of the entry therefore also puts this plugin's jar and launcher in place where they differ.
     * Returns null when they are current, else why they could not be replaced (on Windows: a running Claude Code session
     * keeps the jar open). Never throws.
     */
    private String refreshRuntime() {
        try {
            stageJar();
            writeLauncher();
            return null;
        } catch (Exception | LinkageError failed) {
            String why = failed.getMessage() == null ? failed.getClass().getSimpleName() : failed.getMessage();
            return "The MCP server jar Claude Code starts (" + jar() + ") is older than this plugin's and could not be"
                    + " replaced (" + why + "). A Claude Code session may still be using it: exit claude, then click"
                    + " Check again.";
        }
    }

    /** OPEN-71: writes the Windows launcher with Eclipse's current Java and our jar (unchanged file left alone). */
    private void writeLauncher() throws IOException {
        if (isWindows()) CopilotRegistration.writeLauncher(directory, locateJava(), jar(), true);
    }

    /** OPEN-71: the state of an entry Claude Code printed with {@code claude mcp get}. */
    private PreferenceStates.Registration classify(ClaudeRegistration registration) {
        ClaudeRegistration.Form form = registration.form(jar(), launcher(), Path.of(System.getProperty("user.home")),
                isWindows());
        boolean commandExists;
        try {
            commandExists = !registration.command.isBlank() && Files.isRegularFile(Path.of(registration.command));
        } catch (RuntimeException badPath) {
            commandExists = false;
        }
        return ClaudeRegistration.state(form, isWindows(), commandExists, registration.failedToConnect());
    }

    /** OPEN-71: true when the entry is ours in its current, working form. */
    private boolean currentForm(ClaudeRegistration registration) {
        return isWindows() ? registration.launcher(launcher()) : registration.exactJar(jar());
    }

    /**
     * Copies the bundled skill to {@code ~/.claude/skills/eclipse-debugger/} where it differs, keeping the user's own
     * edits ({@link SkillInstaller}). Writes what it did to the Eclipse console. Never throws: the skill is a help for
     * the agent, not needed for the MCP server to work.
     */
    void stageSkill() {
        try {
            Map<String, byte[]> files = claudeSkillFiles();
            if (files.isEmpty()) return;
            List<String> done = SkillInstaller.install(files, skillFolder(), directory.resolve("skill-installed.properties"));
            for (String line : done) System.out.println("[Eclipse Agentic Debugger] Skill " + line);
        } catch (Exception | LinkageError failure) {
            System.err.println("[Eclipse Agentic Debugger] Skill update failed: " + failure.getMessage());
        }
    }

    /** OPEN-61: the version of the skill packed into the plugin ("0.1.7"), null when unknown. Never throws. */
    public static String bundledSkillVersion() {
        try {
            byte[] skill = bundledSkillFiles().get("SKILL.md");
            String version = skill == null ? null : SetupCheck.skillVersion(new String(skill, java.nio.charset.StandardCharsets.UTF_8));
            return version == null || version.isEmpty() ? null : version;
        } catch (Exception | LinkageError unknown) {
            return null;
        }
    }

    /**
     * The skill files packed into the plugin, by path relative to the skill folder ("SKILL.md",
     * "references/java-debugging.md"); empty outside Eclipse. Also used for GitHub Copilot ({@link CopilotSkill}).
     */
    static Map<String, byte[]> bundledSkillFiles() throws IOException {
        Map<String, byte[]> files = new java.util.TreeMap<>();
        Bundle bundle = FrameworkUtil.getBundle(ClaudeIntegration.class);
        if (bundle == null) return files;
        java.util.Enumeration<URL> entries = bundle.findEntries(SKILL_PAYLOAD, "*", true);
        if (entries == null) return files;
        while (entries.hasMoreElements()) {
            URL url = entries.nextElement();
            String path = url.getPath();
            int at = path.indexOf(SKILL_PAYLOAD + "/");
            if (at < 0 || path.endsWith("/")) continue;
            try (InputStream in = url.openStream()) {
                files.put(path.substring(at + SKILL_PAYLOAD.length() + 1), in.readAllBytes());
            }
        }
        return files;
    }

    /**
     * OPEN-88: the skill as Claude Code gets it: the bundled files, with the hooks for Agent Activity added to the
     * header of SKILL.md unless switched off on the Claude Code preference page ({@link ClaudeHookSetup}). GitHub
     * Copilot's copy ({@link CopilotSkill}) stays without them.
     */
    Map<String, byte[]> claudeSkillFiles() throws IOException {
        Map<String, byte[]> files = bundledSkillFiles();
        byte[] skill = files.get("SKILL.md");
        if (skill != null && hooksWanted()) {
            int port = ClaudeHookSetup.port(org.learningfromexperience.eclipse.agentdebug.bridge.EclipseBridgeServer.port());
            files.put("SKILL.md", ClaudeHookSetup.withHooks(skill, port, ClaudeHookSetup.token(directory)));
        }
        return files;
    }

    /** OPEN-88: the preference "Show the conversation" (on by default). Never throws. */
    public static boolean hooksWanted() {
        try {
            return org.eclipse.core.runtime.preferences.InstanceScope.INSTANCE.getNode(PLUGIN_ID)
                    .getBoolean(ClaudeHookSetup.PREFERENCE, true);
        } catch (RuntimeException | LinkageError unreadable) {
            return true;
        }
    }

    /** OPEN-88: stores the preference; the caller then writes the skill again. Never throws. */
    public static void wantHooks(boolean on) {
        try {
            var preferences = org.eclipse.core.runtime.preferences.InstanceScope.INSTANCE.getNode(PLUGIN_ID);
            preferences.putBoolean(ClaudeHookSetup.PREFERENCE, on);
            preferences.flush();
        } catch (Exception notStored) {
            // The skill is still written as asked for this time.
        }
    }

    private static final String PLUGIN_ID = "org.learningfromexperience.eclipse.agentdebug";

    /** {@code ~/.claude/skills/eclipse-debugger}; Claude Code reads user skills from there. */
    private static Path skillFolder() {
        return Path.of(System.getProperty("user.home"), ".claude", "skills", "eclipse-debugger");
    }

    /**
     * OPEN-23: stages the bundled MCP server jar into this instance's folder (copied only when it changed) and returns
     * its path. Used for GitHub Copilot, which needs the jar without Claude being configured.
     */
    public Path stageRuntimeJar() throws Exception {
        stageJar();
        return jar().toAbsolutePath();
    }

    /** OPEN-23: the Java executable that runs the MCP server, Eclipse's own runtime (as for Claude). */
    public static Path javaExecutable() throws IOException { return locateJava(); }

    /**
     * OPEN-94: false only when the server jar at {@code jar} exists and differs from this plugin's (the start-up
     * refresh could not replace it). True when it matches, is missing (another row says so) or cannot be read: the
     * check then says nothing rather than something unsure. Never throws.
     */
    public static boolean stagedJarCurrent(Path jar) {
        try {
            if (!Files.isRegularFile(jar)) return true;
            Bundle bundle = FrameworkUtil.getBundle(ClaudeIntegration.class);
            URL resource = bundle == null ? null : bundle.getEntry(PAYLOAD);
            return resource == null || RuntimeJarInstaller.sameContent(resource, jar);
        } catch (Exception | LinkageError unknown) {
            return true;
        }
    }

    private void stageJar() throws Exception {
        Bundle bundle = FrameworkUtil.getBundle(ClaudeIntegration.class);
        if (bundle == null) throw new IOException("Eclipse OSGi bundle is unavailable");
        URL resource = bundle.getEntry(PAYLOAD);
        if (resource == null) throw new IOException("Bundled MCP runtime is missing: " + PAYLOAD);
        RuntimeJarInstaller.installIfChanged(resource, jar());
    }

    public String status() throws Exception {
        Path cli = locateClaude();
        Result r = invoke(cli, "mcp", "get", SERVER);
        if (r.exit() != 0) return "Not configured";
        return switch (classify(ClaudeRegistration.parse(r.text()))) {
            case CURRENT -> {
                String stale = refreshRuntime();
                yield stale == null ? "Configured (user scope)" : "Needs an update: " + stale;
            }
            case OLDER -> "Needs an update: Claude Code can't start the debugger with its current entry";
            default -> "Existing eclipse-debugger registration is not recognized; no changes made";
        };
    }

    /**
     * OPEN-69: Claude Code's entry for our server, for the Claude Code preference page ({@link PreferenceStates}). The
     * same check as {@link #status()} (which stays for the setup check), as a state. Never throws; runs the
     * {@code claude} command, so never on the UI thread.
     */
    public RegistrationCheck registration() {
        Path cli;
        try {
            cli = locateClaude();
        } catch (IOException notFound) {
            return new RegistrationCheck(PreferenceStates.Registration.CLI_MISSING, notFound.getMessage());
        }
        try {
            Result r = invoke(cli, "mcp", "get", SERVER);
            if (r.exit() != 0) return new RegistrationCheck(PreferenceStates.Registration.NOT_SET_UP, null);
            PreferenceStates.Registration state = classify(ClaudeRegistration.parse(r.text()));
            if (state == PreferenceStates.Registration.CURRENT) {
                String stale = refreshRuntime();
                if (stale != null) return new RegistrationCheck(PreferenceStates.Registration.FAILED, stale);
            }
            return new RegistrationCheck(state, null);
        } catch (Exception | LinkageError failure) {
            String why = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
            return new RegistrationCheck(PreferenceStates.Registration.FAILED, why.endsWith(".") ? why : why + ".");
        }
    }

    /** The result of {@link #registration()}: the state and, when the check failed, why. */
    public record RegistrationCheck(PreferenceStates.Registration state, String detail) { }

    /** OPEN-69: the folder of the Claude Code skill, {@code ~/.claude/skills/eclipse-debugger}. */
    public static Path claudeSkillFolder() {
        return skillFolder();
    }

    /**
     * OPEN-69: installs or updates the Claude Code skill now (the Install and Update buttons), keeping a copy the user
     * changed (SkillInstaller). Unlike the silent start-up refresh, failures are reported.
     */
    public String installSkill() throws IOException {
        Map<String, byte[]> files = claudeSkillFiles();
        if (files.isEmpty()) throw new IOException("The skill is not packed in this plugin.");
        Files.createDirectories(directory);
        List<String> done = SkillInstaller.install(files, skillFolder(), directory.resolve("skill-installed.properties"));
        return done.isEmpty() ? "Skill already up to date." : "Skill installed.";
    }

    /** Registers on first use; recognizes same-path registrations even without a marker. */
    public String configure() throws Exception {
        Path cli = locateClaude();
        Result existing = invoke(cli, "mcp", "get", SERVER);
        if (existing.exit() == 0) {
            ClaudeRegistration registration = ClaudeRegistration.parse(existing.text());
            PreferenceStates.Registration state = classify(registration);
            if (state == PreferenceStates.Registration.CURRENT) {
                stageJar();
                writeLauncher();
                writeMarker(); // Adopt our exact, user-scoped registration without touching Claude JSON.
                stageSkill();
                return "Already configured (user scope). Bundled MCP runtime and skill refreshed.";
            }
            if (state == PreferenceStates.Registration.OLDER) {
                throw new MigrationRequiredException(registration.command + " " + registration.args);
            }
            throw new IOException("An unrecognized eclipse-debugger entry exists. Nothing was changed. "
                    + "Inspect it with 'claude mcp get eclipse-debugger'.");
        }
        stageJar();
        registerCurrent(cli);
        verifyCurrent(cli);
        writeMarker();
        stageSkill();
        return "Configured at user scope, with the eclipse-debugger skill. Restart Claude Code to load the MCP server.";
    }

    /** Called ONLY after displaying the existing command and receiving explicit approval. */
    public String migrateExisting() throws Exception {
        Path cli = locateClaude();
        Result existing = invoke(cli, "mcp", "get", SERVER);
        if (existing.exit() != 0) throw new IOException("No existing entry to migrate. Use Configure instead.");
        ClaudeRegistration previous = ClaudeRegistration.parse(existing.text());
        // OPEN-71: also our own direct-Java entry (stale after an Eclipse update) and a launcher entry that fails.
        if (classify(previous) != PreferenceStates.Registration.OLDER) {
            throw new IOException("Registration changed or is not ours to update. Nothing changed.");
        }
        stageJar(); // Prepare new JAR (and the launcher) before touching Claude configuration.
        writeLauncher();
        Result removed = invoke(cli, "mcp", "remove", SERVER, "--scope", "user");
        if (removed.exit() != 0) throw new IOException("Could not remove previous user entry: " + removed.text());
        try {
            registerCurrent(cli);
            verifyCurrent(cli);
            writeMarker();
        } catch (Exception cause) {
            // Restore the exact old command if replacement fails. Do not modify other MCP servers.
            try {
                Result current = invoke(cli, "mcp", "get", SERVER);
                if (current.exit() == 0 && currentForm(ClaudeRegistration.parse(current.text()))) {
                    invoke(cli, "mcp", "remove", SERVER, "--scope", "user");
                }
                if (previous.launcher(launcher())) registerLauncher(cli);
                else register(cli, previous.command, previous.registeredJar());
            } catch (Exception rollback) {
                cause.addSuppressed(rollback);
                throw new IOException("Migration failed and automatic rollback failed. "
                        + "Inspect 'claude mcp get eclipse-debugger'.", cause);
            }
            throw new IOException("Migration failed; previous registration restored. " + cause.getMessage(), cause);
        }
        return "Registration updated to the Eclipse-bundled MCP server. Restart Claude Code.";
    }

    /**
     * OPEN-71: registers the current form. Windows: {@code cmd /c <launcher>}, a path that stays the same when Eclipse
     * or its Java is updated (the launcher is rewritten at every Eclipse start). Linux and macOS: Java directly, until
     * the .sh launcher has been tried there (OPEN-54); a stale entry then shows as "Needs an update".
     */
    private void registerCurrent(Path cli) throws Exception {
        if (isWindows()) {
            writeLauncher();
            registerLauncher(cli);
        } else {
            register(cli, locateJava().toString(), jar().toAbsolutePath().toString());
        }
    }

    private void registerLauncher(Path cli) throws Exception {
        Result add = invoke(cli, "mcp", "add", "--transport", "stdio", "--scope", "user", SERVER,
                "--", ClaudeRegistration.LAUNCHER_COMMAND, "/c", launcher().toAbsolutePath().toString());
        if (add.exit() != 0) throw new IOException("Claude registration failed: " + add.text());
    }

    private void register(Path cli, String command, String serverJar) throws Exception {
        Result add = invoke(cli, "mcp", "add", "--transport", "stdio", "--scope", "user", SERVER,
                "--", command, "-jar", serverJar);
        if (add.exit() != 0) throw new IOException("Claude registration failed: " + add.text());
    }

    private void verifyCurrent(Path cli) throws Exception {
        Result verify = invoke(cli, "mcp", "get", SERVER);
        if (verify.exit() != 0 || !currentForm(ClaudeRegistration.parse(verify.text()))) {
            throw new IOException("Claude Code registration does not match the bundled MCP server.");
        }
    }

    public String remove() throws Exception {
        Path cli = locateClaude();
        Result current = invoke(cli, "mcp", "get", SERVER);
        ClaudeRegistration.Form form = current.exit() != 0 ? ClaudeRegistration.Form.FOREIGN
                : ClaudeRegistration.parse(current.text()).form(jar(), launcher(), Path.of(System.getProperty("user.home")),
                        isWindows());
        if (form != ClaudeRegistration.Form.LAUNCHER && form != ClaudeRegistration.Form.DIRECT) {
            throw new IOException("Registration is not confirmed as belonging to this plugin; nothing removed.");
        }
        Result removed = invoke(cli, "mcp", "remove", SERVER, "--scope", "user");
        if (removed.exit() != 0) throw new IOException("Claude Code could not remove registration: " + removed.text());
        Files.deleteIfExists(marker());
        return "Removed the plugin's user-level registration. Other MCP settings were preserved.";
    }

    public static final class MigrationRequiredException extends IOException {
        public MigrationRequiredException(String existingCommand) {
            super("Previous Agentic Debugger registration detected: " + existingCommand);
        }
    }

    private void writeMarker() throws Exception {
        Properties props = new Properties();
        props.setProperty("server", SERVER);
        props.setProperty("jar", jar().toAbsolutePath().toString());
        props.setProperty("sha256", RuntimeJarInstaller.sha256(jar()));
        Path tmp = Files.createTempFile(directory, "claude-registration-", ".tmp");
        try {
            try (var out = Files.newOutputStream(tmp)) { props.store(out, "Agentic Debugger managed registration"); }
            Files.move(tmp, marker(), StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }


    private static Path locateJava() throws IOException {
        String executable = isWindows() ? "java.exe" : "java";
        Path bundled = Path.of(System.getProperty("java.home"), "bin", executable);
        if (Files.isRegularFile(bundled)) return bundled.toAbsolutePath();
        throw new IOException("Java runtime binary not found: " + bundled);
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    /**
     * OPEN-70: whether the {@code claude} command is there (PATH, then ~/.local/bin), for the welcome dialog after
     * installing. Only looks for the file; starts nothing, so it may run on the UI thread.
     */
    public static boolean claudeFound() {
        try {
            locateClaude();
            return true;
        } catch (IOException | RuntimeException notFound) {
            return false;
        }
    }

    private static Path locateClaude() throws IOException {
        String[] names = isWindows() ? new String[]{"claude.exe", "claude.cmd", "claude.bat"} : new String[]{"claude"};
        Map<String,String> env = System.getenv();
        String value = env.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase("PATH"))
                .map(Map.Entry::getValue).findFirst().orElse("");
        for (String part : value.split(java.util.regex.Pattern.quote(isWindows() ? ";" : ":"))) {
            String folder = part.trim().replaceAll("^\"|\"$", "");
            if (folder.isEmpty()) continue;
            for (String name : names) {
                Path path = Path.of(folder, name);
                if (Files.isRegularFile(path)) return path.toAbsolutePath();
            }
        }
        for (String name : names) {
            Path nativeBin = Path.of(System.getProperty("user.home"), ".local", "bin", name);
            if (Files.isRegularFile(nativeBin)) return nativeBin.toAbsolutePath();
        }
        throw new IOException("Claude Code CLI not found. Install Claude Code first and restart Eclipse.");
    }

    private static Result invoke(Path claude, String... args) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(claude.toString());
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!process.waitFor(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Claude Code CLI timed out");
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Result(process.exitValue(), output.strip());
    }

    private record Result(int exit, String text) { }
}
