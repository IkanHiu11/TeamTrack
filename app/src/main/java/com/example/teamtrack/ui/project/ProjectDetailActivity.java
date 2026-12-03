package com.example.teamtrack.ui.project;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.adapter.MemberAdapter;
import com.example.teamtrack.adapter.TaskAdapter;
import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.ui.task.CreateEditTaskActivity;
import com.example.teamtrack.ui.task.TaskDetailActivity;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.DateUtils;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ProgressUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Displays a project's overview, progress, team members, and associated tasks.
 */
public class ProjectDetailActivity extends BaseAuthenticatedActivity {

    private String projectId;
    private Project currentProject;
    private final List<TaskItem> projectTasks = new ArrayList<>();
    private final Map<String, User> memberMap = new HashMap<>();
    private final Set<String> inFlightTaskIds = new HashSet<>();

    private LinearProgressIndicator progressLoading;
    private TextView tvCategory;
    private TextView tvCreatedDate;
    private TextView tvProjectName;
    private TextView tvDescription;
    private TextView tvTaskSummary;
    private TextView tvProgressPercent;
    private LinearProgressIndicator progressProject;
    private TextView tvMembersHeader;
    private TextView tvTasksHeader;
    private MaterialButton btnEditProject;
    private MaterialButton btnDeleteProject;
    private MaterialButton btnAddMember;
    private MaterialButton btnAddTask;
    private RecyclerView rvMembers;
    private RecyclerView rvTasks;
    private MaterialCardView cardEmptyTasks;

    private MemberAdapter memberAdapter;
    private TaskAdapter taskAdapter;
    private boolean isActionBusy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_project_detail);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.projectDetailRoot), null);

        projectId = getIntent().getStringExtra(Constants.EXTRA_PROJECT_ID);
        if (projectId == null || projectId.trim().isEmpty()) {
            showMessage("Missing project identifier.");
            finish();
            return;
        }

        bindViews();
        setupRecyclerViews();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProjectDetails();
    }

    private void bindViews() {
        progressLoading = findViewById(R.id.progressProjectDetailLoading);
        tvCategory = findViewById(R.id.tvDetailCategory);
        tvCreatedDate = findViewById(R.id.tvDetailCreatedDate);
        tvProjectName = findViewById(R.id.tvDetailProjectName);
        tvDescription = findViewById(R.id.tvDetailDescription);
        tvTaskSummary = findViewById(R.id.tvDetailTaskSummary);
        tvProgressPercent = findViewById(R.id.tvDetailProgressPercent);
        progressProject = findViewById(R.id.progressDetailProject);
        tvMembersHeader = findViewById(R.id.tvMembersHeader);
        tvTasksHeader = findViewById(R.id.tvTasksHeader);
        btnEditProject = findViewById(R.id.btnEditProject);
        btnDeleteProject = findViewById(R.id.btnDeleteProject);
        btnAddMember = findViewById(R.id.btnAddMember);
        btnAddTask = findViewById(R.id.btnAddProjectTask);
        rvMembers = findViewById(R.id.rvProjectMembers);
        rvTasks = findViewById(R.id.rvProjectTasks);
        cardEmptyTasks = findViewById(R.id.cardEmptyProjectTasks);
    }

    private void setupRecyclerViews() {
        memberAdapter = new MemberAdapter(this::confirmRemoveMember);
        rvMembers.setLayoutManager(new LinearLayoutManager(this));
        rvMembers.setAdapter(memberAdapter);

        taskAdapter = new TaskAdapter(false, new TaskAdapter.TaskActionListener() {
            @Override
            public void onTaskClick(TaskItem task) {
                Intent intent = new Intent(ProjectDetailActivity.this, TaskDetailActivity.class);
                intent.putExtra(Constants.EXTRA_TASK_ID, task.getId());
                startActivity(intent);
            }

            @Override
            public void onTaskCompletionToggled(TaskItem task, boolean isCompleted) {
                toggleTaskCompletion(task, isCompleted);
            }
        });
        rvTasks.setLayoutManager(new LinearLayoutManager(this));
        rvTasks.setAdapter(taskAdapter);
    }

    private void setupListeners() {
        ImageButton btnBack = findViewById(R.id.btnBackProjectDetail);
        btnBack.setOnClickListener(v -> finish());

        ImageButton btnRefresh = findViewById(R.id.btnRefreshProjectDetail);
        btnRefresh.setOnClickListener(v -> loadProjectDetails());

        btnEditProject.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateEditProjectActivity.class);
            intent.putExtra(Constants.EXTRA_PROJECT_ID, projectId);
            startActivity(intent);
        });

        btnDeleteProject.setOnClickListener(v -> confirmDeleteProject());
        btnAddMember.setOnClickListener(v -> showAddMemberDialog());

        btnAddTask.setOnClickListener(v -> {
            Intent intent = new Intent(this, CreateEditTaskActivity.class);
            intent.putExtra(Constants.EXTRA_PROJECT_ID, projectId);
            startActivity(intent);
        });
    }

    private void loadProjectDetails() {
        setLoadingVisible(progressLoading, true);
        ProjectRepository.getInstance().getProjectById(projectId, new DataCallback<Project>() {
            @Override
            public void onSuccess(Project project) {
                if (!isActivityAlive()) {
                    return;
                }
                currentProject = project;
                bindProjectHeader(project);
                loadMembersAndTasks(project);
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

    private void bindProjectHeader(Project project) {
        tvCategory.setText(project.getCategory().isEmpty() ? "General" : project.getCategory());
        tvCreatedDate.setText("Created " + DateUtils.formatDate(project.getCreatedAt()));
        tvProjectName.setText(project.getProjectName());
        tvDescription.setText(project.getDescription().isEmpty()
                ? "No description provided." : project.getDescription());

        String currentUid = requireCurrentUid();
        boolean isOwner = currentUid.equals(project.getOwnerId());
        btnDeleteProject.setVisibility(isOwner ? View.VISIBLE : View.GONE);
    }

    private void loadMembersAndTasks(Project project) {
        AuthRepository.getInstance().getUsersByIds(
                project.getMemberIds(),
                new DataCallback<Map<String, User>>() {
                    @Override
                    public void onSuccess(Map<String, User> users) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        memberMap.clear();
                        memberMap.putAll(users);

                        List<User> orderedMembers = new ArrayList<>();
                        for (String memberId : project.getMemberIds()) {
                            User user = users.get(memberId);
                            if (user != null) {
                                orderedMembers.add(user);
                            } else {
                                orderedMembers.add(new User(memberId, "Team Member", "", "", null));
                            }
                        }

                        boolean isOwner = requireCurrentUid().equals(project.getOwnerId());
                        tvMembersHeader.setText(
                                getString(R.string.label_team_members) + " (" + orderedMembers.size() + ")"
                        );
                        memberAdapter.updateData(orderedMembers, project.getOwnerId(), isOwner);

                        loadProjectTasks();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        showMessage(message);
                        loadProjectTasks();
                    }
                }
        );
    }

    private void loadProjectTasks() {
        TaskRepository.getInstance().getTasksForProject(projectId, new DataCallback<List<TaskItem>>() {
            @Override
            public void onSuccess(List<TaskItem> tasks) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingVisible(progressLoading, false);
                projectTasks.clear();
                projectTasks.addAll(tasks);
                bindTasksAndProgress();
            }

            @Override
            public void onError(String message) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingVisible(progressLoading, false);
                showMessage(message);
            }
        });
    }

    private void bindTasksAndProgress() {
        DashboardStats stats = ProgressUtils.computeDashboardStats(
                currentProject != null ? Collections.singletonList(currentProject) : null,
                projectTasks
        );
        tvTaskSummary.setText(stats.getCompletedTasks() + " of " + stats.getTotalTasks() + " tasks completed");
        tvProgressPercent.setText(stats.getOverallProgress() + "%");
        progressProject.setProgress(stats.getOverallProgress());

        tvTasksHeader.setText(getString(R.string.label_project_tasks) + " (" + projectTasks.size() + ")");

        Map<String, String> assigneeNames = new HashMap<>();
        for (Map.Entry<String, User> entry : memberMap.entrySet()) {
            assigneeNames.put(entry.getKey(), entry.getValue().getName());
        }
        Map<String, String> projectNames = new HashMap<>();
        if (currentProject != null) {
            projectNames.put(currentProject.getId(), currentProject.getProjectName());
        }

        taskAdapter.updateData(projectTasks, projectNames, assigneeNames);
        boolean isEmpty = projectTasks.isEmpty();
        cardEmptyTasks.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvTasks.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void toggleTaskCompletion(TaskItem task, boolean isCompleted) {
        if (task.getId() == null || inFlightTaskIds.contains(task.getId())) {
            return;
        }
        inFlightTaskIds.add(task.getId());
        int newProgress = isCompleted ? 100 : (task.getProgress() >= 100 ? 50 : task.getProgress());
        String newStatus = ProgressUtils.resolveStatusFromProgress(newProgress, isCompleted);

        setLoadingVisible(progressLoading, true);
        TaskRepository.getInstance().updateTaskProgressAndStatus(
                task.getId(),
                newProgress,
                newStatus,
                new DataCallback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        inFlightTaskIds.remove(task.getId());
                        if (!isActivityAlive()) {
                            return;
                        }
                        task.setProgress(newProgress);
                        task.setStatus(newStatus);
                        setLoadingVisible(progressLoading, false);
                        bindTasksAndProgress();
                    }

                    @Override
                    public void onError(String message) {
                        inFlightTaskIds.remove(task.getId());
                        if (!isActivityAlive()) {
                            return;
                        }
                        setLoadingVisible(progressLoading, false);
                        showMessage(message);
                        bindTasksAndProgress();
                    }
                }
        );
    }

    private void showAddMemberDialog() {
        if (currentProject == null || isActionBusy) {
            return;
        }
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_member, null);
        TextInputLayout tilLookup = dialogView.findViewById(R.id.tilMemberLookup);
        TextInputEditText etLookup = dialogView.findViewById(R.id.etMemberLookup);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Add Project Member")
                .setView(dialogView)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Add", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveBtn.setOnClickListener(v -> {
                String query = etLookup.getText() != null ? etLookup.getText().toString().trim() : "";
                if (query.isEmpty()) {
                    tilLookup.setError("Enter a student email or ID");
                    return;
                }
                tilLookup.setError(null);
                positiveBtn.setEnabled(false);

                AuthRepository.getInstance().findUserByEmailOrStudentId(query, new DataCallback<User>() {
                    @Override
                    public void onSuccess(User foundUser) {
                        if (!isActivityAlive() || !dialog.isShowing()) {
                            return;
                        }
                        if (currentProject.getMemberIds().contains(foundUser.getUid())) {
                            positiveBtn.setEnabled(true);
                            tilLookup.setError(foundUser.getName() + " is already in this project");
                            return;
                        }
                        ProjectRepository.getInstance().addMemberToProject(
                                projectId,
                                foundUser.getUid(),
                                new DataCallback<Void>() {
                                    @Override
                                    public void onSuccess(Void unused) {
                                        if (!isActivityAlive()) {
                                            return;
                                        }
                                        if (dialog.isShowing()) {
                                            dialog.dismiss();
                                        }
                                        showMessage("Added " + foundUser.getName() + " to project");
                                        loadProjectDetails();
                                    }

                                    @Override
                                    public void onError(String message) {
                                        if (!isActivityAlive() || !dialog.isShowing()) {
                                            return;
                                        }
                                        positiveBtn.setEnabled(true);
                                        tilLookup.setError(message);
                                    }
                                }
                        );
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive() || !dialog.isShowing()) {
                            return;
                        }
                        positiveBtn.setEnabled(true);
                        tilLookup.setError(message);
                    }
                });
            });
        });

        dialog.show();
    }

    private void confirmRemoveMember(User member) {
        if (currentProject == null || isActionBusy) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Remove Member")
                .setMessage("Remove " + member.getName()
                        + " from this project? Any tasks assigned to them will be reassigned to the project owner.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    isActionBusy = true;
                    setLoadingVisible(progressLoading, true);
                    ProjectRepository.getInstance().removeMemberFromProject(
                            projectId,
                            member.getUid(),
                            currentProject.getOwnerId(),
                            new DataCallback<Void>() {
                                @Override
                                public void onSuccess(Void unused) {
                                    isActionBusy = false;
                                    if (!isActivityAlive()) {
                                        return;
                                    }
                                    showMessage("Removed " + member.getName());
                                    loadProjectDetails();
                                }

                                @Override
                                public void onError(String message) {
                                    isActionBusy = false;
                                    if (!isActivityAlive()) {
                                        return;
                                    }
                                    setLoadingVisible(progressLoading, false);
                                    showMessage(message);
                                }
                            }
                    );
                })
                .show();
    }

    private void confirmDeleteProject() {
        if (currentProject == null || isActionBusy) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete Project")
                .setMessage("Delete \"" + currentProject.getProjectName()
                        + "\" and all its tasks? This cannot be undone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    isActionBusy = true;
                    setLoadingVisible(progressLoading, true);
                    ProjectRepository.getInstance().deleteProjectWithTasks(
                            projectId,
                            new DataCallback<Void>() {
                                @Override
                                public void onSuccess(Void unused) {
                                    isActionBusy = false;
                                    if (!isActivityAlive()) {
                                        return;
                                    }
                                    setLoadingVisible(progressLoading, false);
                                    showMessage("Project deleted");
                                    finish();
                                }

                                @Override
                                public void onError(String message) {
                                    isActionBusy = false;
                                    if (!isActivityAlive()) {
                                        return;
                                    }
                                    setLoadingVisible(progressLoading, false);
                                    showMessage(message);
                                }
                            }
                    );
                })
                .show();
    }
}
