package org.learningfromexperience.eclipse.agentdebug.bridge;

/**
 * Whether the bridge command running on this thread used the debugged program's JVM: it launched or ended it, or read
 * or controlled its debug target, threads or frames (30 Nov, Agent Activity message flow: the diagram shows a hop to
 * the Target VM only when this says so). Marked by the operations, read once by {@link BridgeDispatcher} on the
 * worker thread that ran the command. Work the operations hand to another thread (the UI thread) is not seen; the
 * reply then simply carries no mark.
 *
 * @author Ayan Dutta
 */
public final class TargetVmUse {

    private static final ThreadLocal<Boolean> USED = new ThreadLocal<>();

    private TargetVmUse() {
    }

    /** The current command used the target JVM. */
    public static void mark() {
        USED.set(Boolean.TRUE);
    }

    /** Forgets any mark; called before a command runs. */
    static void reset() {
        USED.remove();
    }

    /** Whether the command that just ran used the target JVM; clears the mark. */
    static boolean take() {
        boolean used = Boolean.TRUE.equals(USED.get());
        USED.remove();
        return used;
    }

    /**
     * Adds {@code "targetVm":true} as the first field of a JSON object reply; any other reply is returned unchanged.
     */
    static String withMark(String response) {
        if (response == null) return null;
        String r = response.stripLeading();
        if (!r.startsWith("{") || r.contains("\"targetVm\"")) return response;
        String rest = r.substring(1).stripLeading();
        return "{\"targetVm\":true" + (rest.startsWith("}") ? "" : ",") + rest;
    }
}
