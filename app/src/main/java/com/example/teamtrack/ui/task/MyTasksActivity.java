package com.example.teamtrack.ui.task;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.adapter.TaskAdapter;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.ui.project.CreateEditProjectActivity;
import com.example.teamtrack.util.BottomNavHelper;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ProgressUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Displays tasks assigned to the authenticated student with status filters.
 */
public class MyTasksActivity extends BaseAuthenticatedActivity {

    private RecyclerView rvMyTasks;
    private LinearLayout layoutEmpty;
    private LinearProgressIndicator progressLoading;
    private ChipGroup chipGroupFilter;
    private BottomNavigationView bottomNav;
    private TaskAdapter taskAdapter;

    private final List<TaskItem> allAssignedTasks = new ArrayList<>();
    private final List<Project> userProjects = new ArrayList<>();
    private final Map<String, String> projectNames = new HashMap<>();
    private final Set<String> inFlightTaskIds = new HashSet<>();
    private String selectedFilter = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_tasks);

        bottomNav = findViewById(R.id.bottomNav);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.myTasksRoot), bottomNav);
        BottomNavHelper.setup(this, bottomNav, R.id.nav_tasks);

        rvMyTasks = findViewById(R.id.rvMyTasks);
        layoutEmpty = findViewById(R.id.layoutEmptyMyTasks);
        progressLoading = findViewById(R.id.progressMyTasks);
        chipGroupFilter = findViewById(R.id.chipGroupTaskFilter);

        taskAdapter = new TaskAdapter(true, new TaskAdapter.TaskActionListener() {
            @Override
            public void onTaskClick(TaskItem task) {
                Intent intent = new Intent(MyTasksActivity.this, TaskDetailActivity.class);
                intent.putExtra(Constants.EXTRA_TASK_ID, task.getId());
                startActivity(intent);
            }

            @Override
            public void onTaskCompletionToggled(TaskItem task, boolean isCompleted) {
                toggleTaskCompletion(task, isCompleted);
            }
        });
        rvMyTasks.setLayoutManager(new LinearLayoutManager(this));
        rvMyTasks.setAdapter(taskAdapter);

        MaterialButton btnCreateTask = findViewById(R.id.btnCreateTaskFromMyTasks);
        btnCreateTask.setOnClickListener(v -> {
            if (userProjects.isEmpty()) {
                showMessage("Create a project first before adding tasks.");
                startActivity(new Intent(this, CreateEditProjectActivity.class));
            } else {
                startActivity(new Intent(this, CreateEditTaskActivity.class));
            }
        });

        chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipFilterTodo) {
                selectedFilter = Constants.STATUS_TODO;
            } else if (id == R.id.chipFilterInProgress) {
                selectedFilter = Constants.STATUS_IN_PROGRESS;
            } else if (id == R.id.chipFilterCompleted) {
                selectedFilter = Constants.STATUS_COMPLETED;
            } else {
                selectedFilter = "All";
            }
            applyFilter();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.syncSelection(bottomNav, R.id.nav_tasks);
        loadMyTasks();
    }

    private void loadMyTasks() {
        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }
        setLoadingVisible(progressLoading, true);

        ProjectRepository.getInstance().getUserProjects(uid, new DataCallback<List<Project>>() {
            @Override
            public void onSuccess(List<Project> projects) {
                if (!isActivityAlive()) {
                    return;
                }
                userProjects.clear();
                userProjects.addAll(projects);
                projectNames.clear();
                for (Project p : projects) {
                    projectNames.put(p.getId(), p.getProjectName());
                }

                TaskRepository.getInstance().getTasksAssignedToUser(
                        uid,
                        new DataCallback<List<TaskItem>>() {
                            @Override
                            public void onSuccess(List<TaskItem> tasks) {
                                if (!isActivityAlive()) {
                                    return;
                                }
                                setLoadingVisible(progressLoading, false);
                                allAssignedTasks.clear();
                                allAssignedTasks.addAll(tasks);
                                applyFilter();
                            }

                            @Override
                            public void onError(String message) {
                                if (!isActivityAlive()) {
                                    return;
                                }
                                setLoadingVisible(progressLoading, false);
                                showMessage(message);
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

    private void applyFilter() {
        List<TaskItem> filtered = new ArrayList<>();
        for (TaskItem task : allAssignedTasks) {
            if ("All".equals(selectedFilter) || selectedFilter.equalsIgnoreCase(task.getStatus())) {
                filtered.add(task);
            }
        }
        taskAdapter.updateData(filtered, projectNames, null);
        boolean isEmpty = filtered.isEmpty();
        layoutEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvMyTasks.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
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
                        applyFilter();
                    }

                    @Override
                    public void onError(String message) {
                        inFlightTaskIds.remove(task.getId());
                        if (!isActivityAlive()) {
                            return;
                        }
                        setLoadingVisible(progressLoading, false);
                        showMessage(message);
                        applyFilter();
                    }
                }
        );
    }
}
