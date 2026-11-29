package com.liskovsoft.smartyoutubetv2.common.app.models.errors;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;

public class PasswordError implements ErrorFragmentData {
    private final Context mContext;

    public PasswordError(Context context) {
        mContext = context;
    }

    @Override
    public void onAction() {
        AccountSettingsPresenter.instance(mContext).showCheckPasswordDialog();
    }

    @Override
    public String getMessage() {
        // MOD: explain the state instead of showing a title-less box
        return mContext.getString(R.string.msg_pin_protected);
    }

    @Override
    public String getActionText() {
        return mContext.getString(R.string.enter_account_password);
    }

    @Override
    public int getIconRes() {
        // MOD: lock artwork instead of reusing the sad cloud
        return R.drawable.ic_error_lock;
    }
}
