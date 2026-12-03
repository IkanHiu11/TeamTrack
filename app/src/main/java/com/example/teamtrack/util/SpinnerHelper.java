package com.example.teamtrack.util;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Spinner;

import com.example.teamtrack.R;

import java.util.List;

/**
 * Configures {@link Spinner} controls with TeamTrack's Material 3 typography and dropdown layouts.
 */
public final class SpinnerHelper {

    private SpinnerHelper() {
    }

    public static void bindOptions(Spinner spinner, Context context, String[] options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                context,
                R.layout.item_spinner_selected,
                options
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinner.setAdapter(adapter);
    }

    public static void bindOptions(Spinner spinner, Context context, List<String> options) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                context,
                R.layout.item_spinner_selected,
                options
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinner.setAdapter(adapter);
    }

    public static void selectValue(Spinner spinner, String value) {
        if (value == null || spinner.getAdapter() == null) {
            return;
        }
        for (int i = 0; i < spinner.getAdapter().getCount(); i++) {
            Object item = spinner.getAdapter().getItem(i);
            if (item != null && value.equalsIgnoreCase(item.toString())) {
                spinner.setSelection(i, false);
                return;
            }
        }
    }
}
