package com.example.teamtrack.ui.project;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.LinearLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.adapter.ProjectAdapter;
import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.repository.TaskRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.util.BottomNavHelper;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ProgressUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Displays all projects the signed-in student participates in, with search filtering.
 */
public class ProjectsActivity extends BaseAuthenticatedActivity {

    private RecyclerView rvProjects;
    private LinearLayout layoutEmpty;
    private LinearProgressIndicator progressLoading;
    private TextInputEditText etSearch;
    private ProjectAdapter adapter;

    private BottomNavigationView bottomNav;

    private final List<Project> allProjects = new ArrayList<>();
    private final Map<String, DashboardStats> projectStatsMap = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_projects);

        bottomNav = findViewById(R.id.bottomNav);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.projectsRoot), bottomNav);
        BottomNavHelper.setup(this, bottomNav, R.id.nav_projects);

        rvProjects = findViewById(R.id.rvProjects);
        layoutEmpty = findViewById(R.id.layoutEmptyProjects);
        progressLoading = findViewById(R.id.progressProjects);
        etSearch = findViewById(R.id.etSearchProjects);

        adapter = new ProjectAdapter(project -> {
            Intent intent = new Intent(this, ProjectDetailActivity.class);
            intent.putExtra(Constants.EXTRA_PROJECT_ID, project.getId());
            startActivity(intent);
        });
        rvProjects.setLayoutManager(new LinearLayoutManager(this));
        rvProjects.setAdapter(adapter);

        MaterialButton btnNewProject = findViewById(R.id.btnNewProject);
        btnNewProject.setOnClickListener(v ->
                startActivity(new Intent(this, CreateEditProjectActivity.class)));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.syncSelection(bottomNav, R.id.nav_projects);
        loadProjects();
    }

    private void loadProjects() {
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
                allProjects.clear();
                allProjects.addAll(projects);

                if (projects.isEmpty()) {
                    setLoadingVisible(progressLoading, false);
                    projectStatsMap.clear();
                    applyCurrentFilter();
                    return;
                }

                List<String> ids = new ArrayList<>();
                for (Project p : projects) {
                    ids.add(p.getId());
                }

                TaskRepository.getInstance().getTasksForProjects(ids, new DataCallback<List<TaskItem>>() {
                    @Override
                    public void onSuccess(List<TaskItem> tasks) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        setLoadingVisible(progressLoading, false);
                        projectStatsMap.clear();
                        projectStatsMap.putAll(ProgressUtils.computeProjectStatsMap(projects, tasks));
                        applyCurrentFilter();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isActivityAlive()) {
                            return;
                        }
                        setLoadingVisible(progressLoading, false);
                        showMessage(message);
                        applyCurrentFilter();
                    }
                });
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

    private void applyCurrentFilter() {
        String query = etSearch.getText() != null ? etSearch.getText().toString() : "";
        applyFilter(query);
    }

    private void applyFilter(String query) {
        String trimmed = query.trim().toLowerCase(Locale.ROOT);
        List<Project> filtered = new ArrayList<>();
        for (Project project : allProjects) {
            if (trimmed.isEmpty()
                    || project.getProjectName().toLowerCase(Locale.ROOT).contains(trimmed)
                    || project.getCategory().toLowerCase(Locale.ROOT).contains(trimmed)
                    || project.getDescription().toLowerCase(Locale.ROOT).contains(trimmed)) {
                filtered.add(project);
            }
        }
        adapter.updateData(filtered, projectStatsMap);
        boolean isEmpty = filtered.isEmpty();
        layoutEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvProjects.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }
}
