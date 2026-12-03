package com.example.teamtrack.repository;

import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.FirebaseErrorMapper;
import com.example.teamtrack.util.ProgressUtils;
import com.example.teamtrack.util.ValidationUtils;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides Cloud Firestore CRUD operations for {@code tasks}.
 */
public class TaskRepository {

    private static TaskRepository instance;

    private final FirebaseFirestore db;

    private TaskRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public static synchronized TaskRepository getInstance() {
        if (instance == null) {
            instance = new TaskRepository();
        }
        return instance;
    }

    private String requireAuthenticatedUid(DataCallback<?> callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onError("Authentication required. Please log in again.");
            return null;
        }
        return user.getUid();
    }

    public void getTasksForProject(String projectId, DataCallback<List<TaskItem>> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        db.collection(Constants.COLLECTION_TASKS)
                .whereEqualTo(Constants.FIELD_PROJECT_ID, projectId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<TaskItem> tasks = parseSnapshot(snapshot);
                    sortTasksByDeadline(tasks);
                    callback.onSuccess(tasks);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load project tasks.")));
    }

    public void getTasksForProjects(List<String> projectIds, DataCallback<List<TaskItem>> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectIds == null || projectIds.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }
        List<Task<QuerySnapshot>> queries = new ArrayList<>();
        for (String pid : projectIds) {
            if (pid != null && !pid.trim().isEmpty()) {
                queries.add(
                        db.collection(Constants.COLLECTION_TASKS)
                                .whereEqualTo(Constants.FIELD_PROJECT_ID, pid)
                                .get()
                );
            }
        }
        if (queries.isEmpty()) {
            callback.onSuccess(new ArrayList<>());
            return;
        }

        Tasks.whenAllComplete(queries)
                .addOnSuccessListener(completedTasks -> {
                    Map<String, TaskItem> merged = new LinkedHashMap<>();
                    int successfulQueries = 0;
                    Exception firstError = null;

                    for (Task<?> queryTask : completedTasks) {
                        if (queryTask.isSuccessful()) {
                            successfulQueries++;
                            Object result = queryTask.getResult();
                            if (result instanceof QuerySnapshot) {
                                for (TaskItem item : parseSnapshot((QuerySnapshot) result)) {
                                    merged.put(item.getId(), item);
                                }
                            }
                        } else if (firstError == null) {
                            firstError = queryTask.getException();
                        }
                    }

                    if (successfulQueries == 0 && firstError != null) {
                        callback.onError(
                                FirebaseErrorMapper.getErrorMessage(firstError, "Failed to load tasks.")
                        );
                        return;
                    }

                    List<TaskItem> list = new ArrayList<>(merged.values());
                    sortTasksByDeadline(list);
                    callback.onSuccess(list);
                });
    }

    public void getTasksAssignedToUser(String uid, DataCallback<List<TaskItem>> callback) {
        String currentUid = requireAuthenticatedUid(callback);
        if (currentUid == null) {
            return;
        }
        if (uid == null || !currentUid.equals(uid)) {
            callback.onError("Authenticated user mismatch.");
            return;
        }
        db.collection(Constants.COLLECTION_TASKS)
                .whereEqualTo(Constants.FIELD_ASSIGNED_TO, currentUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<TaskItem> tasks = parseSnapshot(snapshot);
                    sortTasksByDeadline(tasks);
                    callback.onSuccess(tasks);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load your tasks.")));
    }

    public void getTaskById(String taskId, DataCallback<TaskItem> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (taskId == null || taskId.trim().isEmpty()) {
            callback.onError("Invalid task ID.");
            return;
        }
        db.collection(Constants.COLLECTION_TASKS)
                .document(taskId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onError("Task not found.");
                        return;
                    }
                    TaskItem task = doc.toObject(TaskItem.class);
                    if (task == null) {
                        callback.onError("Unable to read task data.");
                        return;
                    }
                    task.setId(doc.getId());
                    callback.onSuccess(task);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load task details.")));
    }

    public void createTask(TaskItem task, DataCallback<String> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (!isValidTaskPayload(task, callback)) {
            return;
        }
        DocumentReference docRef = db.collection(Constants.COLLECTION_TASKS).document();

        Map<String, Object> taskMap = buildTaskPayload(task);
        taskMap.put(Constants.FIELD_CREATED_AT, Timestamp.now());

        docRef.set(taskMap)
                .addOnSuccessListener(unused -> callback.onSuccess(docRef.getId()))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to create task.")));
    }

    public void updateTask(TaskItem task, DataCallback<Void> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (task == null || task.getId() == null || task.getId().trim().isEmpty()) {
            callback.onError("Invalid task ID.");
            return;
        }
        if (!isValidTaskPayload(task, callback)) {
            return;
        }
        Map<String, Object> updates = buildTaskPayload(task);
        db.collection(Constants.COLLECTION_TASKS)
                .document(task.getId())
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to update task.")));
    }

    public void updateTaskProgressAndStatus(
            String taskId,
            int progress,
            String status,
            DataCallback<Void> callback
    ) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (taskId == null || taskId.trim().isEmpty()) {
            callback.onError("Invalid task ID.");
            return;
        }
        int clampedProgress = ValidationUtils.clampProgress(progress);
        boolean isCompleted = Constants.STATUS_COMPLETED.equalsIgnoreCase(status)
                || clampedProgress >= 100;
        if (isCompleted) {
            clampedProgress = 100;
        }
        String resolvedStatus = ProgressUtils.resolveStatusFromProgress(clampedProgress, isCompleted);

        Map<String, Object> updates = new HashMap<>();
        updates.put(Constants.FIELD_PROGRESS, clampedProgress);
        updates.put(Constants.FIELD_STATUS, resolvedStatus);

        db.collection(Constants.COLLECTION_TASKS)
                .document(taskId)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to update task status.")));
    }

    public void deleteTask(String taskId, DataCallback<Void> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (taskId == null || taskId.trim().isEmpty()) {
            callback.onError("Invalid task ID.");
            return;
        }
        db.collection(Constants.COLLECTION_TASKS)
                .document(taskId)
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to delete task.")));
    }

    private boolean isValidTaskPayload(TaskItem task, DataCallback<?> callback) {
        if (task == null || ValidationUtils.isBlank(task.getTitle())) {
            callback.onError("Task title is required.");
            return false;
        }
        if (ValidationUtils.isBlank(task.getProjectId())) {
            callback.onError("Project is required for every task.");
            return false;
        }
        if (ValidationUtils.isBlank(task.getAssignedTo())) {
            callback.onError("An assigned team member is required.");
            return false;
        }
        return true;
    }

    private Map<String, Object> buildTaskPayload(TaskItem task) {
        int clampedProgress = ValidationUtils.clampProgress(task.getProgress());
        boolean isCompleted = Constants.STATUS_COMPLETED.equalsIgnoreCase(task.getStatus())
                || clampedProgress >= 100;
        if (isCompleted) {
            clampedProgress = 100;
        }
        String normalizedStatus = isCompleted
                ? Constants.STATUS_COMPLETED
                : (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(task.getStatus())
                ? Constants.STATUS_IN_PROGRESS
                : Constants.STATUS_TODO);

        Map<String, Object> map = new HashMap<>();
        map.put(Constants.FIELD_TITLE, task.getTitle().trim());
        map.put(Constants.FIELD_DESCRIPTION, task.getDescription().trim());
        map.put(Constants.FIELD_PROJECT_ID, task.getProjectId());
        map.put(Constants.FIELD_ASSIGNED_TO, task.getAssignedTo());
        map.put(Constants.FIELD_PRIORITY, task.getPriority());
        map.put(Constants.FIELD_STATUS, normalizedStatus);
        map.put(Constants.FIELD_PROGRESS, clampedProgress);
        map.put(Constants.FIELD_DEADLINE, task.getDeadline());
        return map;
    }

    private List<TaskItem> parseSnapshot(QuerySnapshot snapshot) {
        List<TaskItem> list = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            TaskItem item = doc.toObject(TaskItem.class);
            if (item != null) {
                item.setId(doc.getId());
                list.add(item);
            }
        }
        return list;
    }

    private void sortTasksByDeadline(List<TaskItem> tasks) {
        tasks.sort((a, b) -> {
            if (a.isCompleted() != b.isCompleted()) {
                return a.isCompleted() ? 1 : -1;
            }
            Timestamp da = a.getDeadline();
            Timestamp db = b.getDeadline();
            if (da == null && db == null) {
                return a.getTitle().compareToIgnoreCase(b.getTitle());
            }
            if (da == null) return 1;
            if (db == null) return -1;
            return da.compareTo(db);
        });
    }
}
