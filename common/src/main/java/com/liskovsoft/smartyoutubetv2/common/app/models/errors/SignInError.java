package com.liskovsoft.smartyoutubetv2.common.app.models.errors;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;

public class SignInError implements ErrorFragmentData {
    private final Context mContext;

    public SignInError(Context context) {
        mContext = context;
    }

    // MOD: Guest and Kids profiles can't sign in to Google accounts.
    private boolean isRestricted() {
        AccountsData data = AccountsData.instance(mContext);

        return data.isGuestProfile() || data.isKidsProfile();
    }

    @Override
    public void onAction() {
        if (isRestricted()) {
            return;
        }

        YTSignInPresenter.instance(mContext).start();
    }

    @Override
    public String getMessage() {
        return mContext.getString(R.string.library_signin_to_show_more);
    }

    @Override
    public String getActionText() {
        // MOD: hide the Sign in button itself for Guest/Kids
        if (isRestricted()) {
            return null;
        }

        return mContext.getString(R.string.action_signin);
    }

    @Override
    public int getIconRes() {
        // MOD: person artwork instead of the sad cloud shared with errors
        return R.drawable.ic_error_person;
    }
}
