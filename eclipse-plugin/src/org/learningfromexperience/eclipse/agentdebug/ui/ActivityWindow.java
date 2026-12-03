package org.learningfromexperience.eclipse.agentdebug.ui;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.swt.SWT;
import org.eclipse.swt.SWTError;
import org.eclipse.swt.SWTException;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Monitor;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;

/**
 * Agent Activity in a window of its own (OPEN-36, default; user check 25 Nov 02:38).
 *
 * <p><b>Why a window of its own.</b> An Eclipse view, also a floating one, belongs to one perspective: when Eclipse
 * switched to the Debug perspective, the view of the Java perspective was hidden, and the Debug perspective's copy was
 * not shown reliably. This window belongs to the Eclipse window instead: it stays above Eclipse (not above other
 * programs, so the Claude terminal stays usable), moves to the background and is minimized with Eclipse, and no
 * perspective change, view or console output can hide it.
 *
 * <p><b>Place.</b> The first time at the left edge of the Eclipse window (bottom left; until 30 Nov the right edge), from near the bottom to a little above the
 * middle ({@link PerspectivePolicy#floatingBounds}). Wherever the user drags or resizes it, it opens there next time
 * (saved in the plugin's preferences; a place on a screen that is no longer connected is not used).
 *
 * <p><b>Opening.</b> Opened by {@link ActivityViewOpener} when an investigation starts, without taking the keyboard
 * from the terminal: if Eclipse was the active program, the window that was active is made active again. Closed by
 * the user, it stays closed until the next investigation, or until the status bar's agent status is clicked. One
 * window per Eclipse session; the content is {@link ActivityPanel}, the same as the docked view.
 *
 * <p>Never throws to its callers: Agent Activity is a convenience and must never affect debugging.
 *
 * @author Ayan Dutta
 */
final class ActivityWindow {

    private static final String PLUGIN_ID = "org.learningfromexperience.eclipse.agentdebug";
    private static Shell shell;
    private static ActivityPanel panel;
    /** True while the window is kept ready off-screen (visible to Windows, not to the user). */
    private static boolean parked;
    /** Off-screen place of a parked window: far outside every screen. */
    private static final int PARK = -32000;
    /**
     * OPEN-91, for the UI test only (UI-06f): when this system property is "true", the next window creation fails once
     * the way a slow Edge start does, and the property is cleared. Never set in normal use.
     */
    static final String FAIL_ONCE = "agentdebug.test.failActivityWindowOnce";

    private ActivityWindow() {
    }

    /** True while the window is open (UI thread). */
    static boolean isOpen() {
        return shell != null && !shell.isDisposed();
    }

    /**
     * Opens the window, or shows it again when it is minimized or hidden. Call on the UI thread.
     *
     * @param window the Eclipse window it belongs to
     * @param activate true when the user asked for it (status bar click): the window then becomes active; false when
     *        it opens by itself, and the keyboard stays where it was
     */
    static void open(IWorkbenchWindow window, boolean activate) {
        try {
            if (isOpen()) {
                Shell before = shell.getDisplay().getActiveShell();
                if (parked) {
                    parked = false;
                    int[] at = firstPlace(shell.getParent() instanceof Shell owner ? owner : shell, shell.getDisplay());
                    shell.setBounds(at[0], at[1], at[2], at[3]);
                }
                if (shell.getMinimized()) shell.setMinimized(false);
                if (!shell.getVisible()) {
                    shell.setVisible(true);   // a prepared or hidden window
                    if (panel != null) panel.reload();   // its page may not have been painted while hidden
                }
                if (activate) {
                    shell.setActive();
                } else if (before != null && !before.isDisposed() && before != shell) {
                    before.setActive();   // opened by itself: the keyboard stays where it was
                }
                return;
            }
            Shell owner = window.getShell();
            if (owner == null || owner.isDisposed()) return;
            Shell before = owner.getDisplay().getActiveShell();
            Shell created = create(window);
            if (created == null) return;

            created.setVisible(true);   // not open(): open() would also make it the active window
            if (activate) {
                created.setActive();
            } else if (before != null && !before.isDisposed() && before != created) {
                before.setActive();     // Eclipse was the active program: give the keyboard back to where it was
            }
        } catch (Exception | LinkageError | SWTError unavailable) {
            Platform.getLog(ActivityWindow.class).warn("[Agentic Debugger] Could not open the Agent Activity window: "
                    + unavailable);
        }
    }

    /**
     * Creates the window ahead of time, so a later {@link #open} shows it at once (Ayan 30 Nov: opening it creates an
     * Edge browser, about a second or two on Eclipse's UI thread, which made the start of an investigation feel slow).
     * It is visible but parked off-screen, not hidden: Edge did not draw a page in a window created hidden (blank
     * white window, Ayan's trial 30 Nov 01:56 and 02:03).
     * Used only when Agent Activity opens by itself at the start ({@link PerspectivePolicy#OPEN_ACTIVITY_ON_START}).
     * Call on the UI thread; does nothing when the window exists.
     */
    static void prepare(IWorkbenchWindow window) {
        try {
            if (isOpen()) return;
            Shell owner = window.getShell();
            Shell before = owner == null || owner.isDisposed() ? null : owner.getDisplay().getActiveShell();
            Shell created = create(window);
            if (created == null) return;
            park(created);
            if (before != null && !before.isDisposed() && before != created) before.setActive();
        } catch (Exception | LinkageError | SWTError unavailable) {
            Platform.getLog(ActivityWindow.class).warn("[Agentic Debugger] Could not prepare the Agent Activity window: "
                    + unavailable);
        }
    }

    /** True while the window is kept ready: it opens by itself at the start and is in its own window. */
    static boolean keptReady() {
        IEclipsePreferences settings = preferences();
        return PerspectivePolicy.openActivityOnStart(settings.get(PerspectivePolicy.OPEN_ACTIVITY_ON_START, null))
                && PerspectivePolicy.floatingActivityView(settings.get(PerspectivePolicy.FLOATING_ACTIVITY_VIEW, null));
    }

    /** Closes the window (for example when the user switches to the docked view). */
    static void close() {
        if (isOpen()) shell.dispose();
    }

    /** Creates the window, not yet visible; null when Eclipse's window is gone. */
    private static Shell create(IWorkbenchWindow window) {
        Shell owner = window.getShell();
        if (owner == null || owner.isDisposed()) return null;
        Display display = owner.getDisplay();
        // 2 Dec (Ayan 18:22, "go for 1"): a minimize button too. The window stays owned by Eclipse (above it, hidden
        // with it), so Windows shows it minimized as a small title bar at the bottom left, not on the taskbar; open()
        // (a new investigation, the status bar click) restores it.
        Shell created = new Shell(owner, SWT.TITLE | SWT.CLOSE | SWT.MIN | SWT.MAX | SWT.RESIZE | SWT.MODELESS);
        shell = created;
        try {
            created.setText("Agent Activity");
            // OPEN-104: our own icon, so the window can be told apart from Eclipse; Eclipse's when ours cannot load.
            Image[] ours = AgentIcons.window(display);
            created.setImages(ours != null ? ours : owner.getImages());
            created.setLayout(new FillLayout());
            if (Boolean.getBoolean(FAIL_ONCE)) {
                System.clearProperty(FAIL_ONCE);
                throw new SWTException("Simulated failure to start the browser (" + FAIL_ONCE + ")");
            }
            panel = new ActivityPanel(created, () -> page(window),
                    reason -> created.setText("Agent Activity - " + reason));
            int[] at = firstPlace(owner, display);
            created.setBounds(at[0], at[1], at[2], at[3]);
            created.addListener(SWT.Move, event -> remember(created));
            created.addListener(SWT.Resize, event -> remember(created));
            created.addListener(SWT.Dispose, event -> closed(created));
            // Kept ready: closing only hides it, so the next start shows it at once (no new browser).
            created.addListener(SWT.Close, event -> {
                if (keptReady()) {
                    event.doit = false;
                    park(created);
                }
            });
            return created;
        } catch (RuntimeException | LinkageError | SWTError failed) {
            discard(created);
            throw failed;
        }
    }

    /**
     * OPEN-91: forgets a window whose creation failed (Edge, WebView2, did not start in time: "Waiting for Edge
     * operation to terminate timed out"). Before, the half-made window was kept: {@link #isOpen} stayed true, so every
     * later opening showed that window without a page. Now the next opening (the next investigation, or a click on the
     * status bar's agent status) creates a new window.
     */
    private static void discard(Shell failed) {
        ActivityPanel made = shell == failed ? panel : null;
        if (shell == failed) {
            shell = null;
            panel = null;
            parked = false;
        }
        try {
            if (made != null) made.dispose();   // stops its listener and timer when it was made before the failure
        } catch (RuntimeException | SWTError ignored) {
            // Disposing the window below is what matters.
        }
        try {
            if (!failed.isDisposed()) failed.dispose();
        } catch (RuntimeException | SWTError ignored) {
            // Already forgotten; nothing more to do.
        }
    }

    /** Moves the window off-screen and keeps it visible there, so its browser stays alive and drawn. */
    private static void park(Shell window) {
        parked = true;
        if (window.getMaximized()) window.setMaximized(false);
        Rectangle b = window.getBounds();
        window.setBounds(PARK, PARK, Math.max(b.width, PerspectivePolicy.FLOATING_MIN_WIDTH),
                Math.max(b.height, PerspectivePolicy.FLOATING_MIN_HEIGHT));
        // Closed while minimized (2 Dec, minimize button): restored off-screen, so the browser stays drawn as before.
        if (window.getMinimized()) window.setMinimized(false);
        if (!window.getVisible()) window.setVisible(true);
    }

    private static IWorkbenchPage page(IWorkbenchWindow window) {
        try {
            return window.getActivePage();
        } catch (RuntimeException gone) {
            return null;
        }
    }

    /** Where the user last put it if that is still on a screen, otherwise the first place at the bottom left. */
    private static int[] firstPlace(Shell owner, Display display) {
        int[] saved = PerspectivePolicy.parseBounds(preferences().get(PerspectivePolicy.ACTIVITY_WINDOW_BOUNDS, null));
        if (saved != null) {
            List<int[]> screens = new ArrayList<>();
            for (Monitor monitor : display.getMonitors()) {
                Rectangle area = monitor.getClientArea();
                screens.add(new int[] {area.x, area.y, area.width, area.height});
            }
            if (PerspectivePolicy.titleOnScreen(saved, screens)) return saved;
        }
        Rectangle eclipse = owner.getBounds();
        return PerspectivePolicy.floatingBounds(eclipse.x, eclipse.y, eclipse.width, eclipse.height);
    }

    /** Keeps the place and size while the window is in its normal state (not maximized or minimized). */
    private static void remember(Shell window) {
        if (parked || window.isDisposed() || !window.getVisible() || window.getMaximized() || window.getMinimized()) return;
        Rectangle b = window.getBounds();
        preferences().put(PerspectivePolicy.ACTIVITY_WINDOW_BOUNDS,
                PerspectivePolicy.formatBounds(b.x, b.y, b.width, b.height));
    }

    private static void closed(Shell window) {
        if (panel != null) panel.dispose();
        panel = null;
        if (shell == window) {
            shell = null;
            parked = false;
        }
        try {
            preferences().flush();
        } catch (Exception notSaved) {
            // The place is kept for this Eclipse session anyway.
        }
    }

    private static IEclipsePreferences preferences() {
        return InstanceScope.INSTANCE.getNode(PLUGIN_ID);
    }
}
