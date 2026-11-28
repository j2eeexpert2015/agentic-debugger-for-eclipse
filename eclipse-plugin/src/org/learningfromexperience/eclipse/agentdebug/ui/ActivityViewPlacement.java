package org.learningfromexperience.eclipse.agentdebug.ui;

import org.eclipse.e4.ui.model.application.ui.advanced.MPerspective;
import org.eclipse.e4.ui.model.application.ui.advanced.MPlaceholder;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.model.application.ui.basic.MWindow;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.core.runtime.Platform;
import org.eclipse.ui.IViewPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

/**
 * Helpers for the Eclipse 4 workbench model. <b>Since 29 Nov (Ayan, 01:02) the plugin does not move any view:</b> the
 * docked Agent Activity view is no longer put into a tab group of its own (it opens wherever Eclipse or the user put
 * it), and terminal views are no longer placed either.
 *
 * <p><b>Floating views.</b> Until 25 Nov the view was detached into a floating view window per perspective (tag
 * {@link #AUTO_FLOATED}); with the own window on, such a leftover is closed ({@link #hideAutoFloated}). A view the user
 * made floating by hand is left where it is.
 *
 * @author Ayan Dutta
 */
final class ActivityViewPlacement {

    /** Tag on a view this plugin made floating (until 25 Nov; kept in the workbench model across restarts). */
    static final String AUTO_FLOATED = "agentdebug.activity.autoFloated";

    private ActivityViewPlacement() {
    }

    /**
     * Closes the Agent Activity view in the page's perspective when this plugin made it floating earlier (tag
     * {@link #AUTO_FLOATED}), so only the own window shows Agent Activity. Never throws.
     */
    static void hideAutoFloated(IWorkbenchWindow window, IWorkbenchPage page) {
        try {
            MWindow model = modelWindow(window);
            EModelService models = modelService(window, model);
            if (model == null || models == null) return;
            MPerspective perspective = models.getActivePerspective(model);
            if (perspective == null) return;
            for (MPlaceholder view : models.findElements(perspective, AgentActivityView.ID, MPlaceholder.class, null)) {
                if (!view.getTags().contains(AUTO_FLOATED)) continue;
                Object parent = view.getParent();
                if (!(parent instanceof MPartStack stack)) continue;
                Object holder = stack.getParent();
                if (!(holder instanceof MWindow)) continue;
                view.getTags().remove(AUTO_FLOATED);
                IViewPart part = page.findView(AgentActivityView.ID);
                if (part != null) page.hideView(part);
                Platform.getLog(ActivityViewPlacement.class).info("[Agentic Debugger] Closed the earlier floating Agent"
                        + " Activity view in perspective " + perspective.getElementId() + "; it now has its own window");
            }
        } catch (Exception | LinkageError unexpected) {
            Platform.getLog(ActivityViewPlacement.class).warn("[Agentic Debugger] Could not close the earlier floating"
                    + " Agent Activity view: " + unexpected);
        }
    }

    /** The window in the Eclipse 4 model: as a service, otherwise from the window itself. */
    static MWindow modelWindow(IWorkbenchWindow window) {
        MWindow model = null;
        try {
            model = window.getService(MWindow.class);
        } catch (RuntimeException ignored) {
            // try the next way
        }
        if (model != null) return model;
        try {
            Object found = window.getClass().getMethod("getModel").invoke(window);
            return found instanceof MWindow m ? m : null;
        } catch (ReflectiveOperationException | RuntimeException none) {
            return null;
        }
    }

    /** The model service: from the window, the workbench, or the model window's own context. */
    static EModelService modelService(IWorkbenchWindow window, MWindow model) {
        try {
            EModelService service = window.getService(EModelService.class);
            if (service != null) return service;
        } catch (RuntimeException ignored) {
            // try the next way
        }
        try {
            EModelService service = PlatformUI.getWorkbench().getService(EModelService.class);
            if (service != null) return service;
        } catch (RuntimeException ignored) {
            // try the next way
        }
        return model == null || model.getContext() == null ? null : model.getContext().get(EModelService.class);
    }
}
