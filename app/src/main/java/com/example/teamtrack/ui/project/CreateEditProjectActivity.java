package com.example.teamtrack.ui.project;

import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProjectRepository;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.SpinnerHelper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Allows creating a new group project or editing an existing project's details.
 */
public class CreateEditProjectActivity extends BaseAuthenticatedActivity {

    private TextView tvFormTitle;
    private TextInputLayout tilProjectName;
    private TextInputLayout tilDescription;
    private TextInputEditText etProjectName;
    private TextInputEditText etDescription;
    private Spinner spinnerCategory;
    private CheckBox cbConfirm;
    private MaterialButton btnSave;
    private ProgressBar progressBar;

    private String editingProjectId;
    private boolean isSubmitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_edit_project);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.createProjectRoot), null);

        editingProjectId = getIntent().getStringExtra(Constants.EXTRA_PROJECT_ID);

        bindViews();
        SpinnerHelper.bindOptions(spinnerCategory, this, Constants.PROJECT_CATEGORIES);
        configureMode();
        setupListeners();
    }

    private void bindViews() {
        tvFormTitle = findViewById(R.id.tvProjectFormTitle);
        tilProjectName = findViewById(R.id.tilProjectName);
        tilDescription = findViewById(R.id.tilProjectDescription);
        etProjectName = findViewById(R.id.etProjectName);
        etDescription = findViewById(R.id.etProjectDescription);
        spinnerCategory = findViewById(R.id.spinnerProjectCategory);
        cbConfirm = findViewById(R.id.cbConfirmProject);
        btnSave = findViewById(R.id.btnSaveProject);
        progressBar = findViewById(R.id.progressSaveProject);
    }

    private void configureMode() {
        if (editingProjectId != null && !editingProjectId.trim().isEmpty()) {
            tvFormTitle.setText(R.string.edit_project_title);
            cbConfirm.setText(R.string.checkbox_confirm_update_project);
            btnSave.setText(R.string.btn_update_project);
            loadProjectForEditing(editingProjectId);
        } else {
            tvFormTitle.setText(R.string.create_project_title);
            cbConfirm.setText(R.string.checkbox_confirm_create_project);
            btnSave.setText(R.string.btn_save_project);
        }
    }

    private void setupListeners() {
        ImageButton btnBack = findViewById(R.id.btnBackProjectForm);
        btnBack.setOnClickListener(v -> finish());
        btnSave.setOnClickListener(v -> saveProject());
    }

    private void loadProjectForEditing(String projectId) {
        setLoadingState(true);
        ProjectRepository.getInstance().getProjectById(projectId, new DataCallback<Project>() {
            @Override
            public void onSuccess(Project project) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingState(false);
                etProjectName.setText(project.getProjectName());
                etDescription.setText(project.getDescription());
                SpinnerHelper.selectValue(spinnerCategory, project.getCategory());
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

    private void saveProject() {
        if (isSubmitting) {
            return;
        }
        tilProjectName.setError(null);
        tilDescription.setError(null);

        String name = etProjectName.getText() != null ? etProjectName.getText().toString().trim() : "";
        String description = etDescription.getText() != null
                ? etDescription.getText().toString().trim() : "";
        String category = spinnerCategory.getSelectedItem() != null
                ? spinnerCategory.getSelectedItem().toString()
                : Constants.PROJECT_CATEGORIES[0];

        boolean valid = true;
        if (ValidationUtils.isBlank(name)) {
            tilProjectName.setError("Project name is required");
            valid = false;
        }
        if (ValidationUtils.isBlank(description)) {
            tilDescription.setError("Project description is required");
            valid = false;
        }
        if (!cbConfirm.isChecked()) {
            showMessage("Please check the confirmation box before saving.");
            valid = false;
        }
        if (!valid) {
            return;
        }

        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }

        setLoadingState(true);
        if (editingProjectId != null && !editingProjectId.trim().isEmpty()) {
            ProjectRepository.getInstance().updateProject(
                    editingProjectId,
                    name,
                    description,
                    category,
                    new DataCallback<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            if (!isActivityAlive()) {
                                return;
                            }
                            setLoadingState(false);
                            showMessage("Project updated");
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
                    }
            );
        } else {
            ProjectRepository.getInstance().createProject(
                    name,
                    description,
                    category,
                    uid,
                    new DataCallback<String>() {
                        @Override
                        public void onSuccess(String projectId) {
                            if (!isActivityAlive()) {
                                return;
                            }
                            setLoadingState(false);
                            showMessage("Project created");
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
                    }
            );
        }
    }

    private void setLoadingState(boolean loading) {
        isSubmitting = loading;
        btnSave.setEnabled(!loading);
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
