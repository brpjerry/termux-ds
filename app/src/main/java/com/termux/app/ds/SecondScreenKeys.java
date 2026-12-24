package com.termux.app.ds;

import android.app.ActivityManager;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.viewpager.widget.ViewPager;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.extrakeys.ExtraKeysInfo;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.view.KeyboardUtils;

/**
 * Shows the extra keys on the bottom screen of a dual-screen handheld instead of under the terminal,
 * and the {@link BottomRow} at that screen's bottom edge, which leaves room for a keyboard in between.
 * The main screen's navigation bar is hidden meanwhile, so that the terminal reaches its bottom edge.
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
            mWindow.setHeights(keys.getMatrix().length, mKeyBarDensity);
            hideKeyBar();
        } else {
            dismiss();
            restoreKeyBar();
        }
    }

    private boolean show(Display display) {
        if (mWindow != null && mWindow.getDisplay().getDisplayId() == display.getDisplayId()) return true;
        dismiss();

        KeysWindow window = new KeysWindow(mActivity, display, this::claimKeyboard);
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
        setNavigationBarShown(false);
        mReplacesKeyBar = true;
    }

    private void restoreKeyBar() {
        if (!mReplacesKeyBar) return;
        mReplacesKeyBar = false;
        setNavigationBarShown(true);
        ViewPager keyBar = mActivity.getTerminalToolbarViewPager();
        // Null if the key bar was never shown. It then sets its own view when it is.
        mActivity.setExtraKeysView(keyBar.findViewById(R.id.terminal_toolbar_extra_keys));
        keyBar.setVisibility(mActivity.getPreferences().shouldShowTerminalToolbar() ? View.VISIBLE : View.GONE);
    }

    /**
     * Makes the terminal the keyboard's target again. When something else on the second screen gets
     * focus, such as the device's own menu, Android closes the keyboard and gives it to that window.
     * The activity isn't told, because its window keeps the focus of its own screen: it goes on asking
     * for a keyboard that it thinks it has requested already, and Android ignores that.
     */
    private void claimKeyboard() {
        // Older versions keep no such request, and can't tell reliably if the keyboard is visible.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        if (KeyboardUtils.isSoftKeyboardVisible(mActivity)) return;

        // Only the screen that was used last can have the keyboard.
        ActivityManager activityManager = (ActivityManager) mActivity.getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.AppTask task : activityManager.getAppTasks()) {
            if (task.getTaskInfo().id == mActivity.getTaskId()) task.moveToFront();
        }
        InputMethodManager inputMethodManager = (InputMethodManager) mActivity.getSystemService(Context.INPUT_METHOD_SERVICE);
        inputMethodManager.restartInput(mActivity.getTerminalView());
        // Withdraws the old request, so that the next one counts as new.
        WindowCompat.getInsetsController(mActivity.getWindow(), mActivity.getWindow().getDecorView())
            .hide(WindowInsetsCompat.Type.ime());
    }

    private void setNavigationBarShown(boolean show) {
        WindowInsetsControllerCompat controller =
            WindowCompat.getInsetsController(mActivity.getWindow(), mActivity.getWindow().getDecorView());
        // Keeps the home and back gestures working while the bar is hidden.
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_DEFAULT);
        if (show) controller.show(WindowInsetsCompat.Type.navigationBars());
        else controller.hide(WindowInsetsCompat.Type.navigationBars());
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

        /** The bottom row has symbols only, which are hard to make out at the size of the other keys. */
        private static final int BOTTOM_ROW_TEXT_SP = 22;
        /** The most of the row's height that the text size may take, or the symbols get cut off. */
        private static final float BOTTOM_ROW_MAX_TEXT_SHARE = 0.6f;

        private final TermuxActivity mActivity;
        private final Runnable mClaimKeyboard;
        ExtraKeysView mKeys;
        private ExtraKeysView mBottomRow;

        KeysWindow(TermuxActivity activity, Display display, Runnable claimKeyboard) {
            super(activity, display, R.style.Theme_TermuxActivity_DayNight_NoActionBar);
            mActivity = activity;
            mClaimKeyboard = claimKeyboard;
        }

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            // Never take focus, so that typing keeps going to the terminal on the main screen.
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);

            FrameLayout root = new FrameLayout(getContext());
            root.setBackgroundColor(Color.BLACK);
            root.setFitsSystemWindows(true);

            TermuxTerminalExtraKeys termuxKeys = mActivity.getTermuxTerminalExtraKeys();
            mKeys = addKeys(root, Gravity.TOP, termuxKeys.getExtraKeysInfo(), termuxKeys);
            ((FrameLayout.LayoutParams) mKeys.getLayoutParams()).topMargin =
                Math.round(TOP_GAP_DP * getResources().getDisplayMetrics().density);
            mBottomRow = addKeys(root, Gravity.BOTTOM, BottomRow.getKeys(), new BottomRow(termuxKeys,
                () -> ActivityUtils.startActivity(mActivity, new Intent(mActivity, SettingsActivity.class)),
                mClaimKeyboard));
            setContentView(root);
        }

        private ExtraKeysView addKeys(FrameLayout root, int gravity, ExtraKeysInfo keys, ExtraKeysView.IExtraKeysView client) {
            ExtraKeysView view = (ExtraKeysView) getLayoutInflater().inflate(R.layout.view_terminal_toolbar_extra_keys, root, false);
            view.setExtraKeysViewClient(client);
            view.setButtonTextAllCaps(mActivity.getProperties().shouldExtraKeysTextBeAllCaps());
            view.reload(keys, mActivity.getTerminalToolbarDefaultHeight());
            root.addView(view, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, 0, gravity));
            return view;
        }

        @Override
        protected void onStop() {
            super.onStop();
            // A CTRL or ALT that was active here must not apply to what is typed next.
            if (mActivity.getExtraKeysView() == mKeys) mActivity.setExtraKeysView(null);
        }

        void setHeights(int rows, float keyBarDensity) {
            setHeight(mKeys, rows, keyBarDensity);
            setHeight(mBottomRow, 1, keyBarDensity);

            float textSize = Math.min(mBottomRow.getLayoutParams().height * BOTTOM_ROW_MAX_TEXT_SHARE,
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, BOTTOM_ROW_TEXT_SP, getResources().getDisplayMetrics()));
            for (int i = 0; i < mBottomRow.getChildCount(); i++)
                ((TextView) mBottomRow.getChildAt(i)).setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize);
        }

        private void setHeight(ExtraKeysView view, int rows, float keyBarDensity) {
            int height = SecondScreen.keysHeightPx(mActivity.getTerminalToolbarDefaultHeight(),
                keyBarDensity, getResources().getDisplayMetrics().density,
                rows, mActivity.getProperties().getTerminalToolbarHeightScaleFactor());
            if (view.getLayoutParams().height == height) return;
            view.getLayoutParams().height = height;
            view.requestLayout();
        }

    }

}
