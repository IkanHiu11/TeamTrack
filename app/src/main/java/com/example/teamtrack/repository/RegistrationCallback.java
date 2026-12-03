package com.example.teamtrack.repository;

import com.example.teamtrack.model.User;

/**
 * Callback interface for student registration, including conflict and recovery outcomes when
 * Firebase Authentication succeeds before Firestore profile setup finishes.
 */
public interface RegistrationCallback {

    void onSuccess(User user);

    void onStudentIdConflict(String message, boolean recoveryModeRequired);

    void onRecoveryNeeded(String message);

    void onError(String message);
}
