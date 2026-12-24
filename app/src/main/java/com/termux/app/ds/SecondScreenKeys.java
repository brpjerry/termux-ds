package com.termux.app.ds;

import android.app.Presentation;
import android.content.Context;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.extrakeys.ExtraKeysInfo;
import com.termux.shared.termux.extrakeys.ExtraKeysView;

/**
 * Shows the extra keys on the bottom screen of a dual-screen handheld instead of under the terminal.
 * Without a usable second screen the normal key bar is left as it is.
 */
public final class SecondScreenKeys implements DisplayManager.DisplayListener {

    /**
     * How long the second screen must be off before the normal key bar comes back. It goes off just
     * before the main screen when the device sleeps and comes on just after it on waking, and the
     * terminal shouldn't be resized for that.
     */
    private static final int SCREEN_OFF_DELAY_MS = 1000;

    private static final String LOG_TAG = "SecondScreenKeys";

    private final TermuxActivity mActivity;
    private final DisplayManager mDisplayManager;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRestoreKeyBar = this::restoreKeyBar;
    /** The density behind the activity's key bar height, which stays the same when it moves to another display. */
    private final float mKeyBarDensity;

    private boolean mStarted;
    /** Whether the normal key bar is hidden because the keys are on the second screen. */
    private boolean mReplacesKeyBar;
    @Nullable private KeysWindow mWindow;

    /** Should be called in mActivity.onCreate() after the height of the normal key bar is read. */
    public SecondScreenKeys(TermuxActivity activity) {
        mActivity = activity;
        mDisplayManager = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        mKeyBarDensity = activity.getResources().getDisplayMetrics().density;
    }

    /** Should be called when mActivity.onStart() is called. */
    public void onStart() {
        mStarted = true;
        mDisplayManager.registerDisplayListener(this, null);
        update();
    }

    /** Should be called when mActivity.onStop() is called. */
    public void onStop() {
        mStarted = false;
        mDisplayManager.unregisterDisplayListener(this);
        mHandler.removeCallbacks(mRestoreKeyBar);
        // The normal key bar stays hidden, so that the terminal isn't resized each time the app is left.
        dismiss();
    }

    /**
     * Puts the keys where they belong now. Should be called after anything that changes the keys, their
     * visibility or the activity's display. Does nothing if all is in place already.
     */
    public void update() {
        if (!mStarted) return;

        ExtraKeysInfo keys = mActivity.getTermuxTerminalExtraKeys().getExtraKeysInfo();
        boolean hasKeys = keys != null && keys.getMatrix().length > 0;
        Display display = hasKeys && mActivity.getPreferences().shouldShowTerminalToolbar() ?
            SecondScreen.find(mActivity) : null;

        mHandler.removeCallbacks(mRestoreKeyBar);
        if (display != null && display.getState() == Display.STATE_OFF) {
            dismiss();
            mHandler.postDelayed(mRestoreKeyBar, SCREEN_OFF_DELAY_MS);
        } else if (display != null && show(display)) {
            mWindow.setRows(keys.getMatrix().length, mKeyBarDensity);
            hideKeyBar();
        } else {
            dismiss();
            restoreKeyBar();
        }
    }

    private boolean show(Display display) {
        if (mWindow != null && mWindow.getDisplay().getDisplayId() == display.getDisplayId()) return true;
        dismiss();

        KeysWindow window = new KeysWindow(mActivity, display);
        // The system closes the window itself when its display goes away or changes size.
        window.setOnDismissListener(dialog -> {
            if (mWindow != window) return;
            mWindow = null;
            update();
        });
        try {
            window.show();
        } catch (WindowManager.InvalidDisplayException e) {
            Logger.logStackTraceWithMessage(LOG_TAG, "Can't show the extra keys on display " + display.getDisplayId(), e);
            return false;
        }
        mWindow = window;
        return true;
    }

    private void dismiss() {
        if (mWindow == null) return;
        KeysWindow window = mWindow;
        mWindow = null;
        window.dismiss();
    }

    private void hideKeyBar() {
        ViewPager keyBar = mActivity.getTerminalToolbarViewPager();
        // The text input page can't be reached while the key bar is hidden, so don't leave it selected.
        if (keyBar.getCurrentItem() != 0) keyBar.setCurrentItem(0, false);
        keyBar.setVisibility(View.GONE);
        // The terminal reads CTRL, ALT, SHIFT and FN from this view.
        mActivity.setExtraKeysView(mWindow.mKeys);
        mReplacesKeyBar = true;
    }

    private void restoreKeyBar() {
        if (!mReplacesKeyBar) return;
        mReplacesKeyBar = false;
        ViewPager keyBar = mActivity.getTerminalToolbarViewPager();
        // Null if the key bar was never shown. It then sets its own view when it is.
        mActivity.setExtraKeysView(keyBar.findViewById(R.id.terminal_toolbar_extra_keys));
        keyBar.setVisibility(mActivity.getPreferences().shouldShowTerminalToolbar() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDisplayAdded(int displayId) {
        update();
    }

    @Override
    public void onDisplayRemoved(int displayId) {
        update();
    }

    @Override
    public void onDisplayChanged(int displayId) {
        // The main screen can change often, such as its refresh rate, and doesn't matter here.
        if (displayId != Display.DEFAULT_DISPLAY) update();
    }



    private static final class KeysWindow extends Presentation {

        /** Keys with a popup show it on swipe up, which needs some room above the first row. */
        private static final int TOP_GAP_DP = 24;

        private final TermuxActivity mActivity;
        ExtraKeysView mKeys;

        KeysWindow(TermuxActivity activity, Display display) {
            super(activity, display, R.style.Theme_TermuxActivity_DayNight_NoActionBar);
            mActivity = activity;
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            // Never take focus, so that typing keeps going to the terminal on the main screen.
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);

            FrameLayout root = new FrameLayout(getContext());
            root.setBackgroundColor(Color.BLACK);
            root.setFitsSystemWindows(true);

            mKeys = (ExtraKeysView) getLayoutInflater().inflate(R.layout.view_terminal_toolbar_extra_keys, root, false);
            mKeys.setExtraKeysViewClient(mActivity.getTermuxTerminalExtraKeys());
            mKeys.setButtonTextAllCaps(mActivity.getProperties().shouldExtraKeysTextBeAllCaps());
            mKeys.reload(mActivity.getTermuxTerminalExtraKeys().getExtraKeysInfo(), mActivity.getTerminalToolbarDefaultHeight());

            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0);
            layoutParams.topMargin = Math.round(TOP_GAP_DP * getResources().getDisplayMetrics().density);
            root.addView(mKeys, layoutParams);
            setContentView(root);
        }

        @Override
        protected void onStop() {
            super.onStop();
            // A CTRL or ALT that was active here must not apply to what is typed next.
            if (mActivity.getExtraKeysView() == mKeys) mActivity.setExtraKeysView(null);
        }

        void setRows(int rows, float keyBarDensity) {
            int height = SecondScreen.keysHeightPx(mActivity.getTerminalToolbarDefaultHeight(),
                keyBarDensity, getResources().getDisplayMetrics().density,
                rows, mActivity.getProperties().getTerminalToolbarHeightScaleFactor());
            if (mKeys.getLayoutParams().height == height) return;
            mKeys.getLayoutParams().height = height;
            mKeys.requestLayout();
        }

    }

}
