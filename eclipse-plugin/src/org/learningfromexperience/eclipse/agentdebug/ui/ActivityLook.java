package org.learningfromexperience.eclipse.agentdebug.ui;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

/**
 * The look of Agent Activity and of the HTML report, light or dark (1 Dec 2026, Ayan: "follow Eclipse's theme; if it
 * is neither dark nor light, light").
 *
 * <p><b>The choice</b> (Preferences &gt; Agentic Debugger, "Look of Agent Activity"; preference
 * {@link PerspectivePolicy#ACTIVITY_THEME}): {@value #LIKE_ECLIPSE} (default), {@value #LIGHT} or {@value #DARK}. The
 * page's Light / Dark button sets Light or Dark.
 *
 * <p><b>Like Eclipse.</b> Dark when Eclipse's theme engine applies a dark theme (its standard preference names it), or
 * when the background colour of Eclipse's window is dark (brightness below half: other vendors' themes, the system's
 * high contrast). Light otherwise, and when neither can be told.
 *
 * <p><b>Who uses it.</b> The page ({@link ActivityPanel}) and the bridge: Eclipse adds {@code "ideLook"} to its answer to
 * each live activity event ({@link #withLook}), so the MCP server writes the HTML report in the same look. The look is
 * worked out on the UI thread ({@link #refresh()}) and kept here for the bridge thread.
 *
 * @author Ayan Dutta
 */
public final class ActivityLook {

    public static final String LIKE_ECLIPSE = "auto";
    public static final String LIGHT = "light";
    public static final String DARK = "dark";

    private static final String PLUGIN_ID = "org.learningfromexperience.eclipse.agentdebug";

    /** The look last worked out on the UI thread; light until then. */
    private static volatile boolean dark;

    private ActivityLook() {
    }

    /** The stored choice as one of the three values; anything else (nothing stored yet): Like Eclipse. */
    static String choice(String stored) {
        return LIGHT.equals(stored) || DARK.equals(stored) ? stored : LIKE_ECLIPSE;
    }

    /** Dark or not, from the choice and what Eclipse shows (null: unknown, so light). */
    static boolean dark(String choice, Boolean eclipseDark) {
        return switch (choice(choice)) {
            case DARK -> true;
            case LIGHT -> false;
            default -> Boolean.TRUE.equals(eclipseDark);
        };
    }

    /** A background colour is dark when its brightness (relative luminance, sRGB weights) is below half. */
    static boolean darkColour(int red, int green, int blue) {
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue < 127.5;
    }

    /** An IDE answer with the look added: {@code {"status":"success"}} becomes {@code {"status":"success","ideLook":"dark"}}. */
    static String withLook(String answer, boolean dark) {
        if (answer == null || !answer.endsWith("}")) return answer;
        return answer.substring(0, answer.length() - 1) + (answer.length() > 2 ? "," : "")
                + "\"ideLook\":\"" + (dark ? DARK : LIGHT) + "\"}";
    }

    /**
     * The answer to a live activity event with the current look added (any thread), and (OPEN-95) this plugin's build
     * stamp, so the MCP server's report can name the plugin build: {@code ...,"ideBuild":"3f2c1a9"}.
     */
    public static String withLook(String answer) {
        String stamp;
        try {
            stamp = Builds.PLUGIN;
        } catch (RuntimeException | LinkageError unknown) {
            stamp = null;
        }
        return withBuild(withLook(answer, dark), stamp);
    }

    /** OPEN-95: {@code {"status":"success","ideLook":"dark"}} becomes {@code {...,"ideBuild":"3f2c1a9"}}. */
    static String withBuild(String answer, String stamp) {
        if (answer == null || !answer.endsWith("}") || stamp == null || !stamp.matches("[0-9a-z +]+")) return answer;
        return answer.substring(0, answer.length() - 1) + (answer.length() > 2 ? "," : "") + "\"ideBuild\":\"" + stamp
                + "\"}";
    }

    /** The current look, as last worked out on the UI thread (any thread). */
    public static boolean dark() {
        return dark;
    }

    /** The stored choice (any thread). */
    public static String choice() {
        try {
            return choice(InstanceScope.INSTANCE.getNode(PLUGIN_ID).get(PerspectivePolicy.ACTIVITY_THEME, null));
        } catch (RuntimeException unreadable) {
            return LIKE_ECLIPSE;
        }
    }

    /** Stores the choice (Preferences or the page's button) and works the look out again. UI thread. */
    public static void choose(String choice) {
        try {
            var preferences = InstanceScope.INSTANCE.getNode(PLUGIN_ID);
            preferences.put(PerspectivePolicy.ACTIVITY_THEME, choice(choice));
            preferences.flush();
        } catch (Exception notStored) {
            // The look still changes for this session.
        }
        refresh();
    }

    /** Works the look out from the choice and Eclipse's window, keeps it and returns it. UI thread; never throws. */
    public static boolean refresh() {
        dark = dark(choice(), eclipseDark());
        return dark;
    }

    /**
     * Whether Eclipse looks dark: true, false, or null when it can't be told. UI thread.
     *
     * <p>Two signs; either one saying dark is enough. (1) The theme Eclipse's own theme engine applies, from its standard
     * preference ({@code org.eclipse.e4.ui.css.swt.theme / themeid}): Eclipse's dark themes have "dark" in their id.
     * (2) The background colour of Eclipse's window, for themes that name themselves otherwise.
     */
    static Boolean eclipseDark() {
        Boolean theme = darkThemeId(themeId());
        Boolean window = windowDark();
        if (Boolean.TRUE.equals(theme) || Boolean.TRUE.equals(window)) return Boolean.TRUE;
        return theme != null || window != null ? Boolean.FALSE : null;
    }

    /** Dark when the theme id names a dark theme; null when there is no id. */
    static Boolean darkThemeId(String themeId) {
        if (themeId == null || themeId.isBlank()) return null;
        return themeId.toLowerCase(java.util.Locale.ROOT).contains("dark");
    }

    /** The id of the theme Eclipse's theme engine applies (its own preference), or null. */
    private static String themeId() {
        try {
            return InstanceScope.INSTANCE.getNode("org.eclipse.e4.ui.css.swt.theme").get("themeid", null);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** Whether the background of Eclipse's window is dark: true, false, or null when it can't be told. UI thread. */
    private static Boolean windowDark() {
        try {
            Display display = Display.getCurrent();
            if (display == null || display.isDisposed()) return null;
            Shell shell = null;
            if (PlatformUI.isWorkbenchRunning()) {
                IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
                if (window == null && PlatformUI.getWorkbench().getWorkbenchWindowCount() > 0)
                    window = PlatformUI.getWorkbench().getWorkbenchWindows()[0];
                if (window != null) shell = window.getShell();
            }
            if (shell == null || shell.isDisposed()) return null;
            Color background = shell.getBackground();
            return background == null ? null : darkColour(background.getRed(), background.getGreen(), background.getBlue());
        } catch (RuntimeException | LinkageError unknown) {
            return null;
        }
    }
}
