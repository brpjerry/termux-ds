package com.termux.app.ds;

import android.view.View;

import com.google.android.material.button.MaterialButton;
import com.termux.shared.termux.extrakeys.ExtraKeyButton;
import com.termux.shared.termux.extrakeys.ExtraKeysView;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
public class BottomRowTest {

    /** Keys that reached Termux's own handler, and when the keyboard was claimed. */
    private final List<String> mTermuxKeys = new ArrayList<>();
    private int mSettingsOpened;

    private final BottomRow mRow = new BottomRow(new ExtraKeysView.IExtraKeysView() {
        @Override
        public void onExtraKeyButtonClick(View view, ExtraKeyButton buttonInfo, MaterialButton button) {
            mTermuxKeys.add(buttonInfo.getKey());
        }

        @Override
        public boolean performExtraKeyButtonHapticFeedback(View view, ExtraKeyButton buttonInfo, MaterialButton button) {
            return false;
        }
    }, () -> mSettingsOpened++, () -> mTermuxKeys.add("claim"));

    // Bugs caught: 0, False positives: 0
    @Test
    public void drawerAndKeyboardKeysGoToTermux() {
        press("☰");
        press("⌨");
        // The names TermuxTerminalExtraKeys acts on. It can't show a keyboard that wasn't claimed first.
        Assert.assertEquals(Arrays.asList("DRAWER", "claim", "KEYBOARD"), mTermuxKeys);
        Assert.assertEquals(0, mSettingsOpened);
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void settingsKeyOpensSettingsAndTypesNothing() {
        press("⚙");
        Assert.assertEquals(1, mSettingsOpened);
        // Termux would type the name of a key it doesn't know into the terminal.
        Assert.assertEquals(Collections.emptyList(), mTermuxKeys);
    }

    private void press(String display) {
        for (ExtraKeyButton[] row : BottomRow.getKeys().getMatrix()) {
            for (ExtraKeyButton key : row) {
                if (key.getDisplay().equals(display)) {
                    mRow.onExtraKeyButtonClick(null, key, null);
                    return;
                }
            }
        }
        Assert.fail("No key shows " + display);
    }

}
