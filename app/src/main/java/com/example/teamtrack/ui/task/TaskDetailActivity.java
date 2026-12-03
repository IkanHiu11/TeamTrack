package com.example.teamtrack.ui.task;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.teamtrack.R;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.ui.project.ProjectDetailActivity;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.DateUtils;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.SpinnerHelper;
import com.example.teamtrack.util.TaskProgressSyncHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Displays complete task details and enables live status/progress updates, editing, and deletion.
 */
public class TaskDetailActivity extends BaseAuthenticatedActivity {

    private String taskId;
    private TaskItem currentTask;
    private boolean isBusy = false;

    private LinearProgressIndicator progressLoading;
    private TextView tvPriority;
    private TextView tvStatusBadge;
    private TextView tvTitle;
    private TextView tvDescription;
    private TextView tvProjectName;
    private TextView tvAssignee;
    private TextView tvDeadline;
    private View rowProjectLink;

    private Spinner spinnerStatus;
    private CheckBox cbCompleted;
    private SeekBar seekBarProgress;
    private TextView tvProgressPercent;
    private MaterialButton btnUpdateProgress;
    private MaterialButton btnEditTask;
    private MaterialButton btnDeleteTask;

    private TaskProgressSyncHelper progressSyncHelper;
    private int pendingMetadataRequests = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_detail);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.taskDetailRoot), null);

        taskId = getIntent().getStringExtra(Constants.EXTRA_TASK_ID);
        if (taskId == null || taskId.trim().isEmpty()) {
            showMessage("Missing task identifier.");
            finish();
            return;
        }

        bindViews();
        SpinnerHelper.bindOptions(spinnerStatus, this, Constants.TASK_STATUSES);
        progressSyncHelper = new TaskProgressSyncHelper(
                spinnerStatus,
                cbCompleted,
                seekBarProgress,
                tvProgressPercent
        );
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadTaskDetails();
    }

    private void bindViews() {
        progressLoading = findViewById(R.id.progressTaskDetailLoading);
        tvPriority = findViewById(R.id.tvDetailTaskPriority);
        tvStatusBadge = findViewById(R.id.tvDetailTaskStatusBadge);
        tvTitle = findViewById(R.id.tvDetailTaskTitle);
        tvDescription = findViewById(R.id.tvDetailTaskDescription);
        tvProjectName = findViewById(R.id.tvDetailTaskProjectName);
        tvAssignee = findViewById(R.id.tvDetailTaskAssignee);
        tvDeadline = findViewById(R.id.tvDetailTaskDeadline);
        rowProjectLink = findViewById(R.id.rowProjectLink);

        spinnerStatus = findViewById(R.id.spinnerDetailTaskStatus);
        cbCompleted = findViewById(R.id.cbDetailTaskCompleted);
        seekBarProgress = findViewById(R.id.seekBarDetailTaskProgress);
        tvProgressPercent = findViewById(R.id.tvDetailTaskProgressPercent);
        btnUpdateProgress = findViewById(R.id.btnUpdateTaskProgress);
        btnEditTask = findViewById(R.id.btnEditTask);
        btnDeleteTask = findViewById(R.id.btnDeleteTask);
    }

    private void setupListeners() {
        ImageButton btnBack = findViewById(R.id.btnBackTaskDetail);
        btnBack.setOnClickListener(v -> finish());

        rowProjectLink.setOnClickListener(v -> {
            if (currentTask != null && !currentTask.getProjectId().isEmpty()) {
                Intent intent = new Intent(this, ProjectDetailActivity.class);
                intent.putExtra(Constants.EXTRA_PROJECT_ID, currentTask.getProjectId());
                startActivity(intent);
            }
        });

        btnUpdateProgress.setOnClickListener(v -> saveProgressUpdate());

        btnEditTask.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateEditTaskActivity.class);
            intent.putExtra(Constants.EXTRA_TASK_ID, taskId);
            startActivity(intent);
        });

        btnDeleteTask.setOnClickListener(v -> confirmDeleteTask());
    }

    private void loadTaskDetails() {
        setLoadingVisible(progressLoading, true);
        TaskRepository.getInstance().getTaskById(taskId, new DataCallback<TaskItem>() {
            @Override
            public void onSuccess(TaskItem task) {
                if (!isActivityAlive()) {
                    return;
                }
                currentTask = task;
                bindTask(task);
                loadRelatedMetadata(task);
            }

            @Override
            public void onError(String message) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingVisible(progressLoading, false);
                showMessage(message);
                finish();
            }
        });
    }

    private void bindTask(TaskItem task) {
        tvTitle.setText(task.getTitle());
        tvDescription.setText(task.getDescription().isEmpty()
                ? "No description provided." : task.getDescription());

        bindPriorityPill(task.getPriority());
        bindStatusPill(task.getStatus());

        boolean overdue = DateUtils.isOverdue(task.getDeadline(), task.getStatus());
        tvDeadline.setText(DateUtils.formatDeadlineStatus(task.getDeadline(), task.getStatus()));
        tvDeadline.setTextColor(ContextCompat.getColor(
                this,
                overdue ? R.color.error : R.color.text_primary
        ));

        progressSyncHelper.applyState(task.getStatus(), task.getProgress());
    }

    private void loadRelatedMetadata(TaskItem task) {
        pendingMetadataRequests = 2;

        ProjectRepository.getInstance().getProjectById(
                task.getProjectId(),
                new DataCallback<Project>() {
                    @Override
                    public void onSuccess(Project project) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        tvProjectName.setText(project.getProjectName());
                        onMetadataRequestFinished();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        tvProjectName.setText("Unknown Project");
                        onMetadataRequestFinished();
                    }
                }
        );

        AuthRepository.getInstance().getUserProfile(
                task.getAssignedTo(),
                new DataCallback<User>() {
                    @Override
                    public void onSuccess(User user) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        tvAssignee.setText(user.getDisplayLabel());
                        onMetadataRequestFinished();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        tvAssignee.setText("Team Member");
                        onMetadataRequestFinished();
                    }
                }
        );
    }

    private void onMetadataRequestFinished() {
        pendingMetadataRequests = Math.max(0, pendingMetadataRequests - 1);
        if (pendingMetadataRequests == 0) {
            setLoadingVisible(progressLoading, false);
        }
    }

    private void saveProgressUpdate() {
        if (currentTask == null || isBusy) {
            return;
        }
        int newProgress = progressSyncHelper.getProgress();
        String newStatus = progressSyncHelper.getStatus();

        isBusy = true;
        btnUpdateProgress.setEnabled(false);
        setLoadingVisible(progressLoading, true);

        TaskRepository.getInstance().updateTaskProgressAndStatus(
                taskId,
                newProgress,
                newStatus,
                new DataCallback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        isBusy = false;
                        if (!isActivityAlive()) {
                            return;
                        }
                        btnUpdateProgress.setEnabled(true);
                        setLoadingVisible(progressLoading, false);
                        currentTask.setProgress(newProgress);
                        currentTask.setStatus(newStatus);
                        bindTask(currentTask);
                        showMessage("Task progress updated");
                    }

                    @Override
                    public void onError(String message) {
                        isBusy = false;
                        if (!isActivityAlive()) {
                            return;
                        }
                        btnUpdateProgress.setEnabled(true);
                        setLoadingVisible(progressLoading, false);
                        showMessage(message);
                    }
                }
        );
    }

    private void confirmDeleteTask() {
        if (currentTask == null || isBusy) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Task")
                .setMessage("Delete \"" + currentTask.getTitle() + "\"? This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    isBusy = true;
                    setLoadingVisible(progressLoading, true);
                    TaskRepository.getInstance().deleteTask(taskId, new DataCallback<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            isBusy = false;
                            if (!isActivityAlive()) {
                                return;
                            }
                            setLoadingVisible(progressLoading, false);
                            showMessage("Task deleted");
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            isBusy = false;
                            if (!isActivityAlive()) {
                                return;
                            }
                            setLoadingVisible(progressLoading, false);
                            showMessage(message);
                        }
                    });
                })
                .show();
    }

    private void bindPriorityPill(String priority) {
        tvPriority.setText(priority + " Priority");
        int bgRes;
        int textRes;
        if (Constants.PRIORITY_HIGH.equalsIgnoreCase(priority)) {
            bgRes = R.color.error_container;
            textRes = R.color.error;
        } else if (Constants.PRIORITY_MEDIUM.equalsIgnoreCase(priority)) {
            bgRes = R.color.warning_container;
            textRes = R.color.warning_text;
        } else {
            bgRes = R.color.info_container;
            textRes = R.color.info;
        }
        tvPriority.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(this, bgRes))
        );
        tvPriority.setTextColor(ContextCompat.getColor(this, textRes));
    }

    private void bindStatusPill(String status) {
        tvStatusBadge.setText(status);
        int bgRes;
        int textRes;
        if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            bgRes = R.color.success_container;
            textRes = R.color.success;
        } else if (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) {
            bgRes = R.color.primary_container;
            textRes = R.color.on_primary_container;
        } else {
            bgRes = R.color.bg_surface_variant;
            textRes = R.color.text_secondary;
        }
        tvStatusBadge.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(this, bgRes))
        );
        tvStatusBadge.setTextColor(ContextCompat.getColor(this, textRes));
    }
}
