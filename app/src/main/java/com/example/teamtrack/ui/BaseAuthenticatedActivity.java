package com.example.teamtrack.ui;

import android.content.Intent;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.ui.auth.LoginActivity;

/**
 * Base class for protected screens that enforces Firebase Authentication state and shared UI helpers.
 */
public abstract class BaseAuthenticatedActivity extends AppCompatActivity {

    @Override
    protected void onStart() {
        super.onStart();
        if (!AuthRepository.getInstance().isLoggedIn()) {
            redirectToLogin();
        }
    }

    protected String requireCurrentUid() {
        String uid = AuthRepository.getInstance().getCurrentUid();
        if (uid == null) {
            redirectToLogin();
            return "";
        }
        return uid;
    }

    protected void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    protected boolean isActivityAlive() {
        return !isFinishing() && !isDestroyed();
    }

    protected void setLoadingVisible(View loadingView, boolean visible) {
        if (loadingView != null) {
            loadingView.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    protected void showMessage(String message) {
        if (message != null && !message.trim().isEmpty()) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }
}
