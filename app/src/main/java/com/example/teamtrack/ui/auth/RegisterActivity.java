package com.example.teamtrack.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.teamtrack.MainActivity;
import com.example.teamtrack.R;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.RegistrationCallback;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Handles student account registration, strict numeric Student ID validation, atomic uniqueness
 * reservation, and recovery mode if Auth succeeds before Firestore profile completion.
 */
public class RegisterActivity extends AppCompatActivity {

    private TextView tvRegisterTitle;
    private TextView tvRegisterSubtitle;
    private TextView tvRecoveryBanner;

    private TextInputLayout tilFullName;
    private TextInputLayout tilStudentId;
    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputLayout tilConfirmPassword;

    private TextInputEditText etFullName;
    private TextInputEditText etStudentId;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etConfirmPassword;

    private TextView tvError;
    private MaterialButton btnRegister;
    private MaterialButton btnGoToLogin;
    private ProgressBar progressBar;

    private boolean isSubmitting = false;
    private boolean isRecoveryMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.registerRoot), null);

        bindViews();
        setupListeners();

        if (getIntent().getBooleanExtra(Constants.EXTRA_RECOVERY_MODE, false)
                && AuthRepository.getInstance().isLoggedIn()) {
            enterRecoveryMode(
                    "Your account is signed in, but profile setup is incomplete. "
                            + "Enter your full name and numeric Student ID to finish."
            );
        }
    }

    private void bindViews() {
        tvRegisterTitle = findViewById(R.id.tvRegisterTitle);
        tvRegisterSubtitle = findViewById(R.id.tvRegisterSubtitle);
        tvRecoveryBanner = findViewById(R.id.tvRecoveryBanner);

        tilFullName = findViewById(R.id.tilFullName);
        tilStudentId = findViewById(R.id.tilStudentId);
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        etFullName = findViewById(R.id.etFullName);
        etStudentId = findViewById(R.id.etStudentId);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        tvError = findViewById(R.id.tvRegisterError);
        btnRegister = findViewById(R.id.btnRegister);
        btnGoToLogin = findViewById(R.id.btnGoToLogin);
        progressBar = findViewById(R.id.progressRegister);
    }

    private void setupListeners() {
        btnRegister.setOnClickListener(v -> attemptRegister());
        btnGoToLogin.setOnClickListener(v -> {
            if (isSubmitting) {
                return;
            }
            if (isRecoveryMode) {
                AuthRepository.getInstance().logout();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            }
            finish();
        });
    }

    private void attemptRegister() {
        if (isSubmitting) {
            return;
        }
        clearErrors();

        String fullName = getTrimmedText(etFullName);
        String rawStudentId = etStudentId.getText() != null ? etStudentId.getText().toString() : "";

        boolean valid = true;
        if (ValidationUtils.isBlank(fullName)) {
            tilFullName.setError("Full name is required");
            valid = false;
        }

        String studentIdError = ValidationUtils.getStudentIdValidationError(rawStudentId);
        if (studentIdError != null) {
            tilStudentId.setError(studentIdError);
            valid = false;
        }

        if (isRecoveryMode) {
            if (!valid) {
                return;
            }
            setLoadingState(true);
            AuthRepository.getInstance().completePendingProfile(
                    fullName,
                    rawStudentId,
                    createRegistrationCallback()
            );
            return;
        }

        String email = getTrimmedText(etEmail);
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";
        String confirmPassword = etConfirmPassword.getText() != null
                ? etConfirmPassword.getText().toString() : "";

        if (!ValidationUtils.isValidEmail(email)) {
            tilEmail.setError("Enter a valid email address");
            valid = false;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            tilPassword.setError("Password must be at least 6 characters");
            valid = false;
        }
        if (ValidationUtils.isBlank(confirmPassword)) {
            tilConfirmPassword.setError("Please confirm your password");
            valid = false;
        } else if (!ValidationUtils.doPasswordsMatch(password, confirmPassword)) {
            tilConfirmPassword.setError("Passwords do not match");
            valid = false;
        }

        if (!valid) {
            return;
        }

        setLoadingState(true);
        AuthRepository.getInstance().register(
                fullName,
                rawStudentId,
                email,
                password,
                createRegistrationCallback()
        );
    }

    private RegistrationCallback createRegistrationCallback() {
        return new RegistrationCallback() {
            @Override
            public void onSuccess(User result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override
            public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                if (recoveryModeRequired && !isRecoveryMode) {
                    enterRecoveryMode(
                            "Your login account is active, but Student ID setup still needs to be completed."
                    );
                }
                tilStudentId.setError(message);
                tvError.setText(message);
                tvError.setVisibility(View.VISIBLE);
            }

            @Override
            public void onRecoveryNeeded(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                if (!isRecoveryMode) {
                    enterRecoveryMode(
                            "Your login account was created, but saving your Student ID failed. "
                                    + "Retry below without creating a new account."
                    );
                }
                tvError.setText(message);
                tvError.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                tvError.setText(message);
                tvError.setVisibility(View.VISIBLE);
            }
        };
    }

    private void enterRecoveryMode(String bannerMessage) {
        isRecoveryMode = true;
        tvRegisterTitle.setText("Complete Profile");
        String currentEmail = AuthRepository.getInstance().getCurrentUserEmail();
        tvRegisterSubtitle.setText(
                currentEmail.isEmpty()
                        ? "Reserve your unique numeric Student ID"
                        : "Signed in as " + currentEmail
        );
        tvRecoveryBanner.setText(bannerMessage);
        tvRecoveryBanner.setVisibility(View.VISIBLE);

        String displayName = AuthRepository.getInstance().getCurrentUserDisplayName();
        if (getTrimmedText(etFullName).isEmpty() && !displayName.trim().isEmpty()) {
            etFullName.setText(displayName);
        }

        tilEmail.setVisibility(View.GONE);
        tilPassword.setVisibility(View.GONE);
        tilConfirmPassword.setVisibility(View.GONE);

        btnRegister.setText("Complete Profile Setup");
        btnGoToLogin.setText("Cancel & Sign Out");
    }

    private String getTrimmedText(TextInputEditText input) {
        return input.getText() != null ? input.getText().toString().trim() : "";
    }

    private void clearErrors() {
        tilFullName.setError(null);
        tilStudentId.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tilConfirmPassword.setError(null);
        tvError.setVisibility(View.GONE);
    }

    private void setLoadingState(boolean loading) {
        isSubmitting = loading;
        btnRegister.setEnabled(!loading);
        btnGoToLogin.setEnabled(!loading);
        if (loading) {
            btnRegister.setText(isRecoveryMode ? "Saving profile..." : "Creating account...");
        } else {
            btnRegister.setText(isRecoveryMode ? "Complete Profile Setup" : getString(R.string.btn_register));
        }
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
