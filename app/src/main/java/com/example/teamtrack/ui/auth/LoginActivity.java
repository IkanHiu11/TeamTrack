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
import com.example.teamtrack.repository.ProfileStatusCallback;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.EdgeToEdgeHelper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Handles student login with Firebase Authentication.
 */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout tilEmail;
    private TextInputLayout tilPassword;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextView tvError;
    private MaterialButton btnLogin;
    private MaterialButton btnDemoLogin;
    private MaterialButton btnGoToRegister;
    private ProgressBar progressBar;

    private boolean isSubmitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        EdgeToEdgeHelper.setup(this, findViewById(R.id.loginRoot), null);

        bindViews();
        setupListeners();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (AuthRepository.getInstance().isLoggedIn()) {
            navigateToDashboard();
        }
    }

    private void bindViews() {
        tilEmail = findViewById(R.id.tilEmail);
        tilPassword = findViewById(R.id.tilPassword);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvError = findViewById(R.id.tvLoginError);
        btnLogin = findViewById(R.id.btnLogin);
        btnDemoLogin = findViewById(R.id.btnDemoLogin);
        btnGoToRegister = findViewById(R.id.btnGoToRegister);
        progressBar = findViewById(R.id.progressLogin);
    }

    private void setupListeners() {
        btnLogin.setOnClickListener(v -> attemptLogin());
        btnDemoLogin.setOnClickListener(v -> loginAsDemo());
        btnGoToRegister.setOnClickListener(v -> {
            if (!isSubmitting) {
                startActivity(new Intent(this, RegisterActivity.class));
            }
        });
    }

    private void loginAsDemo() {
        if (isSubmitting) {
            return;
        }
        etEmail.setText(Constants.DEMO_EMAIL);
        etPassword.setText(Constants.DEMO_PASSWORD);
        attemptLogin();
    }

    private void attemptLogin() {
        if (isSubmitting) {
            return;
        }
        clearErrors();

        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString() : "";

        boolean valid = true;
        if (!ValidationUtils.isValidEmail(email)) {
            tilEmail.setError("Enter a valid email address");
            valid = false;
        }
        if (ValidationUtils.isBlank(password)) {
            tilPassword.setError("Password is required");
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoadingState(true);
        AuthRepository.getInstance().login(email, password, new ProfileStatusCallback() {
            @Override
            public void onProfileLoaded(User result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                navigateToDashboard();
            }

            @Override
            public void onIncompleteProfile(String accountEmail, String displayName) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoadingState(false);
                Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
                intent.putExtra(Constants.EXTRA_RECOVERY_MODE, true);
                startActivity(intent);
                finish();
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
        });
    }

    private void clearErrors() {
        tilEmail.setError(null);
        tilPassword.setError(null);
        tvError.setVisibility(View.GONE);
    }

    private void setLoadingState(boolean loading) {
        isSubmitting = loading;
        btnLogin.setEnabled(!loading);
        btnDemoLogin.setEnabled(!loading);
        btnGoToRegister.setEnabled(!loading);
        btnLogin.setText(loading ? "Signing in..." : getString(R.string.btn_login));
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void navigateToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
