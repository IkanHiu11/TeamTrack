package com.example.teamtrack.util;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;

import com.example.teamtrack.MainActivity;
import com.example.teamtrack.R;
import com.example.teamtrack.ui.profile.ProfileActivity;
import com.example.teamtrack.ui.project.ProjectsActivity;
import com.example.teamtrack.ui.task.MyTasksActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Coordinates top-level tab navigation across Home, Projects, My Tasks, and Profile.
 */
public final class BottomNavHelper {

    private BottomNavHelper() {
    }

    public static void setup(Activity activity, BottomNavigationView bottomNav, int selectedItemId) {
        syncSelection(bottomNav, selectedItemId);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == selectedItemId) {
                return true;
            }

            Class<?> targetActivity = null;
            if (id == R.id.nav_home) {
                targetActivity = MainActivity.class;
            } else if (id == R.id.nav_projects) {
                targetActivity = ProjectsActivity.class;
            } else if (id == R.id.nav_tasks) {
                targetActivity = MyTasksActivity.class;
            } else if (id == R.id.nav_profile) {
                targetActivity = ProfileActivity.class;
            }

            if (targetActivity == null) {
                return false;
            }

            Intent intent = new Intent(activity, targetActivity);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
            disableTransition(activity);
            if (!(activity instanceof MainActivity)) {
                activity.finish();
            }
            return true;
        });
    }

    public static void syncSelection(BottomNavigationView bottomNav, int itemId) {
        if (bottomNav != null && bottomNav.getMenu().findItem(itemId) != null) {
            bottomNav.getMenu().findItem(itemId).setChecked(true);
        }
    }

    @SuppressWarnings("deprecation")
    private static void disableTransition(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0);
        } else {
            activity.overridePendingTransition(0, 0);
        }
    }
}
