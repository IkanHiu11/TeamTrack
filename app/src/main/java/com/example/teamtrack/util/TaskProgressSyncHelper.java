package com.example.teamtrack.util;

import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

/**
 * Synchronizes task status {@link Spinner}, completion {@link CheckBox}, and progress {@link SeekBar}
 * consistently across task creation and task detail screens.
 */
public final class TaskProgressSyncHelper {

    private final Spinner statusSpinner;
    private final CheckBox completedCheckBox;
    private final SeekBar progressSeekBar;
    private final TextView progressPercentView;
    private boolean isSyncing = false;

    public TaskProgressSyncHelper(
            Spinner statusSpinner,
            CheckBox completedCheckBox,
            SeekBar progressSeekBar,
            TextView progressPercentView
    ) {
        this.statusSpinner = statusSpinner;
        this.completedCheckBox = completedCheckBox;
        this.progressSeekBar = progressSeekBar;
        this.progressPercentView = progressPercentView;
        attachListeners();
    }

    public void applyState(String status, int progress) {
        isSyncing = true;
        int clamped = ValidationUtils.clampProgress(progress);
        boolean isCompleted = Constants.STATUS_COMPLETED.equalsIgnoreCase(status) || clamped >= 100;
        if (isCompleted) {
            clamped = 100;
            status = Constants.STATUS_COMPLETED;
        }
        completedCheckBox.setChecked(isCompleted);
        progressSeekBar.setProgress(clamped);
        progressSeekBar.setEnabled(!isCompleted);
        progressPercentView.setText(clamped + "%");
        SpinnerHelper.selectValue(statusSpinner, status);
        isSyncing = false;
    }

    public int getProgress() {
        return completedCheckBox.isChecked() ? 100 : progressSeekBar.getProgress();
    }

    public String getStatus() {
        if (completedCheckBox.isChecked()) {
            return Constants.STATUS_COMPLETED;
        }
        Object selected = statusSpinner.getSelectedItem();
        return selected != null ? selected.toString() : Constants.STATUS_TODO;
    }

    private void attachListeners() {
        completedCheckBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isSyncing) {
                return;
            }
            if (isChecked) {
                applyState(Constants.STATUS_COMPLETED, 100);
            } else {
                int current = progressSeekBar.getProgress();
                int nextProgress = current >= 100 ? 50 : current;
                String nextStatus = ProgressUtils.resolveStatusFromProgress(nextProgress, false);
                applyState(nextStatus, nextProgress);
            }
        });

        progressSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                progressPercentView.setText(progress + "%");
                if (!fromUser || isSyncing) {
                    return;
                }
                String resolvedStatus = ProgressUtils.resolveStatusFromProgress(progress, false);
                isSyncing = true;
                boolean completed = progress >= 100;
                completedCheckBox.setChecked(completed);
                progressSeekBar.setEnabled(!completed);
                SpinnerHelper.selectValue(statusSpinner, resolvedStatus);
                isSyncing = false;
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        statusSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (isSyncing) {
                    return;
                }
                Object item = parent.getItemAtPosition(position);
                String selectedStatus = item != null ? item.toString() : Constants.STATUS_TODO;
                int resolvedProgress = ProgressUtils.resolveProgressForStatus(
                        selectedStatus,
                        progressSeekBar.getProgress()
                );
                applyState(selectedStatus, resolvedProgress);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }
}
