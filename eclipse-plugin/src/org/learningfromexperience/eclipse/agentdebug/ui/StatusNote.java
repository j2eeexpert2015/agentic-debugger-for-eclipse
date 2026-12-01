package org.learningfromexperience.eclipse.agentdebug.ui;

import java.util.List;

/**
 * The words of the setup note in the status bar (OPEN-92, Ayan 1 Dec 23:45, mockup {@code status-bar-note-mockup.html},
 * option 2): a small amber dot, then this text in the status bar's own colour; no warning sign. Kept apart from
 * {@link AgentStatusControl} so it can be tested without a display.
 *
 * @author Ayan Dutta
 */
final class StatusNote {

    private StatusNote() {
    }

    /** "Agentic Debugger: 1 setup item to review" / "… 2 setup items to review". */
    static String text(int problems) {
        return "Agentic Debugger: " + problems + (problems == 1 ? " setup item to review" : " setup items to review");
    }

    /** The tooltip: a title, one bulleted line per problem, then what a click does. */
    static String tooltip(List<String> problems) {
        StringBuilder tip = new StringBuilder("Agentic Debugger setup\n");
        for (String line : problems) tip.append("• ").append(line).append('\n');
        return tip.append("\nClick to open the setup check.").toString();
    }

    /** The dot's colour: a deeper amber on a light status bar, a lighter amber on a dark one (as in the mockup). */
    static int[] dotColour(boolean darkBar) {
        return darkBar ? new int[] {0xd9, 0xa4, 0x41} : new int[] {0xc2, 0x7c, 0x0e};
    }
}
