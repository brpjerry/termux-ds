package com.termux.app.ds;

import android.app.Activity;
import android.content.Context;
import android.hardware.display.DeviceProductInfo;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;

import androidx.annotation.Nullable;

/** Finds the bottom screen of a dual-screen handheld. */
final class SecondScreen {

    private SecondScreen() {}

    /**
     * The second built-in screen, which may be off, or {@code null} if there is none or the activity
     * itself is not on the main screen.
     */
    @Nullable
    static Display find(Activity activity) {
        DisplayManager displayManager = (DisplayManager) activity.getSystemService(Context.DISPLAY_SERVICE);
        int activityDisplayId = activity.getWindowManager().getDefaultDisplay().getDisplayId();
        for (Display display : displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (isUsable(display.getDisplayId(), activityDisplayId) &&
                isBuiltIn(getConnectionToSinkType(display), display.toString()))
                return display;
        }
        return null;
    }

    static boolean isUsable(int displayId, int activityDisplayId) {
        return activityDisplayId == Display.DEFAULT_DISPLAY && displayId != Display.DEFAULT_DISPLAY;
    }

    /**
     * Tells a built-in panel from a TV or monitor.
     *
     * @param connectionToSinkType One of the {@link DeviceProductInfo} constants.
     * @param description The display's {@link Display#toString()}, for when the connection is unknown.
     *                    Before Android 12 it is the only public place that names the display's type.
     */
    static boolean isBuiltIn(int connectionToSinkType, String description) {
        if (connectionToSinkType != DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN)
            return connectionToSinkType == DeviceProductInfo.CONNECTION_TO_SINK_BUILT_IN;
        return description.contains(", type INTERNAL") || description.contains(", type BUILT_IN");
    }

    private static int getConnectionToSinkType(Display display) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            DeviceProductInfo info = display.getDeviceProductInfo();
            if (info != null) return info.getConnectionToSinkType();
        }
        return DeviceProductInfo.CONNECTION_TO_SINK_UNKNOWN;
    }

    /**
     * Height for the keys on the second screen, with rows the same size in dp as in the normal key bar.
     *
     * @param rowHeightPx The height of a row in the normal key bar, in pixels.
     * @param keyBarDensity The density that height was computed for.
     * @param scale The {@code terminal-toolbar-height} property.
     */
    static int keysHeightPx(float rowHeightPx, float keyBarDensity, float secondScreenDensity, int rows, float scale) {
        return Math.round(rowHeightPx / keyBarDensity * secondScreenDensity * rows * scale);
    }

}
