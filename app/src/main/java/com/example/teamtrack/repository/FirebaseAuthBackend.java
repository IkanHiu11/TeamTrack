package com.example.teamtrack.repository;

import com.example.teamtrack.model.User;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.FirebaseErrorMapper;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Production {@link AuthBackend} backed by Firebase Authentication and Cloud Firestore transactions.
 */
final class FirebaseAuthBackend implements AuthBackend {

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    FirebaseAuthBackend() {
        this.auth = FirebaseAuth.getInstance();
        this.db = FirebaseFirestore.getInstance();
    }

    @Override
    public String getCurrentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    @Override
    public String getCurrentUserEmail() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.getEmail() != null
                ? user.getEmail().toLowerCase(Locale.ROOT)
                : "";
    }

    @Override
    public String getCurrentUserDisplayName() {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.getDisplayName() != null ? user.getDisplayName() : "";
    }

    @Override
    public boolean isLoggedIn() {
        return auth.getCurrentUser() != null;
    }

    @Override
    public void signOut() {
        auth.signOut();
    }

    @Override
    public void signIn(String email, String password, DataCallback<AuthIdentity> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError("Unable to retrieve authenticated user.");
                        return;
                    }
                    String userEmail = user.getEmail() != null
                            ? user.getEmail().toLowerCase(Locale.ROOT) : email;
                    String displayName = user.getDisplayName() != null ? user.getDisplayName() : "";
                    callback.onSuccess(new AuthIdentity(user.getUid(), userEmail, displayName));
                })
                .addOnFailureListener(e ->
                        callback.onError(FirebaseErrorMapper.getErrorMessage(e, "Login failed.")));
    }

    @Override
    public void createAuthUser(
            String email,
            String password,
            String displayName,
            DataCallback<AuthIdentity> callback
    ) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError("Registration succeeded, but user session was missing.");
                        return;
                    }
                    updateCurrentAuthDisplayName(displayName);
                    callback.onSuccess(new AuthIdentity(user.getUid(), email, displayName));
                })
                .addOnFailureListener(e ->
                        callback.onError(FirebaseErrorMapper.getErrorMessage(e, "Registration failed.")));
    }

    @Override
    public void deleteCurrentAuthUser(DataCallback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onSuccess(null);
            return;
        }
        user.delete()
                .addOnSuccessListener(unused -> {
                    auth.signOut();
                    callback.onSuccess(null);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to clean up pending account.")));
    }

    @Override
    public void updateCurrentAuthDisplayName(String displayName) {
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName)
                    .build();
            user.updateProfile(profileUpdate);
        }
    }

    @Override
    public void fetchUserProfileStatus(String uid, ProfileStatusCallback callback) {
        db.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            user.setUid(doc.getId());
                            callback.onProfileLoaded(user);
                            return;
                        }
                    }
                    callback.onIncompleteProfile(getCurrentUserEmail(), getCurrentUserDisplayName());
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load user profile.")));
    }

    @Override
    public void registerUserAndReserveStudentId(User user, TransactionCallback<User> callback) {
        saveUserWithAtomicStudentId(
                user.getUid(),
                user.getName(),
                user.getEmail(),
                user.getStudentId(),
                user.getCreatedAt() != null ? user.getCreatedAt() : Timestamp.now(),
                callback
        );
    }

    @Override
    public void updateProfileAndReserveStudentId(
            String uid,
            String name,
            String studentId,
            TransactionCallback<Void> callback
    ) {
        saveUserWithAtomicStudentId(
                uid,
                name,
                getCurrentUserEmail(),
                studentId,
                Timestamp.now(),
                new TransactionCallback<User>() {
                    @Override
                    public void onSuccess(User result) {
                        callback.onSuccess(null);
                    }

                    @Override
                    public void onConflict(String message) {
                        callback.onConflict(message);
                    }

                    @Override
                    public void onFailure(Exception error, String message) {
                        callback.onFailure(error, message);
                    }
                }
        );
    }

    private void saveUserWithAtomicStudentId(
            String uid,
            String name,
            String email,
            String studentId,
            Timestamp createdAt,
            TransactionCallback<User> callback
    ) {
        db.collection(Constants.COLLECTION_USERS)
                .whereEqualTo(Constants.FIELD_STUDENT_ID, studentId)
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && !snapshot.isEmpty()) {
                        DocumentSnapshot existing = snapshot.getDocuments().get(0);
                        if (!uid.equals(existing.getId())) {
                            callback.onConflict(
                                    "Student ID " + studentId
                                            + " is already registered to another account."
                            );
                            return;
                        }
                    }
                    executeAtomicReservationTransaction(
                            uid,
                            name,
                            email,
                            studentId,
                            createdAt,
                            callback
                    );
                })
                .addOnFailureListener(e -> callback.onFailure(
                        e,
                        FirebaseErrorMapper.getErrorMessage(
                                e,
                                "Unable to verify Student ID availability."
                        )
                ));
    }

    private void executeAtomicReservationTransaction(
            String uid,
            String name,
            String email,
            String studentId,
            Timestamp createdAt,
            TransactionCallback<User> callback
    ) {
        DocumentReference reservationRef = db.collection(Constants.COLLECTION_STUDENT_IDS)
                .document(studentId);
        DocumentReference userRef = db.collection(Constants.COLLECTION_USERS)
                .document(uid);

        db.runTransaction(transaction -> {
            DocumentSnapshot reservationSnap = transaction.get(reservationRef);
            DocumentSnapshot userSnap = transaction.get(userRef);

            if (reservationSnap.exists()) {
                String reservedUid = reservationSnap.getString(Constants.FIELD_UID);
                if (reservedUid == null || !uid.equals(reservedUid)) {
                    throw new StudentIdConflictException(
                            "Student ID " + studentId + " is already registered to another account."
                    );
                }
            }

            DocumentReference oldReservationRef = null;
            DocumentSnapshot oldReservationSnap = null;
            if (userSnap.exists()) {
                String existingStudentId = userSnap.getString(Constants.FIELD_STUDENT_ID);
                if (existingStudentId != null && !existingStudentId.trim().isEmpty()
                        && !existingStudentId.equals(studentId)) {
                    oldReservationRef = db.collection(Constants.COLLECTION_STUDENT_IDS)
                            .document(existingStudentId);
                    oldReservationSnap = transaction.get(oldReservationRef);
                }
            }

            if (oldReservationSnap != null && oldReservationSnap.exists()) {
                String oldOwner = oldReservationSnap.getString(Constants.FIELD_UID);
                if (uid.equals(oldOwner)) {
                    transaction.delete(oldReservationRef);
                }
            }

            if (!reservationSnap.exists()) {
                Map<String, Object> reservationMap = new HashMap<>();
                reservationMap.put(Constants.FIELD_UID, uid);
                reservationMap.put(Constants.FIELD_CREATED_AT, Timestamp.now());
                transaction.set(reservationRef, reservationMap);
            }

            if (!userSnap.exists()) {
                Map<String, Object> userMap = new HashMap<>();
                userMap.put(Constants.FIELD_NAME, name);
                userMap.put(Constants.FIELD_EMAIL, email);
                userMap.put(Constants.FIELD_STUDENT_ID, studentId);
                userMap.put(Constants.FIELD_CREATED_AT, createdAt);
                transaction.set(userRef, userMap);
                return new User(uid, name, email, studentId, createdAt);
            } else {
                Map<String, Object> updates = new HashMap<>();
                updates.put(Constants.FIELD_NAME, name);
                updates.put(Constants.FIELD_STUDENT_ID, studentId);
                transaction.update(userRef, updates);

                String preservedEmail = userSnap.getString(Constants.FIELD_EMAIL);
                Timestamp preservedCreatedAt = userSnap.getTimestamp(Constants.FIELD_CREATED_AT);
                return new User(
                        uid,
                        name,
                        preservedEmail != null ? preservedEmail : email,
                        studentId,
                        preservedCreatedAt != null ? preservedCreatedAt : createdAt
                );
            }
        }).addOnSuccessListener(callback::onSuccess)
                .addOnFailureListener(e -> handleTransactionFailure(e, studentId, callback));
    }

    private void handleTransactionFailure(
            Exception e,
            String studentId,
            TransactionCallback<?> callback
    ) {
        if (e instanceof StudentIdConflictException) {
            callback.onConflict(e.getMessage());
            return;
        }
        if (e != null && e.getCause() instanceof StudentIdConflictException) {
            callback.onConflict(e.getCause().getMessage());
            return;
        }
        if (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode()
                == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
            callback.onConflict(
                    "Student ID " + studentId + " is already registered to another account."
            );
            return;
        }
        callback.onFailure(
                e,
                FirebaseErrorMapper.getErrorMessage(e, "Failed to save profile and Student ID.")
        );
    }
}
