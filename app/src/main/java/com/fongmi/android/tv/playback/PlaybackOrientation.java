package com.fongmi.android.tv.playback;

import android.content.Context;
import android.content.pm.ActivityInfo;

import com.fongmi.android.tv.utils.ResUtil;

public final class PlaybackOrientation {

    public static int getScreenOrientation(Context context) {
        return ActivityInfo.SCREEN_ORIENTATION_LOCKED;
    }

    public static int getRotateOrientation(Context context) {
        if (ResUtil.isLand(context)) return ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
    }

    public static int getEnterFullscreenOrientation(boolean portraitVideo) {
        return getEnterFullscreenOrientation(portraitVideo, false);
    }

    public static int getEnterFullscreenOrientation(boolean portraitVideo, boolean largeScreen) {
        if (largeScreen) return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
        if (portraitVideo) return ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
    }

    public static int getExitFullscreenOrientation(boolean portMode) {
        if (portMode) return ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
    }

    public static int getLockOrientation(Context context, boolean lock, boolean rotate) {
        if (lock) return getScreenOrientation(context);
        return getPlayerOrientation(context, rotate);
    }

    public static int getLockOrientation(Context context, boolean lock, boolean rotate, boolean allowFullUser) {
        if (lock) return getScreenOrientation(context);
        if (!rotate && allowFullUser) return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
        return getPlayerOrientation(context, rotate);
    }

    public static int getPortAutoRotateOrientation() {
        return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
    }

    public static int getLandAutoRotateOrientation() {
        return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
    }

    public static int getPortraitVideoSizeOrientation() {
        return ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
    }

    public static int getLandscapeVideoSizeOrientation() {
        return ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE;
    }

    public static int getPlayerOrientation(Context context, boolean rotate) {
        if (ResUtil.isPad(context)) return ActivityInfo.SCREEN_ORIENTATION_FULL_USER;
        if (rotate || !ResUtil.isLand(context)) return ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT;
        return ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
    }
}
