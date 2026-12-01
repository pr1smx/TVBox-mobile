package com.fongmi.android.tv.utils;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Surface;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.util.Consumer;
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter;
import androidx.window.layout.DisplayFeature;
import androidx.window.layout.FoldingFeature;
import androidx.window.layout.WindowInfoTracker;
import androidx.window.layout.WindowLayoutInfo;

import java.util.Objects;

public final class FoldableHelper {

    private static final String TAG = "FoldableHelper";
    private static final String KEY_OPLUS_ANGLE = "oplus_system_folding_angle";
    private static final String KEY_OPLUS_ANGLE_ALT = "system_folding_angle_for_oplus";
    private static final String KEY_OPLUS_MODE = "oplus_system_folding_mode";
    private static final String KEY_DISPLAY_FEATURES = "display_features";
    private static final int TABLETOP_MIN_ANGLE = 40;
    private static final int TABLETOP_MAX_ANGLE = 155;

    public interface Listener {
        void onFoldStateChanged(@NonNull FoldState state);
    }

    public static final class FoldState {
        public static final FoldState FLAT = new FoldState(false, false, false, new Rect());

        private final boolean halfOpened;
        private final boolean horizontalHinge;
        private final boolean separating;
        private final Rect bounds;

        public FoldState(boolean halfOpened, boolean horizontalHinge, boolean separating, @NonNull Rect bounds) {
            this.halfOpened = halfOpened;
            this.horizontalHinge = horizontalHinge;
            this.separating = separating;
            this.bounds = new Rect(bounds);
        }

        public boolean isHalfOpened() {
            return halfOpened;
        }

        public boolean isTabletop() {
            return halfOpened && horizontalHinge;
        }

        public boolean isBook() {
            return halfOpened && !horizontalHinge;
        }

        public boolean isSeparating() {
            return separating;
        }

        @NonNull
        public Rect getBounds() {
            return new Rect(bounds);
        }

        public int getHingeHeight() {
            return Math.max(0, bounds.height());
        }

        public int getTopHeight(@NonNull View rootView) {
            int rootHeight = rootView.getHeight();
            if (rootHeight <= 0) rootHeight = ResUtil.getScreenHeight(rootView.getContext());
            int[] loc = new int[2];
            rootView.getLocationInWindow(loc);
            int top = bounds.top - loc[1];
            if (top <= 0 || top >= rootHeight) return rootHeight / 2;
            return top;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof FoldState other)) return false;
            return halfOpened == other.halfOpened
                    && horizontalHinge == other.horizontalHinge
                    && separating == other.separating
                    && Objects.equals(bounds, other.bounds);
        }

        @Override
        public int hashCode() {
            return Objects.hash(halfOpened, horizontalHinge, separating, bounds);
        }

        @NonNull
        @Override
        public String toString() {
            return "FoldState{half=" + halfOpened + ", horiz=" + horizontalHinge + ", sep=" + separating + ", bounds=" + bounds + "}";
        }
    }

    private final Activity activity;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final WindowInfoTrackerCallbackAdapter adapter;
    private final Consumer<WindowLayoutInfo> consumer = this::onWindowLayoutInfo;
    private final ContentObserver oplusObserver = new ContentObserver(mainHandler) {
        @Override
        public void onChange(boolean selfChange) {
            evaluateCombinedState();
        }
    };

    private FoldState wmState = FoldState.FLAT;
    private FoldState currentState = FoldState.FLAT;
    private boolean started;

    public FoldableHelper(@NonNull Activity activity, @NonNull Listener listener) {
        this.activity = activity;
        this.listener = listener;
        this.adapter = new WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(activity));
    }

    public void start() {
        if (started) return;
        started = true;
        try {
            adapter.addWindowLayoutInfoListener(activity, ContextCompat.getMainExecutor(activity), consumer);
        } catch (Throwable t) {
            Log.w(TAG, "WindowInfoTracker listener failed, relying on Oplus fallback", t);
        }
        registerOplusObserver();
        evaluateCombinedState();
    }

    public void stop() {
        if (!started) return;
        started = false;
        try {
            adapter.removeWindowLayoutInfoListener(consumer);
        } catch (Throwable ignored) {
        }
        unregisterOplusObserver();
    }

    public void refresh() {
        if (started) evaluateCombinedState();
    }

    @NonNull
    public FoldState getState() {
        return currentState;
    }

    private void registerOplusObserver() {
        try {
            ContentResolver cr = activity.getContentResolver();
            Uri u1 = Settings.Global.getUriFor(KEY_OPLUS_ANGLE);
            Uri u2 = Settings.Global.getUriFor(KEY_OPLUS_ANGLE_ALT);
            Uri u3 = Settings.Global.getUriFor(KEY_OPLUS_MODE);
            if (u1 != null) cr.registerContentObserver(u1, false, oplusObserver);
            if (u2 != null) cr.registerContentObserver(u2, false, oplusObserver);
            if (u3 != null) cr.registerContentObserver(u3, false, oplusObserver);
        } catch (Throwable t) {
            Log.w(TAG, "Oplus observer register failed", t);
        }
    }

    private void unregisterOplusObserver() {
        try {
            activity.getContentResolver().unregisterContentObserver(oplusObserver);
        } catch (Throwable ignored) {
        }
    }

    private void onWindowLayoutInfo(@NonNull WindowLayoutInfo info) {
        wmState = extractWmState(info);
        Log.i(TAG, "WindowLayoutInfo -> " + wmState);
        evaluateCombinedState();
    }

    private void evaluateCombinedState() {
        FoldState next = wmState.isHalfOpened() ? wmState : readOplusFoldState();
        if (!next.equals(currentState)) {
            Log.i(TAG, "FoldState changed: " + currentState + " -> " + next);
            currentState = next;
            listener.onFoldStateChanged(next);
        }
    }

    @NonNull
    private FoldState extractWmState(@Nullable WindowLayoutInfo info) {
        if (info == null) return FoldState.FLAT;
        for (DisplayFeature feature : info.getDisplayFeatures()) {
            if (feature instanceof FoldingFeature fold) {
                boolean half = fold.getState() == FoldingFeature.State.HALF_OPENED;
                boolean horizontal = fold.getOrientation() == FoldingFeature.Orientation.HORIZONTAL;
                return new FoldState(half, horizontal, fold.isSeparating(), fold.getBounds());
            }
        }
        return FoldState.FLAT;
    }

    @NonNull
    private FoldState readOplusFoldState() {
        try {
            ContentResolver cr = activity.getContentResolver();
            int mode = Settings.Global.getInt(cr, KEY_OPLUS_MODE, -1);
            if (mode == 0) return FoldState.FLAT;
            int angle = Settings.Global.getInt(cr, KEY_OPLUS_ANGLE, -1);
            if (angle < 0) angle = Settings.Global.getInt(cr, KEY_OPLUS_ANGLE_ALT, -1);
            if (angle < TABLETOP_MIN_ANGLE || angle > TABLETOP_MAX_ANGLE) {
                return FoldState.FLAT;
            }
            boolean horizontalHinge = isHorizontalHingeNow();
            int winWidth = ResUtil.getScreenWidth(activity);
            int winHeight = ResUtil.getScreenHeight(activity);
            Rect bounds = horizontalHinge
                    ? new Rect(0, winHeight / 2, winWidth, winHeight / 2)
                    : new Rect(winWidth / 2, 0, winWidth / 2, winHeight);
            Log.i(TAG, "Oplus fold detected: mode=" + mode + " angle=" + angle + " horizontalHinge=" + horizontalHinge + " bounds=" + bounds);
            return new FoldState(true, horizontalHinge, true, bounds);
        } catch (Throwable t) {
            return FoldState.FLAT;
        }
    }

    private boolean isHorizontalHingeNow() {
        int rotation = ResUtil.getDisplay(activity).getRotation();
        boolean naturalHingeVertical = isNaturalHingeVertical();
        boolean rotated90or270 = (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270);
        return naturalHingeVertical ? rotated90or270 : !rotated90or270;
    }

    private boolean isNaturalHingeVertical() {
        try {
            String features = Settings.Global.getString(activity.getContentResolver(), KEY_DISPLAY_FEATURES);
            if (features != null && features.contains("[") && features.contains("]")) {
                int start = features.indexOf('[') + 1;
                int end = features.indexOf(']', start);
                if (start > 0 && end > start) {
                    String[] parts = features.substring(start, end).split(",");
                    if (parts.length == 4) {
                        int left = Integer.parseInt(parts[0].trim());
                        int top = Integer.parseInt(parts[1].trim());
                        int right = Integer.parseInt(parts[2].trim());
                        int bottom = Integer.parseInt(parts[3].trim());
                        return (bottom - top) >= (right - left);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean isOplusInnerScreen(@NonNull Context context) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), KEY_OPLUS_MODE, -1) == 1;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isLargeScreen(@NonNull Context context) {
        if (isOplusInnerScreen(context)) return true;
        Configuration config = context.getResources().getConfiguration();
        return config.smallestScreenWidthDp >= 600 || config.screenWidthDp >= 600;
    }

    public static boolean isNearSquareLargeScreen(@NonNull Context context) {
        if (isOplusInnerScreen(context)) return true;
        Configuration config = context.getResources().getConfiguration();
        if (config.smallestScreenWidthDp < 600) return false;
        int w = Math.max(1, config.screenWidthDp);
        int h = Math.max(1, config.screenHeightDp);
        float ratio = (float) Math.max(w, h) / Math.min(w, h);
        return ratio <= 1.3f;
    }
}
