package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import com.liskovsoft.smartyoutubetv2.common.R;

/**
 * MOD: simple two-button confirmation in the same leanback style as the PIN pad.
 */
public class ConfirmDialog {
    public static void show(Context context, CharSequence title, CharSequence message,
                            CharSequence positive, CharSequence negative, Runnable onPositive) {
        new AlertDialog.Builder(context, R.style.PinDialog)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positive, (dialog, which) -> onPositive.run())
                .setNegativeButton(negative, null)
                .show();
    }
}
