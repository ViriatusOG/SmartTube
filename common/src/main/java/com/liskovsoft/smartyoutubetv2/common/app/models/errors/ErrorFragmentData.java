package com.liskovsoft.smartyoutubetv2.common.app.models.errors;

public interface ErrorFragmentData {
    void onAction();
    String getMessage();
    String getActionText();

    /**
     * MOD: distinct icon per error state. Return 0 to keep the default artwork.
     */
    default int getIconRes() {
        return 0;
    }
}
