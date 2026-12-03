package com.example.teamtrack.repository;

import com.example.teamtrack.model.User;

/**
 * Callback for loading the authenticated user's profile, distinguishing a missing profile
 * (recoverable setup) from transient network or permission errors.
 */
public interface ProfileStatusCallback {

    void onProfileLoaded(User user);

    void onIncompleteProfile(String email, String displayName);

    void onError(String message);
}
