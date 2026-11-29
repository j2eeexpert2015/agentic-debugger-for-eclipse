package org.learningfromexperience.eclipse.agentdebug.ui;

import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IPerspectiveDescriptor;
import org.eclipse.ui.PerspectiveAdapter;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.learningfromexperience.agentdebug.report.activity.ActivityStore;

/**
 * Prepares Eclipse when an agent investigation starts (OPEN-36): switches to the Debug perspective if the preference
 * says so, carrying Copilot's Chat view along. <b>Agent Activity is not opened by itself any more</b> (Ayan, 29 Nov
 * 01:15): the user opens it from the agent status in the status bar (bottom left), as its own window (default) or as a
 * docked view (Preferences &gt; Agentic Debugger), wherever it was last put. No notification popup at the end (removed
 * 26 Nov, OPEN-52).
 *
 * <p>A floating view this plugin made before 25 Nov ({@link ActivityViewPlacement#AUTO_FLOATED}) is still closed in
 * each perspective it shows up in, so there is only one Agent Activity.
 *
 * @author Ayan Dutta
 */
public final class ActivityViewOpener {

    private static final AtomicReference<String> opened = new AtomicReference<>();
    private static final AtomicReference<String> notified = new AtomicReference<>();
    private static volatile boolean installed;

    private ActivityViewOpener() {
    }

    /** Starts listening to the store; called once at startup. */
    public static synchronized void install() {
        if (installed) return;
        installed = true;
        ActivityStore.global().addListener(ActivityViewOpener::changed);
        prepareIfKeptReady();
    }

    private static void changed(String investigationId) {
        ActivityStore.Investigation current = ActivityStore.global().current();
        if (current == null || !current.id().equals(investigationId)) return;
        if (current.finished()) {
            if (!investigationId.equals(notified.getAndSet(investigationId))) {
                Display display = Display.getDefault();
                if (display != null && !display.isDisposed()) display.asyncExec(ActivityViewOpener::keepInView);
            }
            return;
        }
        String before = opened.getAndSet(investigationId);
        if (investigationId.equals(before)) return;
        Display display = Display.getDefault();
        if (display == null || display.isDisposed()) return;
        display.asyncExec(ActivityViewOpener::show);
    }

    private static void keepInView() {
        try {
            // The perspective may have changed during the run (for example to Debug): keep the view clear there too.
            IWorkbenchWindow window = PlatformUI.isWorkbenchRunning() ? PlatformUI.getWorkbench().getActiveWorkbenchWindow() : null;
            IWorkbenchPage page = window == null ? null : window.getActivePage();
            if (ownWindow() && page != null) ActivityViewPlacement.hideAutoFloated(window, page);
        } catch (Exception | LinkageError ignored) {
            // Placement is a convenience.
        }
    }

    private static void show() {
        try {
            if (!PlatformUI.isWorkbenchRunning()) return;
            IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
            if (window == null) {
                IWorkbenchWindow[] windows = PlatformUI.getWorkbench().getWorkbenchWindows();
                if (windows.length == 0) return;
                window = windows[0];
            }
            listenToPerspectives(window);
            IWorkbenchPage page = window.getActivePage();
            if (page == null) return;
            if (switchToDebug()) {
                IPerspectiveDescriptor debug = PlatformUI.getWorkbench().getPerspectiveRegistry()
                        .findPerspectiveWithId(DEBUG_PERSPECTIVE);
                if (debug != null && (page.getPerspective() == null || !DEBUG_PERSPECTIVE.equals(page.getPerspective().getId())))
                    TerminalCarrier.switchPerspective(window, page, debug);   // Copilot's Chat comes along
            }
            if (ownWindow()) ActivityViewPlacement.hideAutoFloated(window, page);   // leftovers from before 25 Nov
            // Agent Activity opens here unless the user turned it off (Ayan 30 Nov 00:05-00:09; it did not open by
            // itself 29 Nov 01:15 to 30 Nov): the own window shows without taking the keyboard, or the docked view
            // without being activated.
            if (openOnStart()) {
                if (ownWindow()) ActivityWindow.open(window, false);
                else page.showView(AgentActivityView.ID, null, IWorkbenchPage.VIEW_VISIBLE);
            }
        } catch (Exception | LinkageError unavailable) {
            // A convenience; it must never affect debugging.
            Platform.getLog(ActivityViewOpener.class).warn("[Agentic Debugger] Could not prepare the investigation's"
                    + " perspective: " + unavailable);
        }
    }

    /** Whether Agent Activity opens by itself when an investigation starts (on unless the user turned it off). */
    static boolean openOnStart() {
        return PerspectivePolicy.openActivityOnStart(InstanceScope.INSTANCE
                .getNode("org.learningfromexperience.eclipse.agentdebug").get(PerspectivePolicy.OPEN_ACTIVITY_ON_START, null));
    }

    /**
     * Prepares the own window hidden when it is kept ready ({@link ActivityWindow#keptReady}), so the first start of
     * an investigation does not wait for a new browser. Runs once on the UI thread after Eclipse's window exists;
     * also called when the user turns the preference on.
     */
    static void prepareIfKeptReady() {
        Display display = Display.getDefault();
        if (display == null || display.isDisposed()) return;
        display.asyncExec(() -> {
            try {
                if (!PlatformUI.isWorkbenchRunning() || !ActivityWindow.keptReady()) return;
                IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
                if (window == null) {
                    IWorkbenchWindow[] windows = PlatformUI.getWorkbench().getWorkbenchWindows();
                    if (windows.length == 0) return;
                    window = windows[0];
                }
                ActivityWindow.prepare(window);
            } catch (Exception | LinkageError ignored) {
                // Only a head start; the window is created when it is first needed.
            }
        });
    }

    /** Agent Activity in its own window (default), or as a docked view: Preferences &gt; Agentic Debugger. */
    static boolean ownWindow() {
        return PerspectivePolicy.floatingActivityView(InstanceScope.INSTANCE
                .getNode("org.learningfromexperience.eclipse.agentdebug").get(PerspectivePolicy.FLOATING_ACTIVITY_VIEW, null));
    }

    /**
     * Whether the session will run in the Debug perspective: this plugin's preference, or Eclipse's own Run/Debug >
     * Perspectives setting "Open the associated perspective when an application suspends" set to Always.
     */
    static boolean switchToDebug() {
        boolean ours = PerspectivePolicy.switchToDebugPerspective(InstanceScope.INSTANCE
                .getNode("org.learningfromexperience.eclipse.agentdebug").get(PerspectivePolicy.SWITCH_TO_DEBUG_PERSPECTIVE, null));
        String eclipse = InstanceScope.INSTANCE.getNode("org.eclipse.debug.ui")
                .get("org.eclipse.debug.ui.switch_perspective_on_suspend", "prompt");
        return ours || "always".equalsIgnoreCase(eclipse);
    }

    private static final String DEBUG_PERSPECTIVE = "org.eclipse.debug.ui.DebugPerspective";
    private static final java.util.Set<IWorkbenchWindow> watched = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /**
     * Whatever changes the perspective during an investigation (this plugin, Eclipse's own setting, the user): the
     * docked view is shown again in the new perspective, so it is never left behind; with the own window, an earlier
     * floating view of this plugin is closed there (the window itself is not affected by perspectives).
     */
    private static void listenToPerspectives(IWorkbenchWindow window) {
        synchronized (watched) {
            if (!watched.add(window)) return;
        }
        window.addPerspectiveListener(new PerspectiveAdapter() {
            /** Terminal views of the perspective being left, for a switch this plugin did not make itself. */
            private java.util.List<TerminalCarrier.Open> leaving = java.util.List.of();

            @Override
            public void perspectiveDeactivated(IWorkbenchPage page, IPerspectiveDescriptor perspective) {
                ActivityStore.Investigation current = ActivityStore.global().current();
                leaving = current != null && !current.finished() ? TerminalCarrier.open(page) : java.util.List.of();
            }

            @Override
            public void perspectiveActivated(IWorkbenchPage page, IPerspectiveDescriptor perspective) {
                java.util.List<TerminalCarrier.Open> terminals = leaving;
                leaving = java.util.List.of();
                if (!terminals.isEmpty()) {
                    // Eclipse's own switch on suspend, or the user's, during an investigation: the terminals come along.
                    Display shown = Display.getDefault();
                    if (shown != null && !shown.isDisposed())
                        shown.asyncExec(() -> TerminalCarrier.carry(window, page, terminals));
                }
                if (!ownWindow()) return;                     // the docked view is not shown by itself (29 Nov)
                Display display = Display.getDefault();
                if (display == null || display.isDisposed()) return;
                display.asyncExec(() -> {
                    try {
                        ActivityViewPlacement.hideAutoFloated(window, page);
                    } catch (Exception | LinkageError ignored) {
                        // A convenience only.
                    }
                });
            }
        });
    }}
