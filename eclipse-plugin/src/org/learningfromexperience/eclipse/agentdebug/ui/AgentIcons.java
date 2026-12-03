package org.learningfromexperience.eclipse.agentdebug.ui;

import org.eclipse.jface.resource.ResourceLocator;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.widgets.Display;

/**
 * OPEN-104 (Ayan 3 Dec 18:01, mockup {@code icons-mockup.html}): the plugin's own icon, the Runtime Trace mark
 * ({@code docs/design/branding.md}), for the title bar of the Agent Activity window. Before, the window borrowed
 * Eclipse's icon and could not be told apart from Eclipse when minimized.
 * <p>The 16 and 32 px images are made once per display, on first use, and freed when the display goes. The {@code @2x}
 * files next to them are picked by Eclipse on high-resolution screens. Never throws: when an image cannot be loaded the
 * answer is null and the caller keeps Eclipse's icon.
 *
 * @author Ayan Dutta
 */
final class AgentIcons {

    static final String PLUGIN_ID = "org.learningfromexperience.eclipse.agentdebug";
    /** The same files are named in plugin.xml (view, project menu) and about.ini (Help > About). */
    static final String ICON_16 = "icons/agentic-debugger-16.png";
    static final String ICON_32 = "icons/agentic-debugger-32.png";

    private static Image[] window;

    private AgentIcons() {
    }

    /** The window icon in two sizes (UI thread), or null when it cannot be loaded. */
    static Image[] window(Display display) {
        if (window != null && !window[0].isDisposed() && !window[1].isDisposed()) return window;
        try {
            Image small = image(ICON_16);
            Image large = image(ICON_32);
            if (small == null || large == null) {
                dispose(small);
                dispose(large);
                return null;
            }
            Image[] made = {small, large};
            window = made;
            display.disposeExec(() -> {
                for (Image image : made) dispose(image);
            });
            return made;
        } catch (RuntimeException error) {
            return null;
        }
    }

    private static Image image(String path) {
        return ResourceLocator.imageDescriptorFromBundle(PLUGIN_ID, path)
                .map(descriptor -> descriptor.createImage(false))
                .orElse(null);
    }

    private static void dispose(Image image) {
        if (image != null && !image.isDisposed()) image.dispose();
    }
}
