package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;

/**
 * PIN pad dialog for TV.
 * Digits can be entered with the number keys on the remote
 * or by navigating the on-screen pad with the D-pad.
 * The code is checked automatically once all digits are entered.
 */
public class PinEditDialog {
    public interface OnChange {
        boolean onChange(String newValue);
    }

    private static final int PIN_LENGTH = 4;
    private static final char DOT_FILLED = '●';
    private static final char DOT_EMPTY = '○';
    // package-private: used by PinEditDialogTest
    static final int[] DOT_IDS = {
            R.id.pin_dot_0, R.id.pin_dot_1, R.id.pin_dot_2, R.id.pin_dot_3
    };

    public static AlertDialog showPin(Context context, String dialogTitle, OnChange onChange) {
        return showPin(context, dialogTitle, onChange, null);
    }

    public static AlertDialog showPin(Context context, String dialogTitle, OnChange onChange, Runnable onDismiss) {
        return showPin(context, dialogTitle, onChange, onDismiss, null);
    }

    /**
     * @param onForgot when not null, a "Forgot PIN?" button is shown below the pad.
     */
    public static AlertDialog showPin(Context context, String dialogTitle, OnChange onChange, Runnable onDismiss, Runnable onForgot) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.PinDialog);
        LayoutInflater inflater = LayoutInflater.from(context);
        View contentView = inflater.inflate(R.layout.pin_edit_dialog, null);

        View display = contentView.findViewById(R.id.pin_display);
        final StringBuilder pin = new StringBuilder();

        // No OK/Cancel buttons: the code is checked automatically, back key cancels
        AlertDialog configDialog = builder
                .setTitle(dialogTitle)
                .setView(contentView)
                .create();

        if (onDismiss != null) {
            configDialog.setOnDismissListener(dialog -> onDismiss.run());
        }

        configDialog.setOnKeyListener((dialog, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0) {
                return false;
            }

            int digit = getDigit(keyCode);
            if (digit >= 0) {
                appendDigit(pin, display, onChange, configDialog, context, digit);
                return true;
            }

            if (keyCode == KeyEvent.KEYCODE_DEL) {
                deleteDigit(pin, display);
                return true;
            }

            return false;
        });

        setupKey(contentView, R.id.pin_key_0, pin, display, onChange, configDialog, context, 0);
        setupKey(contentView, R.id.pin_key_1, pin, display, onChange, configDialog, context, 1);
        setupKey(contentView, R.id.pin_key_2, pin, display, onChange, configDialog, context, 2);
        setupKey(contentView, R.id.pin_key_3, pin, display, onChange, configDialog, context, 3);
        setupKey(contentView, R.id.pin_key_4, pin, display, onChange, configDialog, context, 4);
        setupKey(contentView, R.id.pin_key_5, pin, display, onChange, configDialog, context, 5);
        setupKey(contentView, R.id.pin_key_6, pin, display, onChange, configDialog, context, 6);
        setupKey(contentView, R.id.pin_key_7, pin, display, onChange, configDialog, context, 7);
        setupKey(contentView, R.id.pin_key_8, pin, display, onChange, configDialog, context, 8);
        setupKey(contentView, R.id.pin_key_9, pin, display, onChange, configDialog, context, 9);

        Button backKey = contentView.findViewById(R.id.pin_key_back);
        backKey.setOnClickListener(v -> deleteDigit(pin, display));

        Button forgotButton = contentView.findViewById(R.id.pin_forgot_button);

        if (onForgot != null && forgotButton != null) {
            forgotButton.setVisibility(View.VISIBLE);
            forgotButton.setOnClickListener(v ->
                    new AlertDialog.Builder(context, R.style.PinDialog)
                            .setTitle(R.string.pin_forgot)
                            .setMessage(R.string.pin_forgot_message)
                            .setPositiveButton(R.string.pin_forgot_confirm, (dialog, which) -> {
                                configDialog.dismiss();
                                onForgot.run();
                            })
                            .setNegativeButton(R.string.pin_forgot_cancel, null)
                            .show());
        }

        updateDots(display, pin.length());

        try {
            configDialog.show();
        } catch (RuntimeException e) {
            // BadTokenException: Unable to add window -- token null is not for an application
            e.printStackTrace();
            MessageHelpers.showMessage(context, e.getMessage());
            return null;
        }

        Button firstKey = contentView.findViewById(R.id.pin_key_1);
        firstKey.post(firstKey::requestFocus);

        return configDialog;
    }

    /**
     * Shows the PIN entry with confirmation (enter + confirm).
     * The {@link OnChange} callback is invoked only when both codes match.
     */
    public static void showPinWithConfirm(Context context, String dialogTitle, String confirmTitle, OnChange onChange) {
        // MOD: hold both dialogs so a mismatch can close the stale ones before
        // restarting the flow (they used to stack up under the new dialog).
        final AlertDialog[] entry = new AlertDialog[1];
        final AlertDialog[] confirm = new AlertDialog[1];

        entry[0] = showPin(context, dialogTitle, firstPin -> {
            confirm[0] = showPin(context, confirmTitle, secondPin -> {
                if (!firstPin.equals(secondPin)) {
                    MessageHelpers.showMessage(context, R.string.pin_mismatch);
                    if (confirm[0] != null) {
                        confirm[0].dismiss();
                    }
                    if (entry[0] != null) {
                        entry[0].dismiss();
                    }
                    showPinWithConfirm(context, dialogTitle, confirmTitle, onChange);
                    return false;
                }

                return onChange.onChange(firstPin);
            });

            return true;
        });
    }

    private static void setupKey(View contentView, int keyId, StringBuilder pin, View display,
                                 OnChange onChange, AlertDialog configDialog, Context context, int digit) {
        Button key = contentView.findViewById(keyId);
        key.setOnClickListener(v -> appendDigit(pin, display, onChange, configDialog, context, digit));
    }

    private static void appendDigit(StringBuilder pin, View display, OnChange onChange,
                                    AlertDialog configDialog, Context context, int digit) {
        if (pin.length() >= PIN_LENGTH) {
            return;
        }

        pin.append(digit);
        updateDots(display, pin.length());

        if (pin.length() == PIN_LENGTH) {
            boolean success = onChange.onChange(pin.toString());

            if (success) {
                configDialog.dismiss();
                return;
            }

            // Wrong code: clear and let the user retry
            MessageHelpers.showMessage(context, R.string.pin_incorrect);
            pin.setLength(0);
            updateDots(display, 0);
        }
    }

    private static void deleteDigit(StringBuilder pin, View display) {
        if (pin.length() == 0) {
            return;
        }

        pin.setLength(pin.length() - 1);
        updateDots(display, pin.length());
    }

    private static void updateDots(View display, int length) {
        for (int i = 0; i < DOT_IDS.length; i++) {
            TextView dot = (TextView) display.findViewById(DOT_IDS[i]);
            if (dot != null) {
                dot.setText(String.valueOf(i < length ? DOT_FILLED : DOT_EMPTY));
            }
        }
    }

    /** Maps 0-9 and NUMPAD_0-9 keycodes to a digit, -1 if the key is not a digit. */
    private static int getDigit(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return keyCode - KeyEvent.KEYCODE_0;
        }

        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }

        return -1;
    }
}
