package org.learningfromexperience.eclipse.agentdebug.debug;

import org.eclipse.debug.core.DebugException;
import org.eclipse.jdt.core.dom.Message;
import org.eclipse.jdt.debug.core.IJavaBreakpoint;
import org.eclipse.jdt.debug.core.IJavaBreakpointListener;
import org.eclipse.jdt.debug.core.IJavaDebugTarget;
import org.eclipse.jdt.debug.core.IJavaLineBreakpoint;
import org.eclipse.jdt.debug.core.IJavaThread;
import org.eclipse.jdt.debug.core.IJavaType;
import org.eclipse.jdt.debug.core.JDIDebugModel;
import org.learningfromexperience.eclipse.agentdebug.bridge.GeneratedClassSkips;

/**
 * OPEN-85 (30 Nov): keeps the agent's line breakpoints out of classes generated at runtime, such as Spring's proxy
 * {@code ConfirmationService$$SpringCGLIB$$0}.
 *
 * <p>Eclipse asks every registered {@link IJavaBreakpointListener} before it puts a breakpoint into a loaded class
 * ({@code installingBreakpoint}), and it asks before it looks for line numbers. For a generated subclass of the
 * breakpoint's class ({@link GeneratedClassSkips#isGenerated}) this listener answers {@link #DONT_INSTALL}: such a
 * class has no line numbers, so the install could only fail, and the failure opens a modal dialog that holds up the
 * debugger until someone clicks OK. The real class still gets the breakpoint and stops there as usual.
 *
 * <p>Only the agent's own breakpoints are affected; the user's breakpoints and Eclipse's settings are left as they
 * are. Every skip is recorded for the agent and the report. Never throws: any problem means "no opinion".
 *
 * @author Ayan Dutta
 */
public final class GeneratedClassBreakpointFilter implements IJavaBreakpointListener {

    private static final GeneratedClassBreakpointFilter INSTANCE = new GeneratedClassBreakpointFilter();
    private static boolean registered;

    private GeneratedClassBreakpointFilter() {
    }

    /** Registers the filter with Eclipse's Java debugger once; later calls do nothing. */
    public static synchronized void register() {
        if (registered) return;
        JDIDebugModel.addJavaBreakpointListener(INSTANCE);
        registered = true;
    }

    @Override
    public int installingBreakpoint(IJavaDebugTarget target, IJavaBreakpoint breakpoint, IJavaType type) {
        try {
            if (!(breakpoint instanceof IJavaLineBreakpoint line) || type == null) return DONT_CARE;
            var marker = line.getMarker();
            if (marker == null || !marker.exists()
                    || !"agent".equals(marker.getAttribute(EclipseBreakpointService.OWNER_ATTRIBUTE, "user")))
                return DONT_CARE;
            String breakpointClass = line.getTypeName(), loaded = type.getName();
            if (!GeneratedClassSkips.isGenerated(breakpointClass, loaded)) return DONT_CARE;
            GeneratedClassSkips.record(breakpointClass, loaded, line.getLineNumber());
            return DONT_INSTALL;
        } catch (Exception | LinkageError unknown) {
            return DONT_CARE;
        }
    }

    @Override
    public void addingBreakpoint(IJavaDebugTarget target, IJavaBreakpoint breakpoint) {
    }

    @Override
    public void breakpointInstalled(IJavaDebugTarget target, IJavaBreakpoint breakpoint) {
    }

    @Override
    public int breakpointHit(IJavaThread thread, IJavaBreakpoint breakpoint) {
        return DONT_CARE;
    }

    @Override
    public void breakpointRemoved(IJavaDebugTarget target, IJavaBreakpoint breakpoint) {
    }

    @Override
    public void breakpointHasRuntimeException(IJavaLineBreakpoint breakpoint, DebugException exception) {
    }

    @Override
    public void breakpointHasCompilationErrors(IJavaLineBreakpoint breakpoint, Message[] errors) {
    }
}
