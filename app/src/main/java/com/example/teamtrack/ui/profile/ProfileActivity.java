package com.example.teamtrack.ui.profile;

import android.os.Bundle;
import android.widget.TextView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.ui.BaseAuthenticatedActivity;
import com.example.teamtrack.util.BottomNavHelper;
import com.example.teamtrack.util.DateUtils;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Displays student profile details, allows editing name/student ID, and supports account logout.
 */
public class ProfileActivity extends BaseAuthenticatedActivity {

    private LinearProgressIndicator progressLoading;
    private TextView tvInitials;
    private TextView tvNameHeader;
    private TextView tvStudentIdHeader;
    private TextView tvEmailHeader;
    private TextView tvCreatedAt;
    private TextView tvAccountEmail;
    private TextInputLayout tilName;
    private TextInputLayout tilStudentId;
    private TextInputEditText etName;
    private TextInputEditText etStudentId;
    private MaterialButton btnSaveProfile;
    private MaterialButton btnLogout;
    private BottomNavigationView bottomNav;

    private User currentUserProfile;
    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        bottomNav = findViewById(R.id.bottomNav);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.profileRoot), bottomNav);
        BottomNavHelper.setup(this, bottomNav, R.id.nav_profile);

        bindViews();
        setupListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.syncSelection(bottomNav, R.id.nav_profile);
        loadProfile();
    }

    private void bindViews() {
        progressLoading = findViewById(R.id.progressProfileLoading);
        tvInitials = findViewById(R.id.tvProfileInitials);
        tvNameHeader = findViewById(R.id.tvProfileNameHeader);
        tvStudentIdHeader = findViewById(R.id.tvProfileStudentIdHeader);
        tvEmailHeader = findViewById(R.id.tvProfileEmailHeader);
        tvCreatedAt = findViewById(R.id.tvProfileCreatedAt);
        tvAccountEmail = findViewById(R.id.tvProfileAccountEmail);
        tilName = findViewById(R.id.tilProfileName);
        tilStudentId = findViewById(R.id.tilProfileStudentId);
        etName = findViewById(R.id.etProfileName);
        etStudentId = findViewById(R.id.etProfileStudentId);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        btnLogout = findViewById(R.id.btnLogout);
    }

    private void setupListeners() {
        btnSaveProfile.setOnClickListener(v -> saveProfileUpdates());
        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void loadProfile() {
        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }
        setLoadingVisible(progressLoading, true);
        AuthRepository.getInstance().getUserProfile(uid, new DataCallback<User>() {
            @Override
            public void onSuccess(User user) {
                if (!isActivityAlive()) {
                    return;
                }
                setLoadingVisible(progressLoading, false);
                currentUserProfile = user;
                bindUser(user);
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

    private void bindUser(User user) {
        tvInitials.setText(user.getInitials());
        tvNameHeader.setText(user.getName());
        tvStudentIdHeader.setText(user.getStudentId().isEmpty()
                ? "Student ID not set" : "ID: " + user.getStudentId());
        tvEmailHeader.setText(user.getEmail());
        tvCreatedAt.setText(DateUtils.formatFullDate(user.getCreatedAt()));
        tvAccountEmail.setText(user.getEmail());

        etName.setText(user.getName());
        etStudentId.setText(user.getStudentId());
    }

    private void saveProfileUpdates() {
        if (isSaving) {
            return;
        }
        tilName.setError(null);
        tilStudentId.setError(null);

        String name = etName.getText() != null ? etName.getText().toString().trim() : "";
        String rawStudentId = etStudentId.getText() != null ? etStudentId.getText().toString() : "";

        boolean valid = true;
        if (ValidationUtils.isBlank(name)) {
            tilName.setError("Full name is required");
            valid = false;
        }
        String studentIdError = ValidationUtils.getStudentIdValidationError(rawStudentId);
        if (studentIdError != null) {
            tilStudentId.setError(studentIdError);
            valid = false;
        }
        if (!valid) {
            return;
        }

        String studentId = ValidationUtils.normalizeStudentId(rawStudentId);

        String uid = requireCurrentUid();
        if (uid.isEmpty()) {
            return;
        }

        isSaving = true;
        btnSaveProfile.setEnabled(false);
        setLoadingVisible(progressLoading, true);

        AuthRepository.getInstance().updateUserProfile(
                uid,
                name,
                studentId,
                new DataCallback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        isSaving = false;
                        if (!isActivityAlive()) {
                            return;
                        }
                        btnSaveProfile.setEnabled(true);
                        setLoadingVisible(progressLoading, false);
                        if (currentUserProfile != null) {
                            currentUserProfile.setName(name);
                            currentUserProfile.setStudentId(studentId);
                            bindUser(currentUserProfile);
                        }
                        showMessage("Profile updated");
                    }

                    @Override
                    public void onError(String message) {
                        isSaving = false;
                        if (!isActivityAlive()) {
                            return;
                        }
                        btnSaveProfile.setEnabled(true);
                        setLoadingVisible(progressLoading, false);
                        if (message != null && message.toLowerCase().contains("student id")) {
                            tilStudentId.setError(message);
                        }
                        showMessage(message);
                    }
                }
        );
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to log out of TeamTrack?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Logout", (dialog, which) -> {
                    AuthRepository.getInstance().logout();
                    redirectToLogin();
                })
                .show();
    }
}
