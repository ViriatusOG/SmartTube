package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.annotation.SuppressLint;
import android.content.Context;
import androidx.annotation.NonNull;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.HashMap;
import java.util.Map;

public class AccountsData implements AccountChangeListener {
    private static final String ACCOUNTS_DATA = "accounts_data";
    // MOD: virtual profiles shown on the "Who's watching?" screen
    public static final String PROFILE_GUEST = "guest";
    public static final String PROFILE_KIDS = "kids";
    @SuppressLint("StaticFieldLeak")
    private static AccountsData sInstance;
    private final Context mContext;
    private final AppPrefs mAppPrefs;
    private boolean mIsSelectAccountOnBootEnabled;
    private boolean mIsPasswordAccepted;
    // MOD: account name whose upcoming onAccountChanged shouldn't re-lock
    private String mSkipAcceptedResetFor;
    private String mSelectedProfile;
    private final Map<String, PasswordItem> mPasswords = new HashMap<>();

    private static class PasswordItem {
        public String accountName;
        public String password;

        public PasswordItem(String accountName, String password) {
            this.accountName = accountName;
            this.password = password;
        }

        public static PasswordItem fromString(String specs) {
            String[] split = Helpers.splitObj(specs);

            if (split == null || split.length != 2) {
                return new PasswordItem(null, null);
            }

            return new PasswordItem(Helpers.parseStr(split[0]), Helpers.parseStr(split[1]));
        }

        @NonNull
        @Override
        public String toString() {
            return Helpers.mergeObj(accountName, password);
        }
    }

    private AccountsData(Context context) {
        mContext = context;
        mAppPrefs = AppPrefs.instance(mContext);
        MediaServiceManager.instance().addAccountListener(this);
        restoreState();
    }

    public static AccountsData instance(Context context) {
        if (sInstance == null) {
            sInstance = new AccountsData(context.getApplicationContext());
        }

        return sInstance;
    }

    public void selectAccountOnBoot(boolean select) {
        mIsSelectAccountOnBootEnabled = select;
        persistState();
    }

    public boolean isSelectAccountOnBootEnabled() {
        return mIsSelectAccountOnBootEnabled;
    }

    public void setAccountPassword(String password) {
        setPassword(getAccountName(), password);
    }

    // MOD: PINs keyed by arbitrary profile ids (Google account name or PROFILE_KIDS)
    public void setPassword(String accountName, String password) {
        if (accountName == null) {
            return;
        }

        if (password == null) {
            // MOD: drop the entry instead of leaving a tombstone behind.
            mPasswords.remove(accountName);
        } else {
            mPasswords.put(accountName, new PasswordItem(accountName, Utils.hashPin(password)));
        }

        persistState();
    }

    // MOD
    public String getPassword(String accountName) {
        if (accountName == null) {
            return null;
        }

        PasswordItem passwordItem = mPasswords.get(accountName);

        return passwordItem != null ? passwordItem.password : null;
    }

    // MOD: last picked profile on the "Who's watching?" screen (guest/kids/account name)
    public String getSelectedProfile() {
        return mSelectedProfile;
    }

    // MOD
    public void setSelectedProfile(String profile) {
        mSelectedProfile = profile;

        persistState();

        // MOD: Kids profile browses in restricted mode (safety mode + strict safe search)
        applyContentRestriction();
    }

    // MOD
    public boolean isGuestProfile() {
        return PROFILE_GUEST.equals(mSelectedProfile);
    }

    // MOD: push the Kids restriction to the API layer (idempotent, cheap)
    public void applyContentRestriction() {
        try {
            com.liskovsoft.youtubeapi.service.YouTubeServiceManager.instance()
                    .getContentService()
                    .setContentRestricted(isKidsProfile());
        } catch (Throwable e) {
            // Service not initialized yet; BrowsePresenter re-applies on launch.
        }
    }

    // MOD
    public boolean isKidsProfile() {
        return PROFILE_KIDS.equals(mSelectedProfile);
    }

    public String getAccountPassword() {
        if (getAccountName() == null) {
            return null;
        }

        PasswordItem passwordItem = mPasswords.get(getAccountName());

        return passwordItem != null ? passwordItem.password : null;
    }

    public boolean isPasswordAccepted() {
        return mIsPasswordAccepted || getAccountPassword() == null;
    }

    public void setPasswordAccepted(boolean accepted) {
        mIsPasswordAccepted = accepted;
    }

    // MOD: Marks the account the picker just authenticated (PIN entered or no
    // PIN set), so the async onAccountChanged callback doesn't lock it again.
    public void skipNextAcceptedReset(String accountName) {
        mSkipAcceptedResetFor = accountName;
    }

    private void restoreState() {
        String data = mAppPrefs.getData(ACCOUNTS_DATA);

        String[] split = Helpers.splitData(data);

        mIsSelectAccountOnBootEnabled = Helpers.parseBoolean(split, 0, false);
        // mIsAccountProtectedWithPassword
        // mAccountPassword
        String[] passwords = Helpers.parseArray(split, 3);

        boolean migrated = false;

        if (passwords != null) {
            for (String passwordSpec : passwords) {
                PasswordItem item = PasswordItem.fromString(passwordSpec);
                mPasswords.put(item.accountName, item);

                // MOD: one-time migration of legacy plaintext PINs to hashed storage.
                if (item.password != null && !item.password.startsWith("h:")) {
                    String hashed = Utils.hashPin(item.password);
                    if (hashed != null) {
                        item.password = hashed;
                        migrated = true;
                    }
                }
            }
        }

        // MOD: persist the migrated hashes right away; otherwise plaintext
        // stays on disk until the next unrelated write.
        if (migrated) {
            persistState();
        }

        // MOD: profile name in field 4 (same pattern as GeneralData string fields)
        mSelectedProfile = Helpers.parseStr(split, 4);
    }

    private void persistState() {
        mAppPrefs.setData(ACCOUNTS_DATA, Helpers.mergeData(
                mIsSelectAccountOnBootEnabled, null, null, Helpers.mergeArray(mPasswords.values().toArray()),
                mSelectedProfile
        ));
    }

    private String getAccountName() {
        Account account = MediaServiceManager.instance().getSelectedAccount();
        return account != null ? account.getName() : null;
    }

    @Override
    public void onAccountChanged(Account account) {
        String name = account != null ? account.getName() : null;

        // MOD: picker-originated switch - already authenticated, keep it open.
        if (Helpers.equals(name, mSkipAcceptedResetFor)) {
            mSkipAcceptedResetFor = null;
            mIsPasswordAccepted = true;
            return;
        }

        mSkipAcceptedResetFor = null;
        mIsPasswordAccepted = false;
    }
}
