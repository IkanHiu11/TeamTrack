package com.example.teamtrack;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.adapter.ProjectAdapter;
import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProfileStatusCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.ui.auth.RegisterActivity;
import com.example.teamtrack.ui.project.CreateEditProjectActivity;
import com.example.teamtrack.ui.project.ProjectDetailActivity;
import com.example.teamtrack.ui.project.ProjectsActivity;
import com.example.teamtrack.ui.task.CreateEditTaskActivity;
import com.example.teamtrack.util.BottomNavHelper;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ProgressUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Main Dashboard screen summarizing the student's projects, task statistics, and overall progress.
 */
public class MainActivity extends BaseAuthenticatedActivity {

    private TextView tvWelcomeUser;
    private TextView tvDashboardSubtitle;
    private TextView tvOverallProgressPercent;
    private TextView tvProgressSummary;
    private TextView tvTotalProjectsCount;
    private TextView tvTotalTasksCount;
    private TextView tvCompletedTasksCount;
    private TextView tvPendingTasksCount;
    private TextView tvViewAllProjects;
    private LinearProgressIndicator progressOverall;
    private LinearProgressIndicator progressLoading;
    private MaterialCardView cardEmptyProjects;
    private RecyclerView rvProjects;
    private ProjectAdapter projectAdapter;

    private final List<Project> loadedProjects = new ArrayList<>();

    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!AuthRepository.getInstance().isLoggedIn()) {
            redirectToLogin();
            return;
        }

        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottomNav);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.main), bottomNav);
        BottomNavHelper.setup(this, bottomNav, R.id.nav_home);

        bindViews();
        setupRecyclerView();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (AuthRepository.getInstance().isLoggedIn()) {
            BottomNavHelper.syncSelection(bottomNav, R.id.nav_home);
            loadDashboardData();
        }
    }

    private void bindViews() {
        tvWelcomeUser = findViewById(R.id.tvWelcomeUser);
        tvDashboardSubtitle = findViewById(R.id.tvDashboardSubtitle);
        tvOverallProgressPercent = findViewById(R.id.tvOverallProgressPercent);
        tvProgressSummary = findViewById(R.id.tvProgressSummary);
        tvTotalProjectsCount = findViewById(R.id.tvTotalProjectsCount);
        tvTotalTasksCount = findViewById(R.id.tvTotalTasksCount);
        tvCompletedTasksCount = findViewById(R.id.tvCompletedTasksCount);
        tvPendingTasksCount = findViewById(R.id.tvPendingTasksCount);
        tvViewAllProjects = findViewById(R.id.tvViewAllProjects);
        progressOverall = findViewById(R.id.progressOverall);
        progressLoading = findViewById(R.id.progressDashboardLoading);
        cardEmptyProjects = findViewById(R.id.cardEmptyDashboardProjects);
        rvProjects = findViewById(R.id.rvDashboardProjects);
    }

    private void setupRecyclerView() {
        projectAdapter = new ProjectAdapter(project -> {
            Intent intent = new Intent(this, ProjectDetailActivity.class);
            intent.putExtra(Constants.EXTRA_PROJECT_ID, project.getId());
            startActivity(intent);
        });
        rvProjects.setLayoutManager(new LinearLayoutManager(this));
        rvProjects.setAdapter(projectAdapter);
    }

    private void setupListeners() {
        ImageButton btnRefresh = findViewById(R.id.btnRefreshDashboard);
        btnRefresh.setOnClickListener(v -> loadDashboardData());

        MaterialButton btnCreateProject = findViewById(R.id.btnCreateProjectDashboard);
        btnCreateProject.setOnClickListener(v ->
                startActivity(new Intent(this, CreateEditProjectActivity.class)));

        MaterialButton btnCreateTask = findViewById(R.id.btnCreateTaskDashboard);
        btnCreateTask.setOnClickListener(v -> {
            if (loadedProjects.isEmpty()) {
                showMessage("Create a project first before adding tasks.");
                startActivity(new Intent(this, CreateEditProjectActivity.class));
            } else {
                startActivity(new Intent(this, CreateEditTaskActivity.class));
            }
        });

        tvViewAllProjects.setOnClickListener(v -> {
            Intent intent = new Intent(this, ProjectsActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });
    }

    private void loadDashboardData() {
        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }
        setLoadingVisible(progressLoading, true);

        AuthRepository.getInstance().loadCurrentUserProfileStatus(new ProfileStatusCallback() {
            @Override
            public void onProfileLoaded(User user) {
                if (!isActivityAlive()) {
                    return;
                }
                String name = user.getName().trim();
                if (!name.isEmpty()) {
                    tvWelcomeUser.setText("Welcome, " + name);
                }
                if (!user.getStudentId().isEmpty()) {
                    tvDashboardSubtitle.setText("Student ID: " + user.getStudentId());
                }
                loadProjectsAndTasks(uid);
            }

            @Override
            public void onIncompleteProfile(String email, String displayName) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingVisible(progressLoading, false);
                Intent intent = new Intent(MainActivity.this, RegisterActivity.class);
                intent.putExtra(Constants.EXTRA_RECOVERY_MODE, true);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override
            public void onError(String message) {
                if (!isActivityAlive()) {
                    return;
                }
                loadProjectsAndTasks(uid);
            }
        });
    }

    private void loadProjectsAndTasks(String uid) {
        ProjectRepository.getInstance().getUserProjects(uid, new DataCallback<List<Project>>() {
            @Override
            public void onSuccess(List<Project> projects) {
                if (!isActivityAlive()) {
                    return;
                }
                loadedProjects.clear();
                loadedProjects.addAll(projects);

                if (projects.isEmpty()) {
                    setLoadingVisible(progressLoading, false);
                    bindDashboardMetrics(projects, new ArrayList<>());
                    return;
                }

                List<String> projectIds = new ArrayList<>();
                for (Project project : projects) {
                    projectIds.add(project.getId());
                }

                TaskRepository.getInstance().getTasksForProjects(
                        projectIds,
                        new DataCallback<List<TaskItem>>() {
                            @Override
                            public void onSuccess(List<TaskItem> tasks) {
                                if (!isActivityAlive()) {
                                    return;
                                }
                                setLoadingVisible(progressLoading, false);
                                bindDashboardMetrics(projects, tasks);
                            }

                            @Override
                            public void onError(String message) {
                                if (!isActivityAlive()) {
                                    return;
                                }
                                setLoadingVisible(progressLoading, false);
                                showMessage(message);
                                bindDashboardMetrics(projects, new ArrayList<>());
                            }
                        }
                );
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

    private void bindDashboardMetrics(List<Project> projects, List<TaskItem> tasks) {
        DashboardStats stats = ProgressUtils.computeDashboardStats(projects, tasks);
        Map<String, DashboardStats> projectStatsMap =
                ProgressUtils.computeProjectStatsMap(projects, tasks);

        tvTotalProjectsCount.setText(String.valueOf(stats.getTotalProjects()));
        tvTotalTasksCount.setText(String.valueOf(stats.getTotalTasks()));
        tvCompletedTasksCount.setText(String.valueOf(stats.getCompletedTasks()));
        tvPendingTasksCount.setText(String.valueOf(stats.getPendingTasks()));

        tvOverallProgressPercent.setText(stats.getOverallProgress() + "%");
        progressOverall.setProgress(stats.getOverallProgress());
        tvProgressSummary.setText(
                stats.getCompletedTasks() + " of " + stats.getTotalTasks()
                        + " tasks completed across " + stats.getTotalProjects()
                        + (stats.getTotalProjects() == 1 ? " project" : " projects")
        );

        projectAdapter.updateData(projects, projectStatsMap);
        boolean isEmpty = projects.isEmpty();
        cardEmptyProjects.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvProjects.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }
}
