package com.liskovsoft.smartyoutubetv2.tv.ui.playback.actions;

import android.content.Context;
import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * An action for opening the advanced playback settings dialog.
 * Uses a sliders icon: the leanback "HQ" text badge was cryptic,
 * since the button opens a full settings dialog, not a quality toggle.
 */
public class HighQualityAction extends Action {
    public HighQualityAction(Context context) {
        super(R.id.lb_control_high_quality);

        setIcon(ContextCompat.getDrawable(context, R.drawable.action_playback_settings));
        setLabel1(context.getString(
                R.string.playback_settings));
    }
}
