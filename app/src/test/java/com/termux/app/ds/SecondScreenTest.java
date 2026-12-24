package com.termux.app.ds;

import android.hardware.display.DeviceProductInfo;
import android.view.Display;

import org.junit.Assert;
import org.junit.Test;

public class SecondScreenTest {

    /** What {@link Display#toString()} gives an app, cut down. Newer Android versions leave the type out. */
    private static String describe(String type) {
        return "Display id 2: DisplayInfo{\"Built-in Screen#2\", displayId 2, FLAG_PRESENTATION, real 1280 x 960, state ON" +
            (type == null ? "" : ", type " + type) + "}, isValid=true";
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void panelIsBuiltInWhenItsConnectionSaysSo() {
        // As a Retroid Pocket Duo on Android 16 reports its bottom screen.
        Assert.assertTrue(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN, describe(null)));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void panelIsBuiltInByTypeWhenItsConnectionIsUnknown() {
        Assert.assertTrue(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN, describe("INTERNAL")));
        // The name for the same type before Android 11.
        Assert.assertTrue(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN, describe("BUILT_IN")));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void externalDisplayIsNotBuiltIn() {
        Assert.assertFalse(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_DIRECT, describe(null)));
        Assert.assertFalse(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_TRANSITIVE, describe(null)));
        for (String type : new String[]{"EXTERNAL", "HDMI", "WIFI", "OVERLAY", "VIRTUAL"})
            Assert.assertFalse(type, SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN, describe(type)));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void displayThatDoesNotSayWhatItIsIsNotBuiltIn() {
        Assert.assertFalse(SecondScreen.isBuiltIn(DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN, describe(null)));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void onlyAnotherScreenIsUsed() {
        Assert.assertTrue(SecondScreen.isUsable(2, Display.DEFAULT_DISPLAY));
        Assert.assertFalse(SecondScreen.isUsable(Display.DEFAULT_DISPLAY, Display.DEFAULT_DISPLAY));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void activityOnSecondScreenKeepsItsKeys() {
        Assert.assertFalse(SecondScreen.isUsable(2, 2));
        Assert.assertFalse(SecondScreen.isUsable(Display.DEFAULT_DISPLAY, 2));
    }

    // Bugs caught: 0, False positives: 0
    @Test
    public void keysHeightFollowsTheSecondScreensDensity() {
        Assert.assertEquals(150, SecondScreen.keysHeightPx(75f, 2f, 2f, 2, 1f));
        // A row that is 37.5dp on a denser top screen is still 37.5dp on the bottom one.
        Assert.assertEquals(225, SecondScreen.keysHeightPx(86.25f, 2.3f, 2f, 3, 1f));
        Assert.assertEquals(300, SecondScreen.keysHeightPx(75f, 2f, 2f, 2, 2f));
    }

}
