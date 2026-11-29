package com.liskovsoft.smartyoutubetv2.common.app.models.errors;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

import androidx.annotation.Nullable;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

public class CategoryEmptyError implements ErrorFragmentData {
    private final Context mContext;
    private final Throwable mError;
    // MOD: decided once at construction so the Retry action stays stable
    // even after the user restores the connection
    private final boolean mIsNetworkProblem;

    public CategoryEmptyError(Context context, @Nullable Throwable error) {
        mContext = context;
        mError = error;
        mIsNetworkProblem = isNetworkProblem(context, error);
    }

    // MOD: treat as a network problem if the exception says so, or if no exception
    // reaches us at all (section services swallow the error and complete empty)
    // while the device is offline
    private static boolean isNetworkProblem(Context context, @Nullable Throwable error) {
        if (error != null && Utils.isNetworkError(error)) {
            return true;
        }

        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return false;
            }
            NetworkInfo info = cm.getActiveNetworkInfo();
            return info == null || !info.isConnectedOrConnecting();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onAction() {
        // MOD: retry for network errors instead of offering sign in
        if (mIsNetworkProblem) {
            BrowsePresenter.instance(mContext).refresh(false);
            return;
        }

        YTSignInPresenter.instance(mContext).start();
    }

    @Override
    public String getMessage() {
        // MOD: friendly message for network errors instead of the raw stack trace
        if (mIsNetworkProblem) {
            return mContext.getString(R.string.msg_network_error);
        }

        String result = mContext.getString(R.string.msg_cant_load_content);
        if (mError != null && !Helpers.containsAny(mError.getMessage(), "fromNullable result is null")) {
            String className = mError.getClass().getSimpleName();
            result = String.format("%s: %s", className, Utils.getStackTraceAsString(mError));
            //result = mError.getMessage();
        }
        return result;
    }

    @Override
    public String getActionText() {
        if (mIsNetworkProblem) {
            return mContext.getString(R.string.action_retry);
        }

        return mError != null && Helpers.startsWith(mError.getMessage(), "AuthError") ? mContext.getString(R.string.action_signin) : null;
    }

    @Override
    public int getIconRes() {
        // MOD: alert artwork for network errors; other empty states keep the sad cloud
        return mIsNetworkProblem ? R.drawable.ic_error_alert : 0;
    }
}
