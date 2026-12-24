package com.termux.app.ds;

import com.termux.shared.termux.extrakeys.ExtraKeyButton;
import com.termux.shared.termux.extrakeys.ExtraKeysConstants;
import com.termux.shared.termux.extrakeys.ExtraKeysInfo;
import com.termux.shared.termux.settings.properties.TermuxPropertyConstants;

import org.json.JSONException;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class DefaultExtraKeysTest {

    private ExtraKeyButton[][] mRows;

    @Before
    public void parseDefault() throws JSONException {
        mRows = new ExtraKeysInfo(TermuxPropertyConstants.DEFAULT_IVALUE_EXTRA_KEYS,
            TermuxPropertyConstants.DEFAULT_IVALUE_EXTRA_KEYS_STYLE, ExtraKeysConstants.CONTROL_CHARS_ALIASES).getMatrix();
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void defaultKeysAreThreeFullRows() {
        Assert.assertEquals(3, mRows.length);
        for (ExtraKeyButton[] row : mRows) Assert.assertEquals(7, row.length);
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void upstreamRowsAreUnchanged() {
        assertKeys(mRows[0], "ESC", "/", "-", "HOME", "UP", "END", "PGUP");
        assertKeys(mRows[1], "TAB", "CTRL", "ALT", "LEFT", "DOWN", "RIGHT", "PGDN");
        Assert.assertEquals("|", mRows[0][2].getPopup().getKey());
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void herdrRowSendsHerdrsDefaultShortcuts() {
        // Prefix alone, then new, previous and next tab, go to, split side by side, zoom.
        assertKeys(mRows[2], "CTRL b", "CTRL b c", "CTRL b p", "CTRL b n", "CTRL b g", "CTRL b v", "CTRL b z");

        // Help, close tab, copy mode, next pane, workspaces, split stacked, detach.
        String[] swipeUp = {"CTRL b ?", "CTRL b X", "CTRL b [", "CTRL b TAB", "CTRL b w", "CTRL b -", "CTRL b q"};
        for (int i = 0; i < swipeUp.length; i++) {
            ExtraKeyButton popup = mRows[2][i].getPopup();
            Assert.assertEquals(swipeUp[i], popup.getKey());
            Assert.assertTrue(swipeUp[i], mRows[2][i].isMacro() && popup.isMacro());
        }
    }

    private static void assertKeys(ExtraKeyButton[] row, String... keys) {
        String[] actual = new String[row.length];
        for (int i = 0; i < row.length; i++) actual[i] = row[i].getKey();
        Assert.assertArrayEquals(keys, actual);
    }

}
