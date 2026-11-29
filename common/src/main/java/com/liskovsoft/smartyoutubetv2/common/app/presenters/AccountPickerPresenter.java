package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.ConfirmDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.PinEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.ArrayList;
import java.util.List;

/**
 * MOD: "Who's watching?" launch screen.
 * <p/>
 * Shown on every app launch before the main UI opens. Lists the signed-in Google
 * accounts plus the virtual Guest (anonymous, nothing saved) and Kids profiles.
 * Each profile may carry a PIN; the global Settings PIN (GeneralData) is managed
 * here as well and keeps guarding Settings for every user.
 */
public class AccountPickerPresenter extends BasePresenter<Void> {
    public static final int KIND_ACCOUNT = 0;
    public static final int KIND_GUEST = 1;
    public static final int KIND_KIDS = 2;
    public static final int KIND_ADD = 3;
    public static final int KIND_SETTINGS = 4;

    // MOD: opened from inside a running profile (avatar -> leave) instead of at launch;
    // Back then returns to the app instead of quitting it.
    public static final String EXTRA_SWITCH = "account_picker_switch";

    private static final String PICKER_ACTIVITY =
            "com.liskovsoft.smartyoutubetv2.tv.ui.accounts.AccountPickerActivity";
    @SuppressLint("StaticFieldLeak")
    private static AccountPickerPresenter sInstance;
    // Per-process latch: the picker must show on every launch of the app.
    private static boolean sPicked;
    @SuppressLint("StaticFieldLeak")
    private static Runnable sContinuation;

    public interface ItemsCallback {
        void onItems(List<PickerItem> items);
    }

    public static class PickerItem {
        public int kind;
        public Account account;
        public CharSequence label;
        public String profileId;   // Google account name, PROFILE_GUEST or PROFILE_KIDS
        public String avatarUrl;
        public boolean hasPin;
    }

    private final SignInService mSignInService;

    private AccountPickerPresenter(Context context) {
        super(context);
        mSignInService = YouTubeServiceManager.instance().getSignInService();
    }

    public static AccountPickerPresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new AccountPickerPresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    /** Called on cold start so the picker shows again on every launch. */
    /** True once the user resolved the picker for the current app launch. */
    public static boolean isPicked() {
        return sPicked;
    }

    public static void resetLatch() {
        sPicked = false;
        sContinuation = null;
    }

    /**
     * Runs the continuation (opening the main UI) either immediately or after the
     * user picked an account on the "Who's watching?" screen.
     */
    public void guard(Runnable continuation) {
        if (sPicked) {
            continuation.run();
            return;
        }

        sContinuation = continuation;

        try {
            Intent intent = new Intent(getContext(), Class.forName(PICKER_ACTIVITY));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
        } catch (ClassNotFoundException e) {
            // Shouldn't happen: the activity ships with the app.
            sContinuation = null;
            continuation.run();
        }
    }

    public void loadItems(ItemsCallback callback) {
        List<PickerItem> items = new ArrayList<>();
        AccountsData data = AccountsData.instance(getContext());

        List<Account> accounts = mSignInService.getAccounts();

        if (accounts != null) {
            for (Account account : accounts) {
                PickerItem item = new PickerItem();
                item.kind = KIND_ACCOUNT;
                item.account = account;
                item.label = account.getName();
                item.profileId = account.getName();
                item.avatarUrl = account.getAvatarImageUrl();
                item.hasPin = data.getPassword(account.getName()) != null;
                items.add(item);
            }
        }

        // MOD: fixed card order after the accounts: Kids, Guest, Add account, Settings.
        PickerItem kids = new PickerItem();
        kids.kind = KIND_KIDS;
        kids.label = getContext().getString(R.string.account_kids);
        kids.profileId = AccountsData.PROFILE_KIDS;
        kids.hasPin = data.getPassword(AccountsData.PROFILE_KIDS) != null;
        items.add(kids);

        PickerItem guest = new PickerItem();
        guest.kind = KIND_GUEST;
        guest.label = getContext().getString(R.string.account_guest);
        guest.profileId = AccountsData.PROFILE_GUEST;
        items.add(guest);

        PickerItem add = new PickerItem();
        add.kind = KIND_ADD;
        add.label = getContext().getString(R.string.account_add);
        items.add(add);

        // MOD: gear card to the right of Add account; opens the same
        // "Manage accounts" sheet as Menu (per-profile PINs + global Settings PIN).
        PickerItem settings = new PickerItem();
        settings.kind = KIND_SETTINGS;
        settings.label = getContext().getString(R.string.account_settings);
        items.add(settings);

        callback.onItems(items);
    }

    /**
     * Ask for the profile PIN (when set), then pick it and continue to the app.
     *
     * @param uiContext activity context used for the PIN dialogs
     */
    public void unlockAndPick(Context uiContext, PickerItem item, Runnable onPicked) {
        AccountsData data = AccountsData.instance(uiContext);
        String pin = data.getPassword(item.profileId);

        if (pin == null) {
            pickInt(item);
            onPicked.run();
            return;
        }

        PinEditDialog.showPin(
                uiContext,
                uiContext.getString(R.string.enter_account_pin_for, item.label),
                newValue -> {
                    if (Utils.passwordMatch(pin, newValue)) {
                        pickInt(item);
                        onPicked.run();
                        return true;
                    }

                    return false;
                },
                null,
                () -> {
                    // Same trust boundary as the existing forgot-PIN recovery.
                    data.setPassword(item.profileId, null);
                    pickInt(item);
                    onPicked.run();
                    MessageHelpers.showMessage(uiContext, R.string.pin_removed);
                });
    }

    private void pickInt(PickerItem item) {
        Context context = getContext();
        AccountsData data = AccountsData.instance(context);

        switch (item.kind) {
            case KIND_ACCOUNT:
                data.skipNextAcceptedReset(item.account.getName());
                AccountSelectionPresenter.instance(context).selectAccount(item.account);
                data.setSelectedProfile(item.account.getName());
                // Just authenticated in the picker: don't let Browse ask again.
                data.setPasswordAccepted(true);
                break;
            case KIND_KIDS:
                // Anonymous browsing; the Kids restriction itself builds on this flag.
                data.skipNextAcceptedReset(null);
                AccountSelectionPresenter.instance(context).selectAccount(null);
                data.setSelectedProfile(AccountsData.PROFILE_KIDS);
                break;
            case KIND_GUEST:
            default:
                data.skipNextAcceptedReset(null);
                AccountSelectionPresenter.instance(context).selectAccount(null);
                data.setSelectedProfile(AccountsData.PROFILE_GUEST);
                break;
        }
    }

    /** The picker is done: open the main UI (the pending Splash continuation). */
    public void onPicked() {
        sPicked = true;

        Runnable continuation = sContinuation;
        sContinuation = null;

        if (continuation != null) {
            continuation.run();
        }
    }

    /** Back pressed on the picker: quit the app (BACK on the picker quits). */
    public void onCancel() {
        sContinuation = null;
        Utils.properlyFinishTheApp(getContext());
    }

    /**
     * MOD: the header avatar no longer opens the account switcher. It asks to
     * leave the current profile (wording differs per profile type) and, on
     * confirm, opens the picker in switch mode; Back there returns to the app.
     */
    public void confirmLeave(Context uiContext) {
        AccountsData data = AccountsData.instance(uiContext);
        String profile = data.getSelectedProfile();

        String title;
        String message;
        String positive;
        String negative;

        if (AccountsData.PROFILE_KIDS.equals(profile)) {
            // Kids: leaving to the picker is the only allowed escape; no switching inside.
            title = uiContext.getString(R.string.exit_kids_title);
            message = uiContext.getString(R.string.exit_kids_message);
            positive = uiContext.getString(R.string.exit_to_picker);
            negative = uiContext.getString(R.string.stay);
        } else if (AccountsData.PROFILE_GUEST.equals(profile)) {
            title = uiContext.getString(R.string.leave_guest_title);
            message = uiContext.getString(R.string.leave_guest_message);
            positive = uiContext.getString(R.string.leave);
            negative = uiContext.getString(R.string.stay);
        } else {
            // MOD: "Change account", not "Log out" - nobody is signed out of Google.
            title = uiContext.getString(R.string.change_account_title);
            message = uiContext.getString(R.string.change_account_message);
            positive = uiContext.getString(R.string.change_account);
            negative = uiContext.getString(R.string.stay);
        }

        ConfirmDialog.show(uiContext, title, message, positive, negative,
                () -> openSwitchPicker(uiContext));
    }

    private void openSwitchPicker(Context context) {
        try {
            Intent intent = new Intent(context, Class.forName(PICKER_ACTIVITY));
            intent.putExtra(EXTRA_SWITCH, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (ClassNotFoundException e) {
            // Shouldn't happen: the activity ships with the app.
        }
    }

    /** "Manage accounts" dialog, opened with Menu on the picker. */
    public void showManageDialog(Context uiContext, Runnable onClose) {
        AppDialogPresenter dialog = AppDialogPresenter.instance(uiContext);
        AccountsData data = AccountsData.instance(uiContext);
        GeneralData generalData = GeneralData.instance(uiContext);

        loadItems(items -> {
            List<OptionItem> pinRows = new ArrayList<>();

            for (PickerItem item : items) {
                // MOD: Kids and Guest have no PIN rows anymore (user request);
                // the global Settings PIN stays the single guard for them.
                if (item.kind != KIND_ACCOUNT) {
                    continue;
                }

                String profileId = item.profileId;
                boolean hasPin = item.hasPin;

                // MOD: one row per account: "Add X PIN" or "Change X PIN"
                // (the separate Remove row used to clutter the menu).
                pinRows.add(UiOptionItem.from(
                        uiContext.getString(
                                hasPin ? R.string.change_account_pin : R.string.add_account_pin,
                                item.label),
                        option -> {
                            dialog.closeDialog();
                            PinEditDialog.showPinWithConfirm(
                                    uiContext,
                                    uiContext.getString(
                                            hasPin ? R.string.change_account_pin : R.string.add_account_pin,
                                            item.label),
                                    uiContext.getString(R.string.confirm_account_pin),
                                    newValue -> {
                                        data.setPassword(profileId, newValue);
                                        MessageHelpers.showMessage(uiContext, R.string.pin_set);
                                        return true;
                                    });
                        }));
            }

            pinRows.add(UiOptionItem.from(
                    uiContext.getString(R.string.change_global_settings_pin),
                    option -> {
                        dialog.closeDialog();
                        PinEditDialog.showPinWithConfirm(
                                uiContext,
                                uiContext.getString(R.string.change_global_settings_pin),
                                uiContext.getString(R.string.confirm_account_pin),
                                newValue -> {
                                    generalData.setSettingsPassword(newValue);
                                    MessageHelpers.showMessage(uiContext, R.string.pin_set);
                                    return true;
                                });
                    }));

            if (generalData.getSettingsPassword() != null) {
                pinRows.add(UiOptionItem.from(
                        uiContext.getString(R.string.remove_global_settings_pin),
                        option -> {
                            generalData.setSettingsPassword(null);
                            MessageHelpers.showMessage(uiContext, R.string.pin_removed);
                            dialog.closeDialog();
                        }));
            }

            for (OptionItem row : pinRows) {
                dialog.appendSingleButton(row);
            }

            // MOD: the "Guest can't have a PIN..." note row was removed with the
            // Kids/Guest rows (user request: keep the menu short).
            dialog.showDialog(uiContext.getString(R.string.manage_accounts), onClose);
        });
    }

    /** Currently focused profile id, used to pre-focus the picker card. */
    public String getSelectedProfile() {
        return AccountsData.instance(getContext()).getSelectedProfile();
    }

    public CharSequence formatAccount(Account account) {
        if (account.getEmail() != null) {
            return TextUtils.concat(account.getName(), " (", account.getEmail(), ")");
        }

        return account.getName();
    }
}
