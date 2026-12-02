package org.learningfromexperience.eclipse.agentdebug.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 unit tests for {@link ActivityLook} (LK-U1 to LK-U6, 1 Dec 2026): Agent Activity and the HTML report follow
 * Eclipse's light or dark look; light when it can't be told. No Eclipse needed: run by {@code mvn clean package}.
 *
 * @author Ayan Dutta
 */
class ActivityLookTest {

    @Test @DisplayName("LK-U1 nothing stored or anything unknown means Like Eclipse")
    void lkU1() {
        assertEquals(ActivityLook.LIKE_ECLIPSE, ActivityLook.choice(null));
        assertEquals(ActivityLook.LIKE_ECLIPSE, ActivityLook.choice("auto"));
        assertEquals(ActivityLook.LIKE_ECLIPSE, ActivityLook.choice("blue"));
        assertEquals(ActivityLook.LIGHT, ActivityLook.choice("light"));
        assertEquals(ActivityLook.DARK, ActivityLook.choice("dark"));
    }

    @Test @DisplayName("LK-U2 Like Eclipse follows Eclipse; unknown means light; Light and Dark win over Eclipse")
    void lkU2() {
        assertTrue(ActivityLook.dark(ActivityLook.LIKE_ECLIPSE, true));
        assertFalse(ActivityLook.dark(ActivityLook.LIKE_ECLIPSE, false));
        assertFalse(ActivityLook.dark(ActivityLook.LIKE_ECLIPSE, null), "neither dark nor light: light");
        assertFalse(ActivityLook.dark(ActivityLook.LIGHT, true));
        assertTrue(ActivityLook.dark(ActivityLook.DARK, false));
        assertTrue(ActivityLook.dark(ActivityLook.DARK, null));
    }

    @Test @DisplayName("LK-U3 a background is dark when its brightness is below half (Eclipse's dark and light themes, high contrast)")
    void lkU3() {
        assertTrue(ActivityLook.darkColour(0x2f, 0x2f, 0x2f), "dark theme editor");
        assertTrue(ActivityLook.darkColour(0x51, 0x56, 0x58), "dark theme window");
        assertTrue(ActivityLook.darkColour(0, 0, 0), "high contrast black");
        assertFalse(ActivityLook.darkColour(0xf0, 0xf0, 0xf0), "light theme window");
        assertFalse(ActivityLook.darkColour(255, 255, 255), "high contrast white");
        assertFalse(ActivityLook.darkColour(0x80, 0x80, 0x80), "exact middle grey: light");
    }

    @Test @DisplayName("LK-U4 the answer to a live event gets the look; anything else is left as it is")
    void lkU4() {
        assertEquals("{\"status\":\"success\",\"ideLook\":\"dark\"}", ActivityLook.withLook("{\"status\":\"success\"}", true));
        assertEquals("{\"status\":\"success\",\"ideLook\":\"light\"}", ActivityLook.withLook("{\"status\":\"success\"}", false));
        assertEquals("{\"ideLook\":\"light\"}", ActivityLook.withLook("{}", false));
        assertEquals("Unknown command", ActivityLook.withLook("Unknown command", true));
    }

    @Test @DisplayName("LK-U5 Eclipse's theme id: its dark themes say dark; others light; no id: unknown")
    void lkU5() {
        assertEquals(Boolean.TRUE, ActivityLook.darkThemeId("org.eclipse.e4.ui.css.theme.e4_dark"));
        assertEquals(Boolean.FALSE, ActivityLook.darkThemeId("org.eclipse.e4.ui.css.theme.e4_default"));
        assertEquals(Boolean.FALSE, ActivityLook.darkThemeId("org.eclipse.e4.ui.css.theme.e4_classic"));
        assertEquals(null, ActivityLook.darkThemeId(null));
        assertEquals(null, ActivityLook.darkThemeId(""));
    }

    @Test @DisplayName("LK-U6 the preference key is new: a light saved by the old page button (activityTheme) is not read")
    void lkU6() {
        assertEquals("activityLook", PerspectivePolicy.ACTIVITY_THEME);
    }

    @Test
    @DisplayName("LK-U7 the plugin's build stamp added to the answer (OPEN-95), only to a JSON answer and only a plain stamp")
    void lkU7() {
        assertEquals("{\"status\":\"success\",\"ideLook\":\"dark\",\"ideBuild\":\"3f2c1a9 + changes\"}",
                ActivityLook.withBuild("{\"status\":\"success\",\"ideLook\":\"dark\"}", "3f2c1a9 + changes"));
        assertEquals("{\"ideBuild\":\"unknown\"}", ActivityLook.withBuild("{}", "unknown"));
        assertEquals("Unknown command", ActivityLook.withBuild("Unknown command", "3f2c1a9"));
        assertEquals("{\"status\":\"success\"}", ActivityLook.withBuild("{\"status\":\"success\"}", null));
        assertEquals("{\"status\":\"success\"}", ActivityLook.withBuild("{\"status\":\"success\"}", "a\"b"));
    }
}
