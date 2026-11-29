package com.liskovsoft.smartyoutubetv2.tv.ui.accounts;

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

import com.liskovsoft.smartyoutubetv2.common.app.presenters.AccountPickerPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.utils.GlideIconFetcher;
import com.liskovsoft.smartyoutubetv2.tv.R;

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

    private AccountPickerPresenter mPresenter;
    private Adapter mAdapter;
    private HorizontalGridView mGrid;
    private boolean mPicked;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_picker);

        mPresenter = AccountPickerPresenter.instance(this);
        mGrid = findViewById(R.id.accounts_grid);
        mAdapter = new Adapter();
        mGrid.setAdapter(mAdapter);

        loadItems();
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
            mGrid.post(() -> mGrid.setSelectedPosition(focusIndex));
        });
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            mPresenter.showManageDialog(this, this::loadItems);
            return true;
        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        // Back on the picker quits the app (nothing has been opened yet).
        mPresenter.onCancel();
        finish();
    }

    private void onPick(AccountPickerPresenter.PickerItem item) {
        if (mPicked) {
            return;
        }

        if (item.kind == AccountPickerPresenter.KIND_ADD) {
            // Same dialog as Settings -> Accounts (sign-in with another account).
            AccountSettingsPresenter.instance(this).show();
            return;
        }

        mPresenter.unlockAndPick(this, item, () -> {
            mPicked = true;
            mPresenter.onPicked();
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
        private final TextView mChip;

        ViewHolder(@NonNull View itemView) {
            super(itemView);

            mCircle = itemView.findViewById(R.id.avatar_circle);
            mImage = itemView.findViewById(R.id.avatar_image);
            mLetter = itemView.findViewById(R.id.avatar_letter);
            mName = itemView.findViewById(R.id.account_name);
            mChip = itemView.findViewById(R.id.account_chip);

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
                    mLetter.setText("K");
                    mLetter.setVisibility(View.VISIBLE);
                    break;
                case AccountPickerPresenter.KIND_ADD:
                default:
                    mCircle.setBackgroundResource(R.drawable.account_avatar_add_bg);
                    mImage.setImageResource(R.drawable.ic_account_add);
                    mImage.setVisibility(View.VISIBLE);
                    break;
            }

            if ((item.kind == AccountPickerPresenter.KIND_ACCOUNT && !item.hasPin)
                    || item.kind == AccountPickerPresenter.KIND_ADD) {
                mChip.setVisibility(View.GONE);
            } else {
                mChip.setVisibility(View.VISIBLE);

                switch (item.kind) {
                    case AccountPickerPresenter.KIND_GUEST:
                        mChip.setText(R.string.chip_nothing_saved);
                        break;
                    case AccountPickerPresenter.KIND_KIDS:
                        mChip.setText(item.hasPin
                                ? getString(R.string.chip_pin)
                                : getString(R.string.chip_kids_only));
                        break;
                    default:
                        mChip.setText(R.string.chip_pin);
                        break;
                }
            }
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
