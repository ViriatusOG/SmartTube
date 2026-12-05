package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.animation.LinearInterpolator;
import android.widget.ProgressBar;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;

public class SplashActivity extends MotherActivity implements SplashView {
    private static final String TAG = SplashActivity.class.getSimpleName();
    // MOD: minimum time the branded splash stays on screen.
    private static final long SPLASH_MIN_MS = 1_800;
    private Intent mNewIntent;
    private SplashPresenter mPresenter;
    private ObjectAnimator mProgressAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // MOD: branded splash instead of a black screen while the app initializes.
        setContentView(R.layout.activity_splash);

        // MOD: fill the bar once (0 -> 100%) across the splash window instead of the
        // old indeterminate loop that restarted from 0 and looked like a second load.
        ProgressBar progressBar = findViewById(R.id.splash_progress_bar);
        mProgressAnimator = ObjectAnimator.ofInt(progressBar, "progress", 0, 100);
        mProgressAnimator.setDuration(SPLASH_MIN_MS);
        mProgressAnimator.setInterpolator(new LinearInterpolator());
        mProgressAnimator.start();

        mNewIntent = getIntent();

        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);

        // MOD: let the splash paint (and breathe for a beat) before the heavy
        // initialization and the "Who's watching?" screen take over.
        findViewById(android.R.id.content).postDelayed(
                mSplashInit, SPLASH_MIN_MS);

        //finish();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        mNewIntent = intent;

        mPresenter.onViewInitialized();
    }

    private final Runnable mSplashInit = () -> mPresenter.onViewInitialized();

    @Override
    protected void onDestroy() {
        super.onDestroy();
        findViewById(android.R.id.content).removeCallbacks(mSplashInit);
        if (mProgressAnimator != null) {
            mProgressAnimator.cancel();
        }
        mPresenter.onViewDestroyed();
    }

    @Override
    public Intent getNewIntent() {
        return mNewIntent;
    }

    @Override
    public void finishView() {
        try {
            finish();
        } catch (NullPointerException e) {
            // NullPointerException: Attempt to invoke virtual method 'void com.android.server.wm.DisplayContent.moveStack(com.android.server.wm.TaskStack, boolean)'
            e.printStackTrace();
        }
    }
}
