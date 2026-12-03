package com.example.teamtrack.ui.task;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.DateUtils;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.SpinnerHelper;
import com.example.teamtrack.util.TaskProgressSyncHelper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/**
 * Allows creating or editing a task with project, member assignment, priority, deadline, and progress.
 */
public class CreateEditTaskActivity extends BaseAuthenticatedActivity {

    private TextView tvFormTitle;
    private TextInputLayout tilTitle;
    private TextInputLayout tilDescription;
    private TextInputEditText etTitle;
    private TextInputEditText etDescription;
    private Spinner spinnerProject;
    private Spinner spinnerMember;
    private Spinner spinnerPriority;
    private Spinner spinnerStatus;
    private MaterialButton btnPickDeadline;
    private CheckBox cbCompleted;
    private SeekBar seekBarProgress;
    private TextView tvProgressPercent;
    private MaterialButton btnSaveTask;
    private ProgressBar progressSave;

    private TaskProgressSyncHelper progressSyncHelper;

    private String editingTaskId;
    private String preselectedProjectId;
    private TaskItem editingTask;
    private Timestamp selectedDeadline;
    private boolean isSubmitting = false;

    private final List<Project> projects = new ArrayList<>();
    private final List<User> currentMembers = new ArrayList<>();
    private String pendingAssignedMemberUid;
    private String loadedMemberProjectId;
    private boolean suppressProjectSpinnerCallback = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_edit_task);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.createTaskRoot), null);

        editingTaskId = getIntent().getStringExtra(Constants.EXTRA_TASK_ID);
        preselectedProjectId = getIntent().getStringExtra(Constants.EXTRA_PROJECT_ID);

        bindViews();
        setupStaticSpinners();
        setupListeners();
        loadInitialData();
    }

    private void bindViews() {
        tvFormTitle = findViewById(R.id.tvTaskFormTitle);
        tilTitle = findViewById(R.id.tilTaskTitle);
        tilDescription = findViewById(R.id.tilTaskDescription);
        etTitle = findViewById(R.id.etTaskTitle);
        etDescription = findViewById(R.id.etTaskDescription);
        spinnerProject = findViewById(R.id.spinnerTaskProject);
        spinnerMember = findViewById(R.id.spinnerAssignedMember);
        spinnerPriority = findViewById(R.id.spinnerTaskPriority);
        spinnerStatus = findViewById(R.id.spinnerTaskStatus);
        btnPickDeadline = findViewById(R.id.btnPickDeadline);
        cbCompleted = findViewById(R.id.cbTaskFormCompleted);
        seekBarProgress = findViewById(R.id.seekBarTaskFormProgress);
        tvProgressPercent = findViewById(R.id.tvTaskFormProgressPercent);
        btnSaveTask = findViewById(R.id.btnSaveTask);
        progressSave = findViewById(R.id.progressSaveTask);

        progressSyncHelper = new TaskProgressSyncHelper(
                spinnerStatus,
                cbCompleted,
                seekBarProgress,
                tvProgressPercent
        );
    }

    private void setupStaticSpinners() {
        SpinnerHelper.bindOptions(spinnerPriority, this, Constants.TASK_PRIORITIES);
        SpinnerHelper.selectValue(spinnerPriority, Constants.PRIORITY_MEDIUM);

        SpinnerHelper.bindOptions(spinnerStatus, this, Constants.TASK_STATUSES);
        progressSyncHelper.applyState(Constants.STATUS_TODO, 0);

        selectedDeadline = DateUtils.defaultDeadlineTimestamp();
        btnPickDeadline.setText("Deadline: " + DateUtils.formatFullDate(selectedDeadline));
    }

    private void setupListeners() {
        ImageButton btnBack = findViewById(R.id.btnBackTaskForm);
        btnBack.setOnClickListener(v -> finish());

        btnPickDeadline.setOnClickListener(v -> showDatePicker());
        btnSaveTask.setOnClickListener(v -> saveTask());

        spinnerProject.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressProjectSpinnerCallback) {
                    suppressProjectSpinnerCallback = false;
                    return;
                }
                if (position >= 0 && position < projects.size()) {
                    Project selected = projects.get(position);
                    if (!selected.getId().equals(loadedMemberProjectId)) {
                        loadMembersForProject(selected);
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void loadInitialData() {
        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }
        boolean isEditMode = editingTaskId != null && !editingTaskId.trim().isEmpty();
        tvFormTitle.setText(isEditMode ? R.string.edit_task_title : R.string.create_task_title);
        btnSaveTask.setText(isEditMode ? R.string.btn_update_task : R.string.btn_save_task);

        setLoadingState(true);
        ProjectRepository.getInstance().getUserProjects(uid, new DataCallback<List<Project>>() {
            @Override
            public void onSuccess(List<Project> fetchedProjects) {
                if (!isActivityAlive()) {
                    return;
                }
                projects.clear();
                projects.addAll(fetchedProjects);

                if (projects.isEmpty()) {
                    setLoadingState(false);
                    showMessage("Please create a project first.");
                    finish();
                    return;
                }

                List<String> projectNames = new ArrayList<>();
                for (Project p : projects) {
                    projectNames.add(p.getProjectName());
                }
                suppressProjectSpinnerCallback = true;
                SpinnerHelper.bindOptions(spinnerProject, CreateEditTaskActivity.this, projectNames);

                if (isEditMode) {
                    loadEditingTask();
                } else {
                    setLoadingState(false);
                    pendingAssignedMemberUid = uid;
                    selectProjectById(preselectedProjectId, false);
                }
            }

            @Override
            public void onError(String message) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingState(false);
                showMessage(message);
                finish();
            }
        });
    }

    private void loadEditingTask() {
        TaskRepository.getInstance().getTaskById(editingTaskId, new DataCallback<TaskItem>() {
            @Override
            public void onSuccess(TaskItem task) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingState(false);
                editingTask = task;

                etTitle.setText(task.getTitle());
                etDescription.setText(task.getDescription());
                SpinnerHelper.selectValue(spinnerPriority, task.getPriority());
                progressSyncHelper.applyState(task.getStatus(), task.getProgress());

                if (task.getDeadline() != null) {
                    selectedDeadline = task.getDeadline();
                    btnPickDeadline.setText("Deadline: " + DateUtils.formatFullDate(selectedDeadline));
                }

                pendingAssignedMemberUid = task.getAssignedTo();
                selectProjectById(task.getProjectId(), true);
            }

            @Override
            public void onError(String message) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingState(false);
                showMessage(message);
                finish();
            }
        });
    }

    private void selectProjectById(String targetProjectId, boolean requireMatch) {
        int index = -1;
        if (targetProjectId != null) {
            for (int i = 0; i < projects.size(); i++) {
                if (targetProjectId.equals(projects.get(i).getId())) {
                    index = i;
                    break;
                }
            }
        }
        if (index < 0) {
            if (requireMatch) {
                showMessage("You no longer have access to this task's project.");
                finish();
                return;
            }
            index = 0;
        }
        suppressProjectSpinnerCallback = true;
        spinnerProject.setSelection(index, false);
        loadMembersForProject(projects.get(index));
    }

    private void loadMembersForProject(Project project) {
        final String requestedProjectId = project.getId();
        loadedMemberProjectId = requestedProjectId;

        AuthRepository.getInstance().getUsersByIds(
                project.getMemberIds(),
                new DataCallback<Map<String, User>>() {
                    @Override
                    public void onSuccess(Map<String, User> userMap) {
                        if (!isActivityAlive() || !requestedProjectId.equals(loadedMemberProjectId)) {
                            return;
                        }
                        currentMembers.clear();
                        List<String> labels = new ArrayList<>();
                        for (String memberId : project.getMemberIds()) {
                            User user = userMap.get(memberId);
                            if (user == null) {
                                user = new User(memberId, "Team Member", "", "", null);
                            }
                            currentMembers.add(user);
                            labels.add(user.getDisplayLabel());
                        }
                        if (currentMembers.isEmpty()) {
                            labels.add("Project Owner");
                        }
                        SpinnerHelper.bindOptions(
                                spinnerMember,
                                CreateEditTaskActivity.this,
                                labels
                        );
                        if (pendingAssignedMemberUid != null) {
                            for (int i = 0; i < currentMembers.size(); i++) {
                                if (pendingAssignedMemberUid.equals(currentMembers.get(i).getUid())) {
                                    spinnerMember.setSelection(i, false);
                                    break;
                                }
                            }
                            pendingAssignedMemberUid = null;
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        showMessage(message);
                    }
                }
        );
    }

    private void showDatePicker() {
        Calendar cal = Calendar.getInstance();
        if (selectedDeadline != null) {
            cal.setTime(selectedDeadline.toDate());
        }
        DatePickerDialog picker = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDeadline = DateUtils.createEndOfDayTimestamp(year, month, dayOfMonth);
                    btnPickDeadline.setText("Deadline: " + DateUtils.formatFullDate(selectedDeadline));
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        picker.show();
    }

    private void saveTask() {
        if (isSubmitting) {
            return;
        }
        tilTitle.setError(null);
        tilDescription.setError(null);

        String title = etTitle.getText() != null ? etTitle.getText().toString().trim() : "";
        String description = etDescription.getText() != null
                ? etDescription.getText().toString().trim() : "";

        boolean valid = true;
        if (ValidationUtils.isBlank(title)) {
            tilTitle.setError("Task title is required");
            valid = false;
        }
        if (ValidationUtils.isBlank(description)) {
            tilDescription.setError("Task description is required");
            valid = false;
        }
        if (projects.isEmpty()) {
            showMessage("No project selected.");
            valid = false;
        }
        if (!valid) {
            return;
        }

        int projectPos = spinnerProject.getSelectedItemPosition();
        Project selectedProject = projects.get(Math.max(0, Math.min(projectPos, projects.size() - 1)));

        String assignedUid;
        int memberPos = spinnerMember.getSelectedItemPosition();
        if (!currentMembers.isEmpty() && memberPos >= 0 && memberPos < currentMembers.size()) {
            assignedUid = currentMembers.get(memberPos).getUid();
        } else {
            assignedUid = selectedProject.getOwnerId();
        }

        String priority = spinnerPriority.getSelectedItem() != null
                ? spinnerPriority.getSelectedItem().toString()
                : Constants.PRIORITY_MEDIUM;
        String status = progressSyncHelper.getStatus();
        int progress = progressSyncHelper.getProgress();

        TaskItem taskPayload = editingTask != null ? editingTask : new TaskItem();
        taskPayload.setTitle(title);
        taskPayload.setDescription(description);
        taskPayload.setProjectId(selectedProject.getId());
        taskPayload.setAssignedTo(assignedUid);
        taskPayload.setPriority(priority);
        taskPayload.setStatus(status);
        taskPayload.setProgress(progress);
        taskPayload.setDeadline(selectedDeadline);

        setLoadingState(true);
        if (editingTask != null) {
            TaskRepository.getInstance().updateTask(taskPayload, new DataCallback<Void>() {
                @Override
                public void onSuccess(Void unused) {
                    if (!isActivityAlive()) {
                        return;
                    }
                    setLoadingState(false);
                    showMessage("Task updated");
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (!isActivityAlive()) {
                        return;
                    }
                    setLoadingState(false);
                    showMessage(message);
                }
            });
        } else {
            TaskRepository.getInstance().createTask(taskPayload, new DataCallback<String>() {
                @Override
                public void onSuccess(String taskId) {
                    if (!isActivityAlive()) {
                        return;
                    }
                    setLoadingState(false);
                    showMessage("Task created");
                    finish();
                }

                @Override
                public void onError(String message) {
                    if (!isActivityAlive()) {
                        return;
                    }
                    setLoadingState(false);
                    showMessage(message);
                }
            });
        }
    }

    private void setLoadingState(boolean loading) {
        isSubmitting = loading;
        btnSaveTask.setEnabled(!loading);
        progressSave.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
