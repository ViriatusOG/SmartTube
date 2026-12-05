package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.liskovsoft.smartyoutubetv2.common.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class PinEditDialogTest {
    private Activity mActivity;

    @Before
    public void setUp() {
        mActivity = Robolectric.buildActivity(Activity.class).setup().get();
    }

    @Test
    public void remoteNumberKeysEnterPinAndAutoSubmit() {
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            result[0] = pin;
            return true;
        });

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertTrue(dialog.isShowing());

        pressDigit(dialog, KeyEvent.KEYCODE_1);
        pressDigit(dialog, KeyEvent.KEYCODE_2);
        pressDigit(dialog, KeyEvent.KEYCODE_3);

        // Not full yet
        assertNull(result[0]);
        assertTrue(dialog.isShowing());

        pressDigit(dialog, KeyEvent.KEYCODE_4);

        assertEquals("1234", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void numpadKeysEnterPin() {
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            result[0] = pin;
            return true;
        });

        Dialog dialog = ShadowDialog.getLatestDialog();
        pressDigit(dialog, KeyEvent.KEYCODE_NUMPAD_7);
        pressDigit(dialog, KeyEvent.KEYCODE_NUMPAD_7);
        pressDigit(dialog, KeyEvent.KEYCODE_NUMPAD_8);
        pressDigit(dialog, KeyEvent.KEYCODE_NUMPAD_8);

        assertEquals("7788", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void wrongPinClearsAndAllowsRetry() {
        AtomicInteger attempts = new AtomicInteger();
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            attempts.incrementAndGet();
            if ("0000".equals(pin)) {
                result[0] = pin;
                return true;
            }
            return false;
        });

        Dialog dialog = ShadowDialog.getLatestDialog();

        pressDigit(dialog, KeyEvent.KEYCODE_5);
        pressDigit(dialog, KeyEvent.KEYCODE_5);
        pressDigit(dialog, KeyEvent.KEYCODE_5);
        pressDigit(dialog, KeyEvent.KEYCODE_5);

        // Wrong pin: dialog stays open, dots cleared
        assertEquals(1, attempts.get());
        assertTrue(dialog.isShowing());
        assertEquals("○ ○ ○ ○", dotsText(dialog));

        pressDigit(dialog, KeyEvent.KEYCODE_0);
        pressDigit(dialog, KeyEvent.KEYCODE_0);
        pressDigit(dialog, KeyEvent.KEYCODE_0);
        pressDigit(dialog, KeyEvent.KEYCODE_0);

        assertEquals(2, attempts.get());
        assertEquals("0000", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void backspaceKeyDeletesLastDigit() {
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            result[0] = pin;
            return true;
        });

        Dialog dialog = ShadowDialog.getLatestDialog();

        pressDigit(dialog, KeyEvent.KEYCODE_1);
        pressDigit(dialog, KeyEvent.KEYCODE_2);

        pressKey(dialog, KeyEvent.KEYCODE_DEL);
        assertEquals("● ○ ○ ○", dotsText(dialog));

        pressDigit(dialog, KeyEvent.KEYCODE_3);
        pressDigit(dialog, KeyEvent.KEYCODE_4);
        pressDigit(dialog, KeyEvent.KEYCODE_5);

        assertEquals("1345", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void padButtonClicksEnterPin() {
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            result[0] = pin;
            return true;
        });

        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();

        clickKey(dialog, R.id.pin_key_9);
        clickKey(dialog, R.id.pin_key_8);
        clickKey(dialog, R.id.pin_key_7);
        clickKey(dialog, R.id.pin_key_6);

        assertEquals("9876", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void padBackspaceButtonDeletesLastDigit() {
        String[] result = new String[1];
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> {
            result[0] = pin;
            return true;
        });

        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();

        clickKey(dialog, R.id.pin_key_1);
        clickKey(dialog, R.id.pin_key_2);
        clickKey(dialog, R.id.pin_key_back);

        assertEquals("● ○ ○ ○", dotsText(dialog));

        clickKey(dialog, R.id.pin_key_3);
        clickKey(dialog, R.id.pin_key_4);
        clickKey(dialog, R.id.pin_key_5);

        assertEquals("1345", result[0]);
        assertFalse(dialog.isShowing());
    }

    @Test
    public void confirmFlowRequiresMatchingPins() {
        AtomicInteger saveCalls = new AtomicInteger();
        String[] result = new String[1];
        PinEditDialog.showPinWithConfirm(mActivity, "Enter account PIN", "Confirm account PIN", pin -> {
            saveCalls.incrementAndGet();
            result[0] = pin;
            return true;
        });

        // First entry
        Dialog first = ShadowDialog.getLatestDialog();
        pressDigit(first, KeyEvent.KEYCODE_1);
        pressDigit(first, KeyEvent.KEYCODE_2);
        pressDigit(first, KeyEvent.KEYCODE_3);
        pressDigit(first, KeyEvent.KEYCODE_4);

        // Confirm dialog is shown, first one closed
        assertFalse(first.isShowing());
        Dialog confirm = ShadowDialog.getLatestDialog();
        assertNotNull(confirm);
        assertTrue(confirm.isShowing());
        assertNotEquals(first, confirm);

        // Mismatched confirmation: stale dialogs close, nothing saved
        pressDigit(confirm, KeyEvent.KEYCODE_1);
        pressDigit(confirm, KeyEvent.KEYCODE_2);
        pressDigit(confirm, KeyEvent.KEYCODE_3);
        pressDigit(confirm, KeyEvent.KEYCODE_5);

        assertEquals(0, saveCalls.get());
        assertFalse(confirm.isShowing());

        // After a mismatch the entry flow restarts
        Dialog restartedEntry = ShadowDialog.getLatestDialog();
        assertNotEquals(confirm, restartedEntry);
        assertTrue(restartedEntry.isShowing());

        pressDigit(restartedEntry, KeyEvent.KEYCODE_4);
        pressDigit(restartedEntry, KeyEvent.KEYCODE_4);
        pressDigit(restartedEntry, KeyEvent.KEYCODE_4);
        pressDigit(restartedEntry, KeyEvent.KEYCODE_4);

        Dialog restartedConfirm = ShadowDialog.getLatestDialog();
        assertNotEquals(restartedEntry, restartedConfirm);
        assertTrue(restartedConfirm.isShowing());

        pressDigit(restartedConfirm, KeyEvent.KEYCODE_4);
        pressDigit(restartedConfirm, KeyEvent.KEYCODE_4);
        pressDigit(restartedConfirm, KeyEvent.KEYCODE_4);
        pressDigit(restartedConfirm, KeyEvent.KEYCODE_4);

        assertEquals(1, saveCalls.get());
        assertEquals("4444", result[0]);
        assertFalse(restartedConfirm.isShowing());
    }

    @Test
    public void dismissCallbackInvokedOnCancel() {
        AtomicInteger dismissCalls = new AtomicInteger();
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> true,
                () -> dismissCalls.incrementAndGet());

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertTrue(dialog.isShowing());

        dialog.dismiss();
        // Dialog posts the dismiss callback to the main looper
        ShadowLooper.idleMainLooper();

        assertEquals(1, dismissCalls.get());
    }

    @Test
    public void forgotPinButtonHiddenWithoutCallback() {
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> true);

        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        View forgot = dialog.findViewById(R.id.pin_forgot_button);
        assertNotNull(forgot);
        assertEquals(View.GONE, forgot.getVisibility());
    }

    @Test
    public void forgotPinConfirmationRemovesPin() {
        AtomicInteger removed = new AtomicInteger();
        PinEditDialog.showPin(mActivity, "Enter account PIN", pin -> true, null, removed::incrementAndGet);

        AlertDialog dialog = (AlertDialog) ShadowDialog.getLatestDialog();
        View forgot = dialog.findViewById(R.id.pin_forgot_button);
        assertEquals(View.VISIBLE, forgot.getVisibility());

        forgot.performClick();
        ShadowLooper.idleMainLooper();

        // Confirmation dialog on top of the PIN pad
        AlertDialog confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        assertNotEquals(dialog, confirm);

        confirm.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("Keep PIN must not remove it", 0, removed.get());
        assertTrue("Pad stays open after keeping the PIN", dialog.isShowing());

        forgot.performClick();
        ShadowLooper.idleMainLooper();
        confirm = (AlertDialog) ShadowDialog.getLatestDialog();
        confirm.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();

        assertEquals(1, removed.get());
        assertFalse("Pad closes once the PIN is removed", dialog.isShowing());
    }

    private static void pressDigit(Dialog dialog, int keyCode) {
        pressKey(dialog, keyCode);
    }

    private static void pressKey(Dialog dialog, int keyCode) {
        // Dispatch through the decor view so the dialog window key listener gets a chance to handle it
        View decorView = dialog.getWindow().getDecorView();
        decorView.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
        decorView.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
    }

    private static void clickKey(AlertDialog dialog, int keyId) {
        View key = dialog.findViewById(keyId);
        assertNotNull(key);
        key.performClick();
    }

    private static String dotsText(Dialog dialog) {
        View display = ((AlertDialog) dialog).findViewById(R.id.pin_display);
        assertNotNull(display);

        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < PinEditDialog.DOT_IDS.length; i++) {
            TextView dot = ((AlertDialog) dialog).findViewById(PinEditDialog.DOT_IDS[i]);
            assertNotNull(dot);
            if (i > 0) {
                dots.append(' ');
            }
            dots.append(dot.getText());
        }
        return dots.toString();
    }
}
