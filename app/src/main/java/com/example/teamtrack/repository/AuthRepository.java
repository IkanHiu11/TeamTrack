package com.example.teamtrack.repository;

import com.example.teamtrack.model.User;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.FirebaseErrorMapper;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Handles Firebase Authentication, atomic Student ID reservation, and user profile persistence.
 */
public class AuthRepository {

    private static AuthRepository instance;

    private final AuthBackend backend;
    private FirebaseFirestore db;

    private AuthRepository(AuthBackend backend, FirebaseFirestore db) {
        this.backend = backend;
        this.db = db;
    }

    public static synchronized AuthRepository getInstance() {
        if (instance == null) {
            instance = new AuthRepository(
                    new FirebaseAuthBackend(),
                    FirebaseFirestore.getInstance()
            );
        }
        return instance;
    }

    /**
     * Creates an isolated repository backed by a custom {@link AuthBackend} for JVM unit testing.
     */
    public static AuthRepository createForTesting(AuthBackend backend) {
        return new AuthRepository(backend, null);
    }

    public String getCurrentUid() {
        return backend.getCurrentUid();
    }

    public String getCurrentUserEmail() {
        return backend.getCurrentUserEmail();
    }

    public String getCurrentUserDisplayName() {
        return backend.getCurrentUserDisplayName();
    }

    public boolean isLoggedIn() {
        return backend.isLoggedIn();
    }

    public void logout() {
        backend.signOut();
    }

    public void login(String email, String password, ProfileStatusCallback callback) {
        String normalizedEmail = email != null ? email.trim() : "";
        backend.signIn(normalizedEmail, password, new DataCallback<AuthBackend.AuthIdentity>() {
            @Override
            public void onSuccess(AuthBackend.AuthIdentity identity) {
                backend.fetchUserProfileStatus(identity.uid, callback);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void loadCurrentUserProfileStatus(ProfileStatusCallback callback) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Authentication required. Please log in again.");
            return;
        }
        backend.fetchUserProfileStatus(uid, callback);
    }

    /**
     * Registers a new student account, atomically reserving their numeric Student ID and saving
     * their Firestore profile. Safely rolls back or enters recovery mode if the Firestore
     * transaction fails after Firebase Authentication account creation succeeds.
     */
    public void register(
            String name,
            String studentId,
            String email,
            String password,
            RegistrationCallback callback
    ) {
        if (ValidationUtils.isBlank(name)) {
            callback.onError("Full name is required.");
            return;
        }
        String studentIdError = ValidationUtils.getStudentIdValidationError(studentId);
        if (studentIdError != null) {
            callback.onStudentIdConflict(studentIdError, false);
            return;
        }
        if (!ValidationUtils.isValidEmail(email)) {
            callback.onError("Enter a valid email address.");
            return;
        }
        if (!ValidationUtils.isValidPassword(password)) {
            callback.onError("Password must be at least 6 characters.");
            return;
        }

        String trimmedName = name.trim();
        String normalizedStudentId = ValidationUtils.normalizeStudentId(studentId);
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        backend.createAuthUser(
                normalizedEmail,
                password,
                trimmedName,
                new DataCallback<AuthBackend.AuthIdentity>() {
                    @Override
                    public void onSuccess(AuthBackend.AuthIdentity identity) {
                        User newUser = new User(
                                identity.uid,
                                trimmedName,
                                normalizedEmail,
                                normalizedStudentId,
                                Timestamp.now()
                        );
                        reserveAndCreateProfile(newUser, true, callback);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    /**
     * Completes profile creation and Student ID reservation for an already-authenticated user
     * whose prior Firestore transaction failed or remained incomplete.
     */
    public void completePendingProfile(
            String name,
            String studentId,
            RegistrationCallback callback
    ) {
        String uid = getCurrentUid();
        if (uid == null) {
            callback.onError("Session expired. Please sign in again.");
            return;
        }
        if (ValidationUtils.isBlank(name)) {
            callback.onError("Full name is required.");
            return;
        }
        String studentIdError = ValidationUtils.getStudentIdValidationError(studentId);
        if (studentIdError != null) {
            callback.onStudentIdConflict(studentIdError, true);
            return;
        }

        String trimmedName = name.trim();
        String normalizedStudentId = ValidationUtils.normalizeStudentId(studentId);
        backend.updateCurrentAuthDisplayName(trimmedName);

        User user = new User(
                uid,
                trimmedName,
                getCurrentUserEmail(),
                normalizedStudentId,
                Timestamp.now()
        );
        reserveAndCreateProfile(user, false, callback);
    }

    private void reserveAndCreateProfile(
            User user,
            boolean deleteAuthOnConflict,
            RegistrationCallback callback
    ) {
        backend.registerUserAndReserveStudentId(
                user,
                new AuthBackend.TransactionCallback<User>() {
                    @Override
                    public void onSuccess(User savedUser) {
                        callback.onSuccess(savedUser);
                    }

                    @Override
                    public void onConflict(String message) {
                        if (!deleteAuthOnConflict) {
                            callback.onStudentIdConflict(message, true);
                            return;
                        }
                        backend.deleteCurrentAuthUser(new DataCallback<Void>() {
                            @Override
                            public void onSuccess(Void unused) {
                                callback.onStudentIdConflict(message, false);
                            }

                            @Override
                            public void onError(String deleteError) {
                                callback.onStudentIdConflict(
                                        message + " Your login account was created; enter a new Student ID to complete setup.",
                                        true
                                );
                            }
                        });
                    }

                    @Override
                    public void onFailure(Exception error, String message) {
                        callback.onRecoveryNeeded(
                                message + " Your account is signed in — tap Retry Profile Setup to reserve your Student ID."
                        );
                    }
                }
        );
    }

    public void getUserProfile(String uid, DataCallback<User> callback) {
        if (getCurrentUid() == null) {
            callback.onError("Authentication required. Please log in again.");
            return;
        }
        if (uid == null || uid.trim().isEmpty()) {
            callback.onError("Invalid user ID.");
            return;
        }
        backend.fetchUserProfileStatus(uid, new ProfileStatusCallback() {
            @Override
            public void onProfileLoaded(User user) {
                callback.onSuccess(user);
            }

            @Override
            public void onIncompleteProfile(String email, String displayName) {
                callback.onError("User profile not found.");
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void updateUserProfile(
            String uid,
            String name,
            String studentId,
            DataCallback<Void> callback
    ) {
        String currentUid = getCurrentUid();
        if (currentUid == null || !currentUid.equals(uid)) {
            callback.onError("You can only update your own profile.");
            return;
        }
        if (ValidationUtils.isBlank(name)) {
            callback.onError("Full name is required.");
            return;
        }
        String studentIdError = ValidationUtils.getStudentIdValidationError(studentId);
        if (studentIdError != null) {
            callback.onError(studentIdError);
            return;
        }

        String trimmedName = name.trim();
        String normalizedStudentId = ValidationUtils.normalizeStudentId(studentId);

        backend.updateProfileAndReserveStudentId(
                currentUid,
                trimmedName,
                normalizedStudentId,
                new AuthBackend.TransactionCallback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        backend.updateCurrentAuthDisplayName(trimmedName);
                        callback.onSuccess(null);
                    }

                    @Override
                    public void onConflict(String message) {
                        callback.onError(message);
                    }

                    @Override
                    public void onFailure(Exception error, String message) {
                        callback.onError(message);
                    }
                }
        );
    }

    public void findUserByEmailOrStudentId(String query, DataCallback<User> callback) {
        if (getCurrentUid() == null) {
            callback.onError("Authentication required. Please log in again.");
            return;
        }
        String trimmed = query != null ? query.trim() : "";
        if (trimmed.isEmpty()) {
            callback.onError("Enter a teammate's email or student ID.");
            return;
        }

        FirebaseFirestore firestore = requireFirestore();
        String lowerEmail = trimmed.toLowerCase(Locale.ROOT);
        firestore.collection(Constants.COLLECTION_USERS)
                .whereEqualTo(Constants.FIELD_EMAIL, lowerEmail)
                .limit(1)
                .get()
                .addOnSuccessListener(emailSnap -> {
                    User found = extractFirstUser(emailSnap);
                    if (found != null) {
                        callback.onSuccess(found);
                        return;
                    }
                    if (!lowerEmail.equals(trimmed) && trimmed.contains("@")) {
                        firestore.collection(Constants.COLLECTION_USERS)
                                .whereEqualTo(Constants.FIELD_EMAIL, trimmed)
                                .limit(1)
                                .get()
                                .addOnSuccessListener(exactSnap -> {
                                    User exactUser = extractFirstUser(exactSnap);
                                    if (exactUser != null) {
                                        callback.onSuccess(exactUser);
                                    } else {
                                        searchByStudentId(trimmed, callback);
                                    }
                                })
                                .addOnFailureListener(e -> callback.onError(
                                        FirebaseErrorMapper.getErrorMessage(e, "Failed to search for user.")));
                    } else {
                        searchByStudentId(trimmed, callback);
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to search for user.")));
    }

    public void getUsersByIds(List<String> uids, DataCallback<Map<String, User>> callback) {
        if (getCurrentUid() == null) {
            callback.onError("Authentication required. Please log in again.");
            return;
        }
        Map<String, User> userMap = new HashMap<>();
        if (uids == null || uids.isEmpty()) {
            callback.onSuccess(userMap);
            return;
        }

        List<String> uniqueIds = new ArrayList<>(new LinkedHashSet<>(uids));
        uniqueIds.removeIf(id -> id == null || id.trim().isEmpty());
        if (uniqueIds.isEmpty()) {
            callback.onSuccess(userMap);
            return;
        }

        FirebaseFirestore firestore = requireFirestore();
        List<Task<DocumentSnapshot>> getTasks = new ArrayList<>();
        for (String uid : uniqueIds) {
            getTasks.add(firestore.collection(Constants.COLLECTION_USERS).document(uid).get());
        }

        Tasks.whenAllComplete(getTasks)
                .addOnSuccessListener(completedTasks -> {
                    Exception firstError = null;
                    int successfulReads = 0;

                    for (Task<?> task : completedTasks) {
                        if (task.isSuccessful()) {
                            successfulReads++;
                            Object result = task.getResult();
                            if (result instanceof DocumentSnapshot) {
                                DocumentSnapshot doc = (DocumentSnapshot) result;
                                if (doc.exists()) {
                                    User user = doc.toObject(User.class);
                                    if (user != null) {
                                        user.setUid(doc.getId());
                                        userMap.put(doc.getId(), user);
                                    }
                                }
                            }
                        } else if (firstError == null) {
                            firstError = task.getException();
                        }
                    }

                    if (successfulReads == 0 && firstError != null) {
                        callback.onError(FirebaseErrorMapper.getErrorMessage(
                                firstError,
                                "Failed to load team members."
                        ));
                    } else {
                        callback.onSuccess(userMap);
                    }
                });
    }

    private void searchByStudentId(String studentId, DataCallback<User> callback) {
        requireFirestore().collection(Constants.COLLECTION_USERS)
                .whereEqualTo(Constants.FIELD_STUDENT_ID, studentId)
                .limit(1)
                .get()
                .addOnSuccessListener(idSnap -> {
                    User found = extractFirstUser(idSnap);
                    if (found != null) {
                        callback.onSuccess(found);
                    } else {
                        callback.onError("No registered student found with \"" + studentId + "\".");
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to search for user.")));
    }

    private User extractFirstUser(QuerySnapshot snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return null;
        }
        DocumentSnapshot doc = snapshot.getDocuments().get(0);
        User user = doc.toObject(User.class);
        if (user != null) {
            user.setUid(doc.getId());
        }
        return user;
    }

    private FirebaseFirestore requireFirestore() {
        if (db == null) {
            db = FirebaseFirestore.getInstance();
        }
        return db;
    }
}
