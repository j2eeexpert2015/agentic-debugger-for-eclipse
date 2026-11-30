package org.learningfromexperience.eclipse.agentdebug.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * OPEN-85: which loaded classes count as generated at runtime, and how the skips reach the agent's next reply.
 */
class GeneratedClassSkipsTest {

    private static final String SERVICE = "org.example.confirmation.ConfirmationService";

    @AfterEach
    void forget() {
        GeneratedClassSkips.clear();
    }

    @Test
    @DisplayName("GS-U1 Spring, Hibernate, Byte Buddy and Mockito subclasses are generated; nested and other classes are not")
    void gsU1() {
        assertTrue(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$$SpringCGLIB$$0"));
        assertTrue(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$$EnhancerBySpringCGLIB$$4f2a1b"));
        assertTrue(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$HibernateProxy$Ab12"));
        assertTrue(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$ByteBuddy$xyz"));
        assertTrue(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$MockitoMock$123"));
        assertFalse(GeneratedClassSkips.isGenerated(SERVICE, SERVICE), "the class itself");
        assertFalse(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$Inner"), "a nested class");
        assertFalse(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "$1"), "an anonymous class");
        assertFalse(GeneratedClassSkips.isGenerated(SERVICE, SERVICE + "Impl$$SpringCGLIB$$0"), "another class's proxy");
        assertFalse(GeneratedClassSkips.isGenerated(null, SERVICE + "$$SpringCGLIB$$0"));
        assertFalse(GeneratedClassSkips.isGenerated(SERVICE, null));
    }

    @Test
    @DisplayName("GS-U2 the next agent reply carries the skips once, grouped by class with sorted lines")
    void gsU2() {
        GeneratedClassSkips.record(SERVICE, SERVICE + "$$SpringCGLIB$$0", 35);
        GeneratedClassSkips.record(SERVICE, SERVICE + "$$SpringCGLIB$$0", 33);
        assertEquals("{\"status\":\"success\"}", GeneratedClassSkips.withNote("PING", "{\"status\":\"success\"}"),
                "a command the agent did not send keeps its reply and leaves the note waiting");
        String reply = GeneratedClassSkips.withNote("WAIT_FOR_STOP", "{\"status\":\"success\",\"stopped\":false}");
        assertTrue(reply.startsWith("{\"status\":\"success\",\"stopped\":false,\"" + GeneratedClassSkips.FIELD
                + "\":[{\"generatedClass\":\"" + SERVICE + "$$SpringCGLIB$$0\",\"breakpointClass\":\"" + SERVICE
                + "\",\"lines\":[33,35]}],\"" + GeneratedClassSkips.FIELD + "Note\":\""), reply);
        assertTrue(reply.endsWith("\"}"), reply);
        assertEquals("{\"status\":\"success\"}", GeneratedClassSkips.withNote("WAIT_FOR_STOP", "{\"status\":\"success\"}"),
                "told once");
    }

    @Test
    @DisplayName("GS-U3 an empty object, a reply that is not JSON and no pending skip are handled")
    void gsU3() {
        assertEquals("{}", GeneratedClassSkips.withNote("WAIT_FOR_STOP", "{}"), "nothing pending");
        GeneratedClassSkips.record(SERVICE, SERVICE + "$$SpringCGLIB$$0", 7);
        assertEquals("plain text", GeneratedClassSkips.withNote("WAIT_FOR_STOP", "plain text"));
        String empty = GeneratedClassSkips.withNote("GET_PROCESS_OUTPUT", "{}");
        assertTrue(empty.startsWith("{\"" + GeneratedClassSkips.FIELD + "\":[{"), empty);
        assertTrue(empty.contains("\"lines\":[7]"), empty);
    }
}
