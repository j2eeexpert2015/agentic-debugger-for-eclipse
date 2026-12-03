package org.learningfromexperience.eclipse.agentdebug.uitests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.swt.finder.utils.SWTBotPreferences;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * UI-06 (Ayan 30 Nov 2026: "simulate this kind of scenario so that it handles properly, and also the scenarios where
 * this does not happen"): real recorded runs played into the real Agent Activity window, event by event, the way the
 * MCP server sends them ({@code AUTH <token> ACTIVITY_EVENT <base64url>} on this Eclipse's bridge port). After every
 * event the page is drawn again and must not fail; at the end the finished page is checked and every replay step is
 * shown once.
 * <p>Two runs broke the page before activity-app-20 (Spring Boot 30 Nov 03:36: a wait that ended without a pause, two
 * variable reads in parallel; the same run with "Program ended"): the window froze and the report's replay stopped at
 * 0:00. Three runs always worked and must keep working (plain Java, four pauses, one pause). The event files are the
 * ones the report module's ActivityRunsTest plays into the store alone.
 * <p>The plugin exports no packages, so the test goes through the bridge, like the MCP server, and reads the page
 * through the browser's script, like a user reads the window.
 *
 * @author Ayan Dutta
 */
@TestMethodOrder(MethodOrderer.MethodName.class)
public class AgentActivityUiTest {

    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("AGENTDEBUG_PORT", "8765"));
    private static final long WAIT_MS = 30_000;
    private static final String NO_BROWSER = "no embedded browser";
    private static SWTWorkbenchBot bot;
    /** The same name as ActivityWindow.FAIL_ONCE (the plugin exports no packages). */
    private static final String FAIL_ONCE = "agentdebug.test.failActivityWindowOnce";

    // The checks the page runs; the same text is used by the browser check outside Eclipse (docs/developer/handoff.md, -21).
    // JS-CHECK-BEGIN
    /** After an event: draws the page at its current moment; "ok <id> <steps> <running> <outcome>" or the error. */
    static final String CHECK_JS = "try{if(!window.M||M.none)return 'none';"
            + "var r=0;for(var i=0;i<M.steps.length;i++)if(M.steps[i].status==='RUNNING')r++;"
            + "draw(nowT());return 'ok '+M.id+' '+M.steps.length+' '+r+' '+(M.outcome||'-');"
            + "}catch(e){return 'error '+e+' '+(e&&e.stack?e.stack:'');}";
    /** At the end: what is shown, then every replay step and back; "chip|calls|steps|fin|rows|chipAfter|said" or the error. */
    static final String FINAL_JS = "try{var q=function(s){return document.querySelectorAll(s).length;};"
            + "var chip=document.querySelector('.nowbar .chip'),c=chip?chip.innerText.trim():'';"
            + "var calls=q('#tcb tr'),fin=!!document.getElementById('fin'),R=rplRows();"
            + "for(var i=0;i<R.length;i++)rplShow(i);rplExit();"
            + "var after=document.querySelector('.nowbar .chip');"
            + "var w=0,x=0,L=document.querySelectorAll('#dbg .conn');for(var j=0;j<L.length;j++){var t=L[j].innerText;"
            + "if(t.indexOf('no breakpoint reached')>=0)w++;if(t.indexOf('Program ended')>=0)x++;}"
            + "var says='wait='+w+' ended='+x;"
            + "return [c,calls,M.steps.length,fin,R.length,after?after.innerText.trim():'',says].join('|');"
            + "}catch(e){return 'error '+e+' '+(e&&e.stack?e.stack:'');}";
    /** After the finish (activity-app-23/24): the end notice's title, how many requests and answers in the call log list their hops (of how many), the first hop lines, the notice's OK button. */
    static final String NOTICE_JS = "try{var h=document.querySelector('#endn h2');"
            + "return (h?h.textContent:'-')+'|'+document.querySelectorAll('#p1log li.c-req .hps,#p1log li.c-res .hps').length"
            + "+'|'+document.querySelectorAll('#p1log li.c-req,#p1log li.c-res').length+'|'"
            + "+((document.querySelector('#p1log li .hps')||{}).textContent||'')"
            + "+'|'+((document.querySelector('#endn .okb')||{}).textContent||'');"
            + "}catch(e){return 'error '+e;}";
    /** UI-06i: on which tab, Follow, scroll position, the Timeline's end, window height, page height, the page's own log. */
    static final String FOLLOW_JS = "try{var b=document.getElementById('p2b'),l=b&&b.lastElementChild,r=l?l.getBoundingClientRect():null;"
            + "return [avOn&&avTab==='tl'?'tl':'other',follow,Math.round(window.pageYOffset),r?Math.round(r.bottom):-1,"
            + "window.innerHeight,document.documentElement.scrollHeight,(typeof tlLog==='undefined'?'no log':tlLog.join(' ; '))].join('|');"
            + "}catch(e){return 'error '+e;}";
    // JS-CHECK-END

    @BeforeAll
    public static void start() {
        SWTBotPreferences.TIMEOUT = 60_000;
        bot = new SWTWorkbenchBot();
    }

    /** UI-06a: plain Java, one pause, calls one at a time (always worked). */
    @Test
    public void ui06aJavaOnePause() throws Exception {
        assertEquals("wait=0 ended=1", play("java-orderbatch"), "no wait without a pause; the program ends once, at the cleanup");
    }

    /** UI-06b: Spring Boot, four pauses in three classes (always worked). */
    @Test
    public void ui06bSpringFourPauses() throws Exception {
        assertEquals("wait=0 ended=1", play("spring-four-pauses"), "no wait without a pause; the program ends once, at the cleanup");
    }

    /** UI-06c: Spring Boot, one pause (always worked). */
    @Test
    public void ui06cSpringOnePause() throws Exception {
        assertEquals("wait=0 ended=1", play("spring-one-pause"), "no wait without a pause; the program ends once, at the cleanup");
    }

    /** UI-06d: a wait that ends without a pause, then two reads in parallel (froze the window before -20). */
    @Test
    public void ui06dWaitWithoutPauseAndParallelReads() throws Exception {
        assertEquals("wait=1 ended=1", play("spring-parallel-and-timeout"), "the wait without a pause is shown once, not as the end");
    }

    /** UI-06e: the same, but the wait ends with "Program ended" (froze the window before -20). */
    @Test
    public void ui06eWaitEndsProgramEnded() throws Exception {
        assertEquals("wait=0 ended=2", play("spring-wait-ends-program-ended"), "the program ends during the wait, and again at the cleanup");
    }

    /**
     * UI-06f (OPEN-91): the Agent Activity window could not be made once (Edge started too slowly: "Waiting for Edge
     * operation to terminate timed out", GitHub runner 1-2 Dec). A whole run is sent while it fails; the next run must
     * open a new window with its page. Before OPEN-91 the half-made window was kept and showed no page from then on.
     */
    @Test
    public void ui06fWindowOpensAgainAfterFailedStart() throws Exception {
        // The window of the earlier runs is closed for good, so the next investigation creates a new one.
        UIThreadRunnable.syncExec(() -> {
            for (Shell shell : Display.getDefault().getShells())
                if (!shell.isDisposed() && shell.getText().startsWith("Agent Activity")) shell.dispose();
        });
        System.setProperty(FAIL_ONCE, "true");
        try {
            // New investigation ids: the store adds to an investigation it already knows (UI-06a/c played these runs).
            Run run = Run.load("java-orderbatch").withId("ui06f-failed");
            String token = token();
            for (int k = 0; k < run.events.size(); k++) {
                String answer = send(token, run.events.get(k));
                assertTrue(answer.startsWith("{\"status\":\"success\""), "event " + k + " while the window fails: " + answer);
            }
            long deadline = System.currentTimeMillis() + WAIT_MS;
            while (System.getProperty(FAIL_ONCE) != null && System.currentTimeMillis() < deadline) Thread.sleep(150);
            assertEquals(null, System.getProperty(FAIL_ONCE), "the window was tried, and failed once, during the run");
            Thread.sleep(500);
            assertTrue(!windows().contains("\"Agent Activity"), "the failed window is not kept: " + windows());
        } finally {
            System.clearProperty(FAIL_ONCE);
        }
        assertEquals("wait=0 ended=1", play(Run.load("spring-one-pause").withId("ui06f-again"), "spring-one-pause again"),
                "the next run opens a new window with its page");
    }

    /**
     * UI-06g (OPEN-99, Ayan 2 Dec 18:22): the window has a minimize button, and a minimized window comes back by
     * itself when the next investigation starts.
     */
    @Test
    public void ui06gMinimizedWindowComesBack() throws Exception {
        String[] state = new String[1];
        UIThreadRunnable.syncExec(() -> {
            for (Shell shell : Display.getDefault().getShells()) {
                if (shell.isDisposed() || !shell.getText().startsWith("Agent Activity")) continue;
                boolean button = (shell.getStyle() & SWT.MIN) != 0;
                shell.setMinimized(true);
                state[0] = button + " " + shell.getMinimized();
            }
        });
        assertEquals("true true", state[0], "a minimize button, and the window minimized");
        assertEquals("wait=0 ended=1", play(Run.load("spring-one-pause").withId("ui06g-minimized"), "spring-one-pause minimized"),
                "the next run shows its page");
        UIThreadRunnable.syncExec(() -> {
            for (Shell shell : Display.getDefault().getShells())
                if (!shell.isDisposed() && shell.getText().startsWith("Agent Activity")) state[0] = "minimized " + shell.getMinimized();
        });
        assertEquals("minimized false", state[0], "restored by the new investigation");
    }

    /**
     * UI-06h (OPEN-104, Ayan 3 Dec 18:01): the Agent Activity window shows the plugin's own icon (16 and 32 px), not
     * Eclipse's, so it can be told apart from Eclipse in the title bar and when minimized.
     */
    @Test
    public void ui06hWindowHasOwnIcon() throws Exception {
        assertEquals("wait=0 ended=1", play(Run.load("spring-one-pause").withId("ui06h-icon"), "spring-one-pause icon"),
                "a run opens the window");
        String[] state = new String[1];
        UIThreadRunnable.syncExec(() -> {
            for (Shell shell : Display.getDefault().getShells()) {
                if (shell.isDisposed() || !shell.getText().startsWith("Agent Activity")) continue;
                Image[] ours = shell.getImages();
                Image[] eclipse = shell.getParent() instanceof Shell owner ? owner.getImages() : new Image[0];
                boolean borrowed = false;
                for (Image image : ours)
                    for (Image other : eclipse) borrowed |= image == other;
                StringBuilder sizes = new StringBuilder();
                for (Image image : ours) sizes.append(sizes.length() == 0 ? "" : ",").append(image.getBounds().width);
                state[0] = "sizes " + sizes + (borrowed ? " borrowed" : " own");
            }
        });
        assertEquals("sizes 16,32 own", state[0], "the window's icon is the plugin's 16 and 32 px icon");
    }

    /**
     * UI-06i (OPEN-100, Ayan 3 Dec 18:45: "when tab selected timeline shown but not followed"): in Tabs, on the Timeline
     * tab, the live window follows the Timeline as it grows, in Eclipse's own browser (in Chrome it followed, in Eclipse
     * it did not, 2 Dec). A long run is played into a narrow window (440 x 720, like Ayan's); two thirds through, the
     * Timeline's end must be in view. On failure the message carries the page's own log of its decisions.
     */
    @Test
    public void ui06iTimelineFollowsInTabs() throws Exception {
        Run run = Run.load("spring-four-pauses").withId("ui06i-follow");
        String token = token();
        int started = 0, recorded = 0, checkAt = run.events.size() * 2 / 3;
        String seen = null;
        for (int k = 0; k < run.events.size(); k++) {
            String event = run.events.get(k);
            String type = type(event);
            send(token, event);
            if (type.equals("stepStarted")) started++;
            if (type.equals("stepRecorded")) recorded++;
            boolean finished = type.equals("investigationFinished");
            String expected = "ok " + run.id + " " + started + " " + (finished ? 0 : started - recorded) + " "
                    + (finished ? run.outcome : "-");
            assertEquals(expected, until(expected, "ui06i after event " + k + " (" + type + ")"));
            if (k == 0) narrow();
            if (k == checkAt) seen = page(FOLLOW_JS);
        }
        assertNotNull(seen, "checked two thirds through");
        // At most 7 parts: the last one is the page's log, whose entries contain "|" themselves (3 Dec 19:19, the first
        // run failed here, on the test's own split, while the log showed the page following).
        String[] f = seen.split("\\|", 7);
        assertTrue(f.length == 7, "the page answered: " + seen);
        assertEquals("tl|true", f[0] + "|" + f[1], "Tabs on the Timeline tab, Follow ticked: " + seen);
        int y = Integer.parseInt(f[2]), bottom = Integer.parseInt(f[3]), height = Integer.parseInt(f[4]),
                pageHeight = Integer.parseInt(f[5]);
        assertTrue(pageHeight > height + 100, "the Timeline is longer than the window, so there is something to follow: " + seen);
        assertTrue(y > 0 && bottom >= 0 && bottom <= height + 2, "the Timeline's end is in view: " + seen);
    }

    /** Makes the Agent Activity window 440 x 720 (UI thread), like Ayan's narrow window beside the editor. */
    private static void narrow() {
        boolean[] done = new boolean[1];
        UIThreadRunnable.syncExec(() -> {
            for (Shell shell : Display.getDefault().getShells())
                if (!shell.isDisposed() && shell.getText().startsWith("Agent Activity")) {
                    shell.setSize(440, 720);
                    done[0] = true;
                }
        });
        assertTrue(done[0], "the Agent Activity window is open: " + windows());
    }

    // ---------------------------------------------------------------------------------------------------------------

    /** Plays one run into Eclipse and checks the page after every event and at the end. Returns what the page says. */
    private static String play(String name) throws Exception {
        return play(Run.load(name), name);
    }

    private static String play(Run run, String name) throws Exception {
        String token = token();
        int started = 0, recorded = 0;
        for (int k = 0; k < run.events.size(); k++) {
            String event = run.events.get(k);
            String type = type(event);
            // Since 1 Dec 2026 the answer also carries Eclipse's look, and since 2 Dec (OPEN-95) the plugin's build
            // stamp, for the HTML report.
            String answer = send(token, event);
            assertTrue(answer.matches("\\{\"status\":\"success\",\"ideLook\":\"(dark|light)\",\"ideBuild\":\"(unknown|[0-9a-f]{7}( \\+ changes)?)\"\\}"),
                    name + " event " + k + " (" + type + "): " + answer);
            if (type.equals("stepStarted")) started++;
            if (type.equals("stepRecorded")) recorded++;
            boolean finished = type.equals("investigationFinished");
            // Each started call is one step; a result ends one running step; the finish ends the rest.
            String expected = "ok " + run.id + " " + started + " " + (finished ? 0 : started - recorded) + " "
                    + (finished ? run.outcome : "-");
            String shown = until(expected, name + " after event " + k + " (" + type + ")");
            assertEquals(expected, shown);
        }
        // The end notice appears once the run has finished while the window was open; the call log lists the hops.
        long deadline = System.currentTimeMillis() + WAIT_MS;
        String[] notice = page(NOTICE_JS).split("\\|", -1);
        while (!notice[0].startsWith("Investigation") && System.currentTimeMillis() < deadline) {
            Thread.sleep(150);
            notice = page(NOTICE_JS).split("\\|", -1);
        }
        assertEquals("Investigation completed", notice[0], name + ": the end notice");
        assertEquals(notice[2], notice[1], name + ": every request and answer in the call log lists its hops");
        assertTrue(notice[3].contains("tools/call begin_debug_investigation"), name + ": first hop: " + notice[3]);
        assertEquals("OK", notice[4], name + ": the notice's button that closes only the notice says OK");
        page("endClose();return 'ok';");
        assertEquals("-", page(NOTICE_JS).split("\\|", -1)[0], name + ": the notice closes");
        String[] end = page(FINAL_JS).split("\\|", -1);
        assertTrue(end.length == 7, name + ": " + String.join("|", end));
        assertEquals(run.outcome, end[0], name + ": status at the top");
        assertEquals(String.valueOf(run.calls), end[1], name + ": one row per call in All tool calls");
        assertEquals(String.valueOf(run.calls), end[2], name + ": steps");
        assertEquals("true", end[3], name + ": the Conclusion card");
        assertTrue(Integer.parseInt(end[4]) >= run.calls, name + ": replay steps " + end[4]);
        assertEquals(run.outcome, end[5], name + ": after the replay, back at the finish");
        // OPEN-95: the line under the page names the plugin and MCP server builds.
        String builds = page("var b=document.getElementById('bst');return b?b.textContent:'-';");
        assertTrue(builds.startsWith("Agentic Debugger for Eclipse \u00b7 plugin build "), name + ": the builds line: " + builds);
        return end[6];
    }

    /** Polls the page until it shows the expected state; fails with the page's error or last state. */
    private static String until(String expected, String what) throws InterruptedException {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        String last = "";
        while (System.currentTimeMillis() < deadline) {
            last = page(CHECK_JS);
            if (last.startsWith("error")) fail(what + ": the page failed: " + last);
            if (last.equals(expected)) return last;
            // Skipped only where Agent Activity itself says it has no embedded browser (Linux without WebKitGTK):
            // its window title then reads "Agent Activity - Text only (no embedded browser: ...)".
            if (last.equals(NO_BROWSER) && windows().contains("no embedded browser"))
                Assumptions.abort("Agent Activity has no embedded browser on this system: nothing to draw");
            Thread.sleep(150);
        }
        fail(what + ": expected \"" + expected + "\", the page shows \"" + last + "\"; windows: " + windows());
        return last;
    }

    /** Runs a script in the Agent Activity page (window or view, wherever it is). */
    private static String page(String script) {
        return UIThreadRunnable.syncExec(() -> {
            for (Browser b : browsers()) {
                if (b.isDisposed()) continue;
                Object ready;
                try {
                    ready = b.evaluate("return typeof adUpdate;");
                } catch (RuntimeException notYet) {
                    continue;
                }
                if (!"function".equals(ready)) continue;
                Object result = b.evaluate(script);
                return String.valueOf(result);
            }
            return browsers().isEmpty() ? NO_BROWSER : "no Agent Activity page loaded";
        });
    }

    /**
     * Every browser in every window, also windows that are not active (Agent Activity opens without taking the
     * keyboard). SWTBot's finder looks only in the active window: with it UI-06 found no page and was skipped (30 Nov
     * 10:13, Ayan's first run). Call on the UI thread.
     */
    private static List<Browser> browsers() {
        List<Browser> found = new ArrayList<>();
        for (Shell shell : Display.getDefault().getShells()) collect(shell, found);
        return found;
    }

    private static void collect(Control control, List<Browser> found) {
        if (control.isDisposed()) return;
        if (control instanceof Browser b) found.add(b);
        if (control instanceof Shell shell) for (Shell child : shell.getShells()) collect(child, found);
        if (control instanceof Composite c) for (Control child : c.getChildren()) collect(child, found);
    }

    /** The titles of all windows, to say what was open when no page was found. */
    private static String windows() {
        return UIThreadRunnable.syncExec(() -> {
            List<String> titles = new ArrayList<>();
            for (Shell shell : Display.getDefault().getShells())
                if (!shell.isDisposed()) titles.add("\"" + shell.getText() + "\"" + (shell.isVisible() ? "" : " (hidden)"));
            return String.join(", ", titles);
        });
    }

    private static String token() throws Exception {
        Path file = Path.of(System.getProperty("user.home"), ".eclipse-agentdebug",
                PORT == 8765 ? "bridge.token" : "bridge-" + PORT + ".token");
        // Wait for the bridge itself, not only for its token file: a file left by an earlier run (target/home is kept
        // between runs) was read at once while the bridge was still starting (30 Nov: UI-06 "Connection refused").
        // The bridge claims its port first and writes this run's token right after, so once the port answers the
        // file is this run's.
        long deadline = System.currentTimeMillis() + 60_000;
        boolean up = false;
        while (!up && System.currentTimeMillis() < deadline) {
            try (Socket probe = new Socket()) {
                probe.connect(new InetSocketAddress("127.0.0.1", PORT), 1_000);
                up = true;
            } catch (IOException notYet) {
                Thread.sleep(250);
            }
        }
        assertTrue(up, "the bridge on port " + PORT + " within 60 s");
        while (!Files.isRegularFile(file) && System.currentTimeMillis() < deadline) Thread.sleep(250);
        assertTrue(Files.isRegularFile(file), "the bridge's token: " + file);
        Thread.sleep(200);   // the token is written just after the port is claimed
        return Files.readString(file, StandardCharsets.UTF_8).strip();
    }

    /** One bridge request, one line back, like the MCP server's bridge client. */
    private static String send(String token, String event) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", PORT), 5_000);
            socket.setSoTimeout(10_000);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out.println("AUTH " + token + " ACTIVITY_EVENT " + event);
            String reply = in.readLine();
            return reply == null ? "" : reply.strip();
        }
    }

    private static String type(String encoded) {
        String json = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"type\"\\s*:\\s*\"(\\w+)\"").matcher(json);
        assertTrue(m.find(), json);
        return m.group(1);
    }

    /** One recorded run: its events and what it must give (see the notes at the top of each file). */
    private record Run(List<String> events, int calls, String outcome, String id) {
        /** The same run under another investigation id (UI-06f plays runs the earlier tests played). */
        Run withId(String newId) {
            List<String> renamed = new ArrayList<>();
            for (String event : events) {
                String json = new String(Base64.getUrlDecoder().decode(event), StandardCharsets.UTF_8)
                        .replace("\"" + id + "\"", "\"" + newId + "\"");
                renamed.add(Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
            }
            return new Run(renamed, calls, outcome, newId);
        }

        static Run load(String name) throws IOException {
            List<String> events = new ArrayList<>();
            int calls = -1;
            String outcome = null, id = null;
            try (InputStream in = AgentActivityUiTest.class.getResourceAsStream("/activity-runs/" + name + ".txt")) {
                assertNotNull(in, "activity-runs/" + name + ".txt");
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                    line = line.strip();
                    if (line.startsWith("#expect ")) {
                        Matcher m = Pattern.compile("calls=(\\d+) pauses=\\d+ outcome=(\\S+) id=(\\S+)").matcher(line);
                        assertTrue(m.find(), line);
                        calls = Integer.parseInt(m.group(1));
                        outcome = m.group(2);
                        id = m.group(3);
                    } else if (!line.isEmpty() && !line.startsWith("#")) {
                        events.add(line);
                    }
                }
            }
            return new Run(events, calls, outcome, id);
        }
    }
}
