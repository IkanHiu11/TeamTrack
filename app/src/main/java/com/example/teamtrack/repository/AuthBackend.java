package com.example.teamtrack.repository;

import com.example.teamtrack.model.User;

/**
 * Abstraction over Firebase Authentication and Firestore user/Student-ID reservation operations,
 * enabling deterministic unit testing of concurrency, uniqueness, and recovery flows.
 */
public interface AuthBackend {

    final class AuthIdentity {
        public final String uid;
        public final String email;
        public final String displayName;

        public AuthIdentity(String uid, String email, String displayName) {
            this.uid = uid;
            this.email = email;
            this.displayName = displayName;
        }
    }

    interface TransactionCallback<T> {
        void onSuccess(T result);

        void onConflict(String message);

        void onFailure(Exception error, String message);
    }

    String getCurrentUid();

    String getCurrentUserEmail();

    String getCurrentUserDisplayName();

    boolean isLoggedIn();

    void signOut();

    void signIn(String email, String password, DataCallback<AuthIdentity> callback);

    void createAuthUser(
            String email,
            String password,
            String displayName,
            DataCallback<AuthIdentity> callback
    );

    void deleteCurrentAuthUser(DataCallback<Void> callback);

    void updateCurrentAuthDisplayName(String displayName);

    void fetchUserProfileStatus(String uid, ProfileStatusCallback callback);

    void registerUserAndReserveStudentId(User user, TransactionCallback<User> callback);

    void updateProfileAndReserveStudentId(
            String uid,
            String name,
            String studentId,
            TransactionCallback<Void> callback
    );
}
