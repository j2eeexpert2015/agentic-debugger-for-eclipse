package org.learningfromexperience.eclipse.agentdebug.ui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 unit tests for {@link StatusNote} (SN-U1 to SN-U3, OPEN-92): the setup note in the status bar. No Eclipse
 * needed.
 *
 * @author Ayan Dutta
 */
class StatusNoteTest {

    @Test @DisplayName("SN-U1 the note reads 'Agentic Debugger: N setup item(s) to review', without a warning sign")
    void snU1() {
        assertEquals("Agentic Debugger: 1 setup item to review", StatusNote.text(1));
        assertEquals("Agentic Debugger: 3 setup items to review", StatusNote.text(3));
        assertFalse(StatusNote.text(2).contains("⚠"), "no warning sign (Ayan 1 Dec 23:45)");
    }

    @Test @DisplayName("SN-U2 the tooltip: a title, one bulleted line per problem, then what a click does")
    void snU2() {
        assertEquals("Agentic Debugger setup\n• Claude Code: Not set up.\n• MCP server: Server jar not staged yet.\n"
                + "\nClick to open the setup check.",
                StatusNote.tooltip(List.of("Claude Code: Not set up.", "MCP server: Server jar not staged yet.")));
    }

    @Test @DisplayName("SN-U3 the dot's amber: deeper on a light status bar, lighter on a dark one")
    void snU3() {
        assertArrayEquals(new int[] {0xc2, 0x7c, 0x0e}, StatusNote.dotColour(false));
        assertArrayEquals(new int[] {0xd9, 0xa4, 0x41}, StatusNote.dotColour(true));
    }
}
