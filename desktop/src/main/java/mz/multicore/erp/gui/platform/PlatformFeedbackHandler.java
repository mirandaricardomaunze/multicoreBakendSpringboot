package mz.multicore.erp.gui.platform;

import mz.multicore.erp.gui.components.FeedbackType;

/**
 * Visual feedback contract for the platform console's sub-views.
 */
public interface PlatformFeedbackHandler {
    void showError(String area, Throwable error, Runnable retry);
    void showNotice(FeedbackType type, String title, String message);
    void showSuccess(String message);
}
