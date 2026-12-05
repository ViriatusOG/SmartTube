package com.liskovsoft.smartyoutubetv2.tv.ui.accounts;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.HorizontalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AccountPickerPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.YTSignInPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.PinEditDialog;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.common.utils.GlideIconFetcher;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.BrowseFragment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MOD: "Who's watching?" launch screen.
 * <p/>
 * Shown on every launch before the main UI opens (see
 * {@link AccountPickerPresenter#guard(Runnable)}). Picking a card runs the
 * pending open-app continuation; Back quits the app; Menu opens the
 * "Manage accounts" dialog (per-profile PINs + global Settings PIN).
 */
public class AccountPickerActivity extends MotherActivity {
    private static final int GUEST_COLOR = 0xFF555555;
    private static final int KIDS_COLOR = 0xFFE08A1E;
    private static final int ACCOUNT_COLOR = 0xFF303030;
    private static final long BACK_TIMEOUT_MS = 2_000;

    private AccountPickerPresenter mPresenter;
    private Adapter mAdapter;
    // MOD: guard against stacking the Manage dialog via repeated Menu presses.
    private boolean mManageDialogOpen;
    private HorizontalGridView mGrid;
    private View mManagePill;
    private TextView mPillText;
    private ImageView mPillIcon;
    private boolean mPicked;
    // MOD: the only live picker (see raiseIfNeeded()).
    private static AccountPickerActivity sInstance;
    // MOD: opened from the avatar inside a running profile instead of at launch.
    private boolean mSwitchMode;
    private long mLastBackTime;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_picker);

        mSwitchMode = getIntent().getBooleanExtra(AccountPickerPresenter.EXTRA_SWITCH, false);
        sInstance = this;

        if (mSwitchMode) {
            ((TextView) findViewById(R.id.picker_hint)).setText(R.string.picker_switch_hint);
        }

        mPresenter = AccountPickerPresenter.instance(this);
        mGrid = findViewById(R.id.accounts_grid);
        mAdapter = new Adapter();
        mGrid.setAdapter(mAdapter);

        // MOD: Plex-style "Manage" pill under the cards (same sheet as Menu key).
        mManagePill = findViewById(R.id.manage_pill);
        mPillText = findViewById(R.id.manage_pill_text);
        mPillIcon = findViewById(R.id.manage_pill_icon);
        mManagePill.setOnClickListener(v -> openManageDialog());
        mManagePill.setOnFocusChangeListener((v, hasFocus) -> {
            int color = hasFocus ? 0xFF111111 : 0xFFFFFFFF;
            mPillText.setTextColor(color);
            mPillIcon.setColorFilter(color);
        });

        loadItems();
    }

    @Override
    protected void onDestroy() {
        if (sInstance == this) {
            sInstance = null;
        }
        super.onDestroy();
    }

    /**
     * MOD: with every activity in its own singleInstance task, the system
     * re-shows the Browse task (not the translucent picker task) when a
     * stacked window such as the sign-in screen is closed with Back.
     * Called from Browse.onResume: pulls a live, not-yet-resolved picker
     * back in front so Back from sign-in lands on "Who's watching?".
     */
    public static boolean raiseIfNeeded(android.app.Activity from) {
        AccountPickerActivity picker = sInstance;
        if (picker == null || picker.isFinishing() || picker.mPicked) {
            return false;
        }

        Intent intent = new Intent(from, AccountPickerActivity.class);
        if (picker.mSwitchMode) {
            intent.putExtra(AccountPickerPresenter.EXTRA_SWITCH, true);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        from.startActivity(intent);
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Refresh after Manage accounts / Add account dialogs closed.
        loadItems();
    }

    private void loadItems() {
        mPresenter.loadItems(items -> {
            mAdapter.setItems(items);

            // Focus the last used profile (the first card on first run).
            String selected = mPresenter.getSelectedProfile();
            int index = 0;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).profileId != null && items.get(i).profileId.equals(selected)) {
                    index = i;
                    break;
                }
            }
            int focusIndex = index;
            mGrid.post(() -> {
                // MOD: don't steal focus from the Manage pill after a refresh.
                if (mManagePill == null || !mManagePill.hasFocus()) {
                    mGrid.setSelectedPosition(focusIndex);
                }
            });
        });
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            openManageDialog();
            return true;
        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        // MOD: in switch mode a single Back returns to the running app; quitting
        // would kill the session the user just switched away from.
        if (mSwitchMode) {
            finish();
            return;
        }

        // MOD: double Back quits the app entirely (a single press only warns).
        // Quitting is also used from the "switch" picker: Back must not drop
        // the user back into the account they just left.
        long now = System.currentTimeMillis();
        boolean secondPress = now - mLastBackTime < BACK_TIMEOUT_MS;
        mLastBackTime = now;

        if (!secondPress) {
            MessageHelpers.showMessage(this, R.string.back_again_to_quit);
            return;
        }

        // Back on the picker quits the app (even when a profile is running).
        mPresenter.onCancel();
        com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity.closeAll();
    }

    // MOD: single entry point for the Manage sheet; guarded so Menu can't stack
    // a second dialog on top, and the close callback refreshes the grid.
    private void openManageDialog() {
        if (mManageDialogOpen) {
            return;
        }

        // MOD: the sheet can set/change PINs; gate it with the global Settings
        // PIN when one is set (previously anyone reaching the TV could change
        // any profile PIN from here).
        String settingsPin = GeneralData.instance(this).getSettingsPassword();

        if (settingsPin != null) {
            PinEditDialog.showPin(this, getString(R.string.enter_settings_pin_for_manage), newValue -> {
                if (Utils.passwordMatch(settingsPin, newValue)) {
                    showManageSheet();
                    return true;
                }

                return false;
            }, null, null);
            return;
        }

        showManageSheet();
    }

    private void showManageSheet() {
        mManageDialogOpen = true;
        mPresenter.showManageDialog(this, () -> {
            mManageDialogOpen = false;
            loadItems();
        });
    }

    private void onPick(AccountPickerPresenter.PickerItem item) {
        if (mPicked) {
            return;
        }

        if (item.kind == AccountPickerPresenter.KIND_ADD) {
            // MOD: go straight to the Google sign-in screen (was: Settings -> Accounts page).
            YTSignInPresenter.instance(this).start();
            return;
        }

        mPresenter.unlockAndPick(this, item, () -> {
            mPicked = true;
            mPresenter.onPicked();

            if (mSwitchMode) {
                // MOD: reload sections/content for the new profile (Guest/Kids share
                // the anonymous account, so no account-change event fires for them).
                BrowsePresenter.instance(this).rebuildSectionsForNewProfile();

                // MOD: Kids hides the sidebar and swaps the header avatar logo.
                BrowseFragment.refreshProfileUi();
            }

            finish();
        });
    }

    private final class Adapter extends RecyclerView.Adapter<ViewHolder> {
        private final List<AccountPickerPresenter.PickerItem> mItems = new ArrayList<>();
        private final Map<String, Drawable> mIcons = new HashMap<>();

        void setItems(List<AccountPickerPresenter.PickerItem> items) {
            mItems.clear();
            mItems.addAll(items);
            notifyDataSetChanged();
            loadIcons(items);
        }

        private void loadIcons(List<AccountPickerPresenter.PickerItem> items) {
            List<String> urls = new ArrayList<>();

            for (AccountPickerPresenter.PickerItem item : items) {
                if (item.avatarUrl != null && !mIcons.containsKey(item.avatarUrl)) {
                    urls.add(item.avatarUrl);
                }
            }

            if (urls.isEmpty()) {
                return;
            }

            GlideIconFetcher.fetchDrawables(AccountPickerActivity.this, urls, icons -> {
                if (icons == null) {
                    return;
                }

                for (int i = 0; i < urls.size() && i < icons.size(); i++) {
                    Drawable icon = icons.get(i);
                    if (icon != null) {
                        mIcons.put(urls.get(i), icon);
                    }
                }

                notifyDataSetChanged();
            });
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.account_picker_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.bind(mItems.get(position));
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }
    }

    private final class ViewHolder extends RecyclerView.ViewHolder {
        private final View mCircle;
        private final ImageView mImage;
        private final TextView mLetter;
        private final TextView mName;
        private final ImageView mLock;

        ViewHolder(@NonNull View itemView) {
            super(itemView);

            mCircle = itemView.findViewById(R.id.avatar_circle);
            mImage = itemView.findViewById(R.id.avatar_image);
            mLetter = itemView.findViewById(R.id.avatar_letter);
            mName = itemView.findViewById(R.id.account_name);
            mLock = itemView.findViewById(R.id.avatar_lock);

            itemView.setOnFocusChangeListener((v, hasFocus) -> {
                float scale = hasFocus ? 1.07f : 1.0f;
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
            });
            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION) {
                    onPick(mAdapter.mItems.get(position));
                }
            });
        }

        void bind(AccountPickerPresenter.PickerItem item) {
            mName.setText(item.label);
            mImage.setImageDrawable(null);
            mImage.setVisibility(View.GONE);
            mLetter.setVisibility(View.GONE);

            switch (item.kind) {
                case AccountPickerPresenter.KIND_ACCOUNT:
                    setCircleColor(ACCOUNT_COLOR);
                    Drawable icon = item.avatarUrl != null ? mAdapter.mIcons.get(item.avatarUrl) : null;
                    if (icon != null) {
                        mImage.setImageDrawable(icon);
                        mImage.setVisibility(View.VISIBLE);
                    } else {
                        mLetter.setText(initial(item.label));
                        mLetter.setVisibility(View.VISIBLE);
                    }
                    break;
                case AccountPickerPresenter.KIND_GUEST:
                    setCircleColor(GUEST_COLOR);
                    mImage.setImageResource(R.drawable.ic_account_person);
                    mImage.setVisibility(View.VISIBLE);
                    break;
                case AccountPickerPresenter.KIND_KIDS:
                    setCircleColor(KIDS_COLOR);
                    // MOD: official Kids logo instead of the letter avatar.
                    mImage.setImageResource(R.drawable.ic_account_kids);
                    mImage.setVisibility(View.VISIBLE);
                    break;
                case AccountPickerPresenter.KIND_ADD:
                default:
                    mCircle.setBackgroundResource(R.drawable.account_avatar_add_bg);
                    mImage.setImageResource(R.drawable.ic_account_add);
                    mImage.setVisibility(View.VISIBLE);
                    break;
            }

            // MOD: Plex-style orange lock badge replaces the "PIN" chip.
            boolean locked = item.hasPin && item.kind != AccountPickerPresenter.KIND_ADD;
            mLock.setVisibility(locked ? View.VISIBLE : View.GONE);

        }

        private void setCircleColor(int color) {
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            mCircle.setBackground(circle);
        }

        private String initial(CharSequence label) {
            return label != null && label.length() > 0
                    ? label.subSequence(0, 1).toString().toUpperCase()
                    : "?";
        }
    }
}
