package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AccountPickerPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class BrowseActivity extends LeanbackActivity {
    private static final String TAG = BrowseActivity.class.getSimpleName();
    private static final long BACK_TIMEOUT_MS = 2_000;
    private long mLastBackTime;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.fragment_main);
        } catch (NoClassDefFoundError e) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.getMessage());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        // MOD: a "Who's watching?" screen that is still waiting for a choice
        // must stay above the app; the system likes to raise Browse instead
        // when a stacked window (sign-in) closes.
        com.liskovsoft.smartyoutubetv2.tv.ui.accounts.AccountPickerActivity.raiseIfNeeded(this);
    }

    @Override
    public void onBackPressed() {
        // MOD: double Back inside an account doesn't quit - it asks to change
        // account (Kids/Guest: their exit dialog). Quitting happens on the
        // "Who's watching?" screen. Single presses navigate as before.
        long now = System.currentTimeMillis();
        boolean quickDouble = now - mLastBackTime < BACK_TIMEOUT_MS;
        mLastBackTime = now;

        if (quickDouble) {
            mLastBackTime = 0;
            AccountPickerPresenter.instance(this).confirmLeave(this);
            return;
        }

        super.onBackPressed();
    }

    @Override
    protected void initTheme() {
        int browseThemeResId = MainUIData.instance(this).getColorScheme().browseThemeResId;
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId);
        }
    }
}
