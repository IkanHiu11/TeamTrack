package com.example.teamtrack.util;

import android.app.Activity;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Configures edge-to-edge system bar insets without double-padding bottom navigation bars.
 */
public final class EdgeToEdgeHelper {

    private EdgeToEdgeHelper() {
    }

    public static void setup(Activity activity, View rootView, @Nullable View bottomNavView) {
        WindowCompat.enableEdgeToEdge(activity.getWindow());
        final int initialTop = rootView.getPaddingTop();
        final int initialBottom = rootView.getPaddingBottom();
        final int initialLeft = rootView.getPaddingLeft();
        final int initialRight = rootView.getPaddingRight();

        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            int bottomPad = bottomNavView != null ? initialBottom : initialBottom + bars.bottom;
            v.setPadding(
                    initialLeft + bars.left,
                    initialTop + bars.top,
                    initialRight + bars.right,
                    bottomPad
            );
            return windowInsets;
        });
    }
}
