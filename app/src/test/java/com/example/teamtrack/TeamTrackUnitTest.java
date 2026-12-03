package com.example.teamtrack;

import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.model.User;
import com.example.teamtrack.repository.AuthBackend;
import com.example.teamtrack.repository.AuthRepository;
import com.example.teamtrack.repository.DataCallback;
import com.example.teamtrack.repository.ProfileStatusCallback;
import com.example.teamtrack.repository.RegistrationCallback;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.DateUtils;
import com.example.teamtrack.util.ProgressUtils;
import com.example.teamtrack.util.ValidationUtils;
import com.google.firebase.Timestamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests verifying TeamTrack's Student ID validation, atomic uniqueness reservation,
 * concurrent registration safety, recovery handling, and core task/project logic.
 */
public class TeamTrackUnitTest {

    @Test
    public void studentIdValidation_acceptsDigitsOnly() {
        assertTrue(ValidationUtils.isValidStudentId("2026000001"));
        assertTrue(ValidationUtils.isValidStudentId("0012345"));
        assertTrue(ValidationUtils.isValidStudentId("9"));
        assertNull(ValidationUtils.getStudentIdValidationError("2026000001"));
    }

    @Test
    public void studentIdValidation_rejectsLetters() {
        assertFalse(ValidationUtils.isValidStudentId("DEMO001"));
        assertFalse(ValidationUtils.isValidStudentId("2026A00001"));
        assertFalse(ValidationUtils.isValidStudentId("abc"));
        assertNotNull(ValidationUtils.getStudentIdValidationError("DEMO001"));
    }

    @Test
    public void studentIdValidation_rejectsSpacesAndSpecialCharacters() {
        assertFalse(ValidationUtils.isValidStudentId("2026 000001"));
        assertFalse(ValidationUtils.isValidStudentId(" 2026000001"));
        assertFalse(ValidationUtils.isValidStudentId("2026000001 "));
        assertFalse(ValidationUtils.isValidStudentId("2026-000001"));
        assertFalse(ValidationUtils.isValidStudentId("2026_000001"));
        assertFalse(ValidationUtils.isValidStudentId("2026@001"));
        assertNotNull(ValidationUtils.getStudentIdValidationError("2026 000001"));
        assertNotNull(ValidationUtils.getStudentIdValidationError("2026-000001"));
    }

    @Test
    public void studentIdValidation_rejectsEmptyValues() {
        assertFalse(ValidationUtils.isValidStudentId(null));
        assertFalse(ValidationUtils.isValidStudentId(""));
        assertFalse(ValidationUtils.isValidStudentId("   "));
        assertEquals("Student ID is required", ValidationUtils.getStudentIdValidationError(""));
        assertEquals("Student ID is required", ValidationUtils.getStudentIdValidationError("   "));
    }

    @Test
    public void registration_rejectsDuplicateStudentIdAndLeavesExistingProfileUnchanged() {
        SharedFirestoreStore store = new SharedFirestoreStore();
        AuthRepository repoA = AuthRepository.createForTesting(new SimulatedAuthBackend(store));
        AuthRepository repoB = AuthRepository.createForTesting(new SimulatedAuthBackend(store));

        final User[] firstUser = new User[1];
        repoA.register("Alice Tan", "2026000001", "alice@uni.edu", "password123",
                new RegistrationCallback() {
                    @Override
                    public void onSuccess(User user) {
                        firstUser[0] = user;
                    }

                    @Override
                    public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                    }

                    @Override
                    public void onRecoveryNeeded(String message) {
                    }

                    @Override
                    public void onError(String message) {
                    }
                });

        assertNotNull(firstUser[0]);
        assertEquals("2026000001", store.studentIds.get("2026000001") != null ? "2026000001" : null);
        assertEquals(firstUser[0].getUid(), store.studentIds.get("2026000001"));

        final String[] conflictMessage = new String[1];
        final boolean[] recoveryFlag = new boolean[]{true};
        repoB.register("Bob Lee", "2026000001", "bob@uni.edu", "password123",
                new RegistrationCallback() {
                    @Override
                    public void onSuccess(User user) {
                    }

                    @Override
                    public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                        conflictMessage[0] = message;
                        recoveryFlag[0] = recoveryModeRequired;
                    }

                    @Override
                    public void onRecoveryNeeded(String message) {
                    }

                    @Override
                    public void onError(String message) {
                    }
                });

        assertNotNull(conflictMessage[0]);
        assertFalse(recoveryFlag[0]);
        assertFalse(repoB.isLoggedIn());
        assertEquals(1, store.users.size());
        assertEquals("Alice Tan", store.users.get(firstUser[0].getUid()).getName());
        assertEquals("2026000001", store.users.get(firstUser[0].getUid()).getStudentId());
        assertEquals(firstUser[0].getUid(), store.studentIds.get("2026000001"));
    }

    @Test
    public void registration_allowsOnlyOneWinnerForSimultaneousAttempts() throws InterruptedException {
        SharedFirestoreStore store = new SharedFirestoreStore();
        AuthRepository repoA = AuthRepository.createForTesting(new SimulatedAuthBackend(store));
        AuthRepository repoB = AuthRepository.createForTesting(new SimulatedAuthBackend(store));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<User> winners = Collections.synchronizedList(new ArrayList<>());

        Runnable taskA = () -> {
            ready.countDown();
            try {
                start.await();
            } catch (InterruptedException ignored) {
            }
            repoA.register("Student One", "2026000001", "one@uni.edu", "secret123",
                    new RegistrationCallback() {
                        @Override
                        public void onSuccess(User user) {
                            successCount.incrementAndGet();
                            winners.add(user);
                            done.countDown();
                        }

                        @Override
                        public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                            conflictCount.incrementAndGet();
                            done.countDown();
                        }

                        @Override
                        public void onRecoveryNeeded(String message) {
                            done.countDown();
                        }

                        @Override
                        public void onError(String message) {
                            done.countDown();
                        }
                    });
        };

        Runnable taskB = () -> {
            ready.countDown();
            try {
                start.await();
            } catch (InterruptedException ignored) {
            }
            repoB.register("Student Two", "2026000001", "two@uni.edu", "secret123",
                    new RegistrationCallback() {
                        @Override
                        public void onSuccess(User user) {
                            successCount.incrementAndGet();
                            winners.add(user);
                            done.countDown();
                        }

                        @Override
                        public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                            conflictCount.incrementAndGet();
                            done.countDown();
                        }

                        @Override
                        public void onRecoveryNeeded(String message) {
                            done.countDown();
                        }

                        @Override
                        public void onError(String message) {
                            done.countDown();
                        }
                    });
        };

        pool.submit(taskA);
        pool.submit(taskB);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        assertTrue(done.await(5, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, successCount.get());
        assertEquals(1, conflictCount.get());
        assertEquals(1, store.users.size());
        assertEquals(1, store.studentIds.size());
        assertEquals(winners.get(0).getUid(), store.studentIds.get("2026000001"));
    }

    @Test
    public void profileUpdateAndRecovery_preserveExistingUserProfiles() {
        SharedFirestoreStore store = new SharedFirestoreStore();
        AuthRepository repoExisting = AuthRepository.createForTesting(new SimulatedAuthBackend(store));
        SimulatedAuthBackend failingBackend = new SimulatedAuthBackend(store);
        AuthRepository repoNew = AuthRepository.createForTesting(failingBackend);

        // Seed existing user with 2026000001
        final User[] existingUser = new User[1];
        repoExisting.register("Existing User", "2026000001", "existing@uni.edu", "secret123",
                new RegistrationCallback() {
                    @Override
                    public void onSuccess(User user) {
                        existingUser[0] = user;
                    }

                    @Override
                    public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                    }

                    @Override
                    public void onRecoveryNeeded(String message) {
                    }

                    @Override
                    public void onError(String message) {
                    }
                });
        assertNotNull(existingUser[0]);

        // Auth succeeds, Firestore transaction fails transiently -> triggers recovery mode
        failingBackend.failNextTransaction = true;
        final boolean[] recoveryTriggered = new boolean[1];
        repoNew.register("New User", "2026000002", "new@uni.edu", "secret123",
                new RegistrationCallback() {
                    @Override
                    public void onSuccess(User user) {
                    }

                    @Override
                    public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
                    }

                    @Override
                    public void onRecoveryNeeded(String message) {
                        recoveryTriggered[0] = true;
                    }

                    @Override
                    public void onError(String message) {
                    }
                });

        assertTrue(recoveryTriggered[0]);
        assertTrue(repoNew.isLoggedIn());
        assertNull(store.users.get(repoNew.getCurrentUid()));

        // Completing pending profile succeeds without recreating Auth account
        failingBackend.failNextTransaction = false;
        final User[] recoveredUser = new User[1];
        repoNew.completePendingProfile("New User", "2026000002", new RegistrationCallback() {
            @Override
            public void onSuccess(User user) {
                recoveredUser[0] = user;
            }

            @Override
            public void onStudentIdConflict(String message, boolean recoveryModeRequired) {
            }

            @Override
            public void onRecoveryNeeded(String message) {
            }

            @Override
            public void onError(String message) {
            }
        });

        assertNotNull(recoveredUser[0]);
        assertEquals("2026000002", recoveredUser[0].getStudentId());

        // Attempting to hijack existing user's Student ID via Profile update is rejected
        final String[] updateError = new String[1];
        repoNew.updateUserProfile(
                recoveredUser[0].getUid(),
                "New User",
                "2026000001",
                new DataCallback<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                    }

                    @Override
                    public void onError(String message) {
                        updateError[0] = message;
                    }
                }
        );

        assertNotNull(updateError[0]);
        assertEquals("Existing User", store.users.get(existingUser[0].getUid()).getName());
        assertEquals("2026000001", store.users.get(existingUser[0].getUid()).getStudentId());
        assertEquals("2026000002", store.users.get(recoveredUser[0].getUid()).getStudentId());
        assertEquals(existingUser[0].getUid(), store.studentIds.get("2026000001"));
        assertEquals(recoveredUser[0].getUid(), store.studentIds.get("2026000002"));
    }

    @Test
    public void validationUtils_checksEmailPasswordAndProgressBounds() {
        assertTrue(ValidationUtils.isValidEmail("student@university.edu"));
        assertFalse(ValidationUtils.isValidEmail("invalid-email"));
        assertFalse(ValidationUtils.isValidEmail(" "));

        assertTrue(ValidationUtils.isValidPassword("secret123"));
        assertFalse(ValidationUtils.isValidPassword("12345"));

        assertTrue(ValidationUtils.doPasswordsMatch("secret123", "secret123"));
        assertFalse(ValidationUtils.doPasswordsMatch("secret123", "secret124"));

        assertEquals(0, ValidationUtils.clampProgress(-10));
        assertEquals(100, ValidationUtils.clampProgress(140));
        assertEquals(65, ValidationUtils.clampProgress(65));
    }

    @Test
    public void progressUtils_computesDashboardAndProjectStats() {
        Project p1 = new Project(
                "p1",
                "Mobile App",
                "Android group project",
                "u1",
                Arrays.asList("u1", "u2"),
                "Mobile Development",
                Timestamp.now()
        );
        Project p2 = new Project(
                "p2",
                "Research Paper",
                "ML survey",
                "u1",
                Collections.singletonList("u1"),
                "Research",
                Timestamp.now()
        );

        TaskItem t1 = new TaskItem(
                "t1", "Auth", "Login", "p1", "u1",
                Constants.PRIORITY_HIGH, Constants.STATUS_COMPLETED, 100,
                Timestamp.now(), Timestamp.now()
        );
        TaskItem t2 = new TaskItem(
                "t2", "Dashboard", "UI", "p1", "u2",
                Constants.PRIORITY_MEDIUM, Constants.STATUS_IN_PROGRESS, 50,
                Timestamp.now(), Timestamp.now()
        );
        TaskItem t3 = new TaskItem(
                "t3", "Abstract", "Draft", "p2", "u1",
                Constants.PRIORITY_LOW, Constants.STATUS_TODO, 0,
                Timestamp.now(), Timestamp.now()
        );

        DashboardStats overall = ProgressUtils.computeDashboardStats(
                Arrays.asList(p1, p2),
                Arrays.asList(t1, t2, t3)
        );
        assertEquals(2, overall.getTotalProjects());
        assertEquals(3, overall.getTotalTasks());
        assertEquals(1, overall.getCompletedTasks());
        assertEquals(2, overall.getPendingTasks());
        assertEquals(50, overall.getOverallProgress());

        Map<String, DashboardStats> perProject = ProgressUtils.computeProjectStatsMap(
                Arrays.asList(p1, p2),
                Arrays.asList(t1, t2, t3)
        );
        assertEquals(75, perProject.get("p1").getOverallProgress());
        assertEquals(2, perProject.get("p1").getTotalTasks());
        assertEquals(0, perProject.get("p2").getOverallProgress());
    }

    @Test
    public void progressUtils_synchronizesStatusAndProgress() {
        assertEquals(
                Constants.STATUS_COMPLETED,
                ProgressUtils.resolveStatusFromProgress(40, true)
        );
        assertEquals(
                Constants.STATUS_COMPLETED,
                ProgressUtils.resolveStatusFromProgress(100, false)
        );
        assertEquals(
                Constants.STATUS_IN_PROGRESS,
                ProgressUtils.resolveStatusFromProgress(35, false)
        );
        assertEquals(
                Constants.STATUS_TODO,
                ProgressUtils.resolveStatusFromProgress(0, false)
        );

        assertEquals(100, ProgressUtils.resolveProgressForStatus(Constants.STATUS_COMPLETED, 20));
        assertEquals(0, ProgressUtils.resolveProgressForStatus(Constants.STATUS_TODO, 80));
        assertEquals(50, ProgressUtils.resolveProgressForStatus(Constants.STATUS_IN_PROGRESS, 100));
        assertEquals(42, ProgressUtils.resolveProgressForStatus(Constants.STATUS_IN_PROGRESS, 42));
    }

    @Test
    public void dateUtils_detectsOverdueOnlyForIncompleteTasks() {
        long twoDaysAgoMs = System.currentTimeMillis() - (2L * 24L * 60L * 60L * 1000L);
        Timestamp pastDeadline = new Timestamp(new Date(twoDaysAgoMs));

        assertTrue(DateUtils.isOverdue(pastDeadline, Constants.STATUS_TODO));
        assertTrue(DateUtils.isOverdue(pastDeadline, Constants.STATUS_IN_PROGRESS));
        assertFalse(DateUtils.isOverdue(pastDeadline, Constants.STATUS_COMPLETED));
    }

    @Test
    public void demoAccountAndCategories_satisfyApplicationRules() {
        assertTrue(ValidationUtils.isValidEmail(Constants.DEMO_EMAIL));
        assertTrue(ValidationUtils.isValidStudentId(Constants.DEMO_STUDENT_ID));
        assertTrue(ValidationUtils.isValidPassword(Constants.DEMO_PASSWORD));
        assertFalse(ValidationUtils.isBlank(Constants.DEMO_NAME));
        assertTrue(Arrays.asList(Constants.PROJECT_CATEGORIES).contains("Academic"));
    }

    @Test
    public void userModel_generatesInitialsAndLabel() {
        User user = new User("u1", "Alex Kim", "alex@uni.edu", "2026000001", Timestamp.now());
        assertEquals("AK", user.getInitials());
        assertEquals("Alex Kim (2026000001)", user.getDisplayLabel());
    }

    /**
     * Thread-safe in-memory store simulating Firestore's atomic transaction semantics on
     * {@code users} and {@code studentIds}.
     */
    private static final class SharedFirestoreStore {
        private final AtomicInteger uidCounter = new AtomicInteger(1);
        final Map<String, String> authEmails = Collections.synchronizedMap(new HashMap<>());
        final Map<String, User> users = Collections.synchronizedMap(new HashMap<>());
        final Map<String, String> studentIds = Collections.synchronizedMap(new HashMap<>());

        synchronized String createAuthAccount(String email) {
            if (authEmails.containsKey(email)) {
                return null;
            }
            String uid = "uid-" + uidCounter.getAndIncrement();
            authEmails.put(email, uid);
            return uid;
        }

        synchronized void deleteAuthAccount(String email) {
            authEmails.remove(email);
        }

        synchronized User runRegistrationTransaction(User user) throws IllegalStateException {
            String studentId = user.getStudentId();
            String uid = user.getUid();

            for (Map.Entry<String, User> entry : users.entrySet()) {
                if (!uid.equals(entry.getKey())
                        && studentId.equals(entry.getValue().getStudentId())) {
                    throw new IllegalStateException(
                            "Student ID " + studentId + " is already registered to another account."
                    );
                }
            }

            String reservedOwner = studentIds.get(studentId);
            if (reservedOwner != null && !uid.equals(reservedOwner)) {
                throw new IllegalStateException(
                        "Student ID " + studentId + " is already registered to another account."
                );
            }

            User existingUser = users.get(uid);
            if (existingUser != null && !existingUser.getStudentId().isEmpty()
                    && !existingUser.getStudentId().equals(studentId)) {
                String oldOwner = studentIds.get(existingUser.getStudentId());
                if (uid.equals(oldOwner)) {
                    studentIds.remove(existingUser.getStudentId());
                }
            }

            studentIds.putIfAbsent(studentId, uid);
            User saved = new User(
                    uid,
                    user.getName(),
                    user.getEmail(),
                    studentId,
                    user.getCreatedAt()
            );
            users.put(uid, saved);
            return saved;
        }

        synchronized void runProfileUpdateTransaction(
                String uid,
                String name,
                String studentId,
                String fallbackEmail
        ) throws IllegalStateException {
            User dummy = new User(uid, name, fallbackEmail, studentId, Timestamp.now());
            User existing = users.get(uid);
            if (existing != null) {
                dummy.setEmail(existing.getEmail());
                dummy.setCreatedAt(existing.getCreatedAt());
            }
            runRegistrationTransaction(dummy);
        }
    }

    private static final class SimulatedAuthBackend implements AuthBackend {

        private final SharedFirestoreStore store;
        private AuthIdentity currentIdentity;
        boolean failNextTransaction = false;

        SimulatedAuthBackend(SharedFirestoreStore store) {
            this.store = store;
        }

        @Override
        public String getCurrentUid() {
            return currentIdentity != null ? currentIdentity.uid : null;
        }

        @Override
        public String getCurrentUserEmail() {
            return currentIdentity != null ? currentIdentity.email : "";
        }

        @Override
        public String getCurrentUserDisplayName() {
            return currentIdentity != null ? currentIdentity.displayName : "";
        }

        @Override
        public boolean isLoggedIn() {
            return currentIdentity != null;
        }

        @Override
        public void signOut() {
            currentIdentity = null;
        }

        @Override
        public void signIn(String email, String password, DataCallback<AuthIdentity> callback) {
            String uid = store.authEmails.get(email);
            if (uid == null) {
                callback.onError("Account not found.");
                return;
            }
            User existing = store.users.get(uid);
            String name = existing != null ? existing.getName() : "";
            currentIdentity = new AuthIdentity(uid, email, name);
            callback.onSuccess(currentIdentity);
        }

        @Override
        public void createAuthUser(
                String email,
                String password,
                String displayName,
                DataCallback<AuthIdentity> callback
        ) {
            String uid = store.createAuthAccount(email);
            if (uid == null) {
                callback.onError("An account with this email already exists.");
                return;
            }
            currentIdentity = new AuthIdentity(uid, email, displayName);
            callback.onSuccess(currentIdentity);
        }

        @Override
        public void deleteCurrentAuthUser(DataCallback<Void> callback) {
            if (currentIdentity != null) {
                store.deleteAuthAccount(currentIdentity.email);
                currentIdentity = null;
            }
            callback.onSuccess(null);
        }

        @Override
        public void updateCurrentAuthDisplayName(String displayName) {
            if (currentIdentity != null) {
                currentIdentity = new AuthIdentity(
                        currentIdentity.uid,
                        currentIdentity.email,
                        displayName
                );
            }
        }

        @Override
        public void fetchUserProfileStatus(String uid, ProfileStatusCallback callback) {
            User user = store.users.get(uid);
            if (user != null) {
                callback.onProfileLoaded(user);
            } else {
                callback.onIncompleteProfile(getCurrentUserEmail(), getCurrentUserDisplayName());
            }
        }

        @Override
        public void registerUserAndReserveStudentId(User user, TransactionCallback<User> callback) {
            if (failNextTransaction) {
                callback.onFailure(new RuntimeException("Simulated network failure"),
                        "Cloud Firestore unavailable.");
                return;
            }
            try {
                User saved = store.runRegistrationTransaction(user);
                callback.onSuccess(saved);
            } catch (IllegalStateException conflict) {
                callback.onConflict(conflict.getMessage());
            }
        }

        @Override
        public void updateProfileAndReserveStudentId(
                String uid,
                String name,
                String studentId,
                TransactionCallback<Void> callback
        ) {
            if (failNextTransaction) {
                callback.onFailure(new RuntimeException("Simulated network failure"),
                        "Cloud Firestore unavailable.");
                return;
            }
            try {
                store.runProfileUpdateTransaction(uid, name, studentId, getCurrentUserEmail());
                callback.onSuccess(null);
            } catch (IllegalStateException conflict) {
                callback.onConflict(conflict.getMessage());
            }
        }
    }
}
