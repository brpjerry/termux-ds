package com.termux.app.ds;

import android.view.View;

import com.google.android.material.button.MaterialButton;
import com.termux.shared.termux.extrakeys.ExtraKeyButton;
import com.termux.shared.termux.extrakeys.ExtraKeysConstants;
import com.termux.shared.termux.extrakeys.ExtraKeysInfo;
import com.termux.shared.termux.extrakeys.ExtraKeysView;

import org.json.JSONException;

/**
 * The row at the bottom edge of the second screen: drawer, keyboard and settings. With gesture
 * navigation the drawer can't be swiped open, and a tap on the terminal doesn't bring up the keyboard
 * while a program in it uses the mouse.
 */
final class BottomRow implements ExtraKeysView.IExtraKeysView {

    private static final String KEY_KEYBOARD = "KEYBOARD";
    private static final String KEY_SETTINGS = "SETTINGS";

    private final ExtraKeysView.IExtraKeysView mTermuxKeys;
    private final Runnable mOpenSettings;
    private final Runnable mClaimKeyboard;

    /**
     * @param termuxKeys Handles all keys but settings, which Termux has no key for.
     * @param claimKeyboard Runs before Termux shows or hides the keyboard.
     */
    BottomRow(ExtraKeysView.IExtraKeysView termuxKeys, Runnable openSettings, Runnable claimKeyboard) {
        mTermuxKeys = termuxKeys;
        mOpenSettings = openSettings;
        mClaimKeyboard = claimKeyboard;
    }

    static ExtraKeysInfo getKeys() {
        try {
            return new ExtraKeysInfo("[['DRAWER', '" + KEY_KEYBOARD + "', {key: '" + KEY_SETTINGS + "', display: '⚙'}]]",
                "default", ExtraKeysConstants.CONTROL_CHARS_ALIASES);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void onExtraKeyButtonClick(View view, ExtraKeyButton buttonInfo, MaterialButton button) {
        if (KEY_SETTINGS.equals(buttonInfo.getKey())) {
            mOpenSettings.run();
            return;
        }
        if (KEY_KEYBOARD.equals(buttonInfo.getKey()))
            mClaimKeyboard.run();
        mTermuxKeys.onExtraKeyButtonClick(view, buttonInfo, button);
    }

    @Override
    public boolean performExtraKeyButtonHapticFeedback(View view, ExtraKeyButton buttonInfo, MaterialButton button) {
        return mTermuxKeys.performExtraKeyButtonHapticFeedback(view, buttonInfo, button);
    }

}
