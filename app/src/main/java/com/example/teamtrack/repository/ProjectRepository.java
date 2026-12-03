package com.example.teamtrack.repository;

import com.example.teamtrack.model.Project;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.FirebaseErrorMapper;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides Cloud Firestore CRUD and membership operations for {@code projects}.
 */
public class ProjectRepository {

    private static final int MAX_BATCH_OPERATIONS = 450;

    private static ProjectRepository instance;

    private final FirebaseFirestore db;

    private ProjectRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public static synchronized ProjectRepository getInstance() {
        if (instance == null) {
            instance = new ProjectRepository();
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

    public void getUserProjects(String uid, DataCallback<List<Project>> callback) {
        String currentUid = requireAuthenticatedUid(callback);
        if (currentUid == null) {
            return;
        }
        if (uid == null || !currentUid.equals(uid)) {
            callback.onError("Authenticated user mismatch.");
            return;
        }
        db.collection(Constants.COLLECTION_PROJECTS)
                .whereArrayContains(Constants.FIELD_MEMBER_IDS, currentUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Project> projects = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Project project = doc.toObject(Project.class);
                        if (project != null) {
                            project.setId(doc.getId());
                            projects.add(project);
                        }
                    }
                    projects.sort((a, b) -> {
                        Timestamp ta = a.getCreatedAt();
                        Timestamp tb = b.getCreatedAt();
                        if (ta == null && tb == null) {
                            return a.getProjectName().compareToIgnoreCase(b.getProjectName());
                        }
                        if (ta == null) return 1;
                        if (tb == null) return -1;
                        return tb.compareTo(ta);
                    });
                    callback.onSuccess(projects);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load projects.")));
    }

    public void getProjectById(String projectId, DataCallback<Project> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()) {
            callback.onError("Invalid project ID.");
            return;
        }
        db.collection(Constants.COLLECTION_PROJECTS)
                .document(projectId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        callback.onError("Project not found.");
                        return;
                    }
                    Project project = doc.toObject(Project.class);
                    if (project == null) {
                        callback.onError("Unable to read project data.");
                        return;
                    }
                    project.setId(doc.getId());
                    callback.onSuccess(project);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to load project details.")));
    }

    public void createProject(
            String projectName,
            String description,
            String category,
            String ownerId,
            DataCallback<String> callback
    ) {
        String currentUid = requireAuthenticatedUid(callback);
        if (currentUid == null) {
            return;
        }
        String resolvedOwnerId = currentUid;
        DocumentReference docRef = db.collection(Constants.COLLECTION_PROJECTS).document();

        Map<String, Object> projectMap = new HashMap<>();
        projectMap.put(Constants.FIELD_PROJECT_NAME, projectName.trim());
        projectMap.put(Constants.FIELD_DESCRIPTION, description.trim());
        projectMap.put(Constants.FIELD_OWNER_ID, resolvedOwnerId);
        projectMap.put(Constants.FIELD_MEMBER_IDS, Collections.singletonList(resolvedOwnerId));
        projectMap.put(Constants.FIELD_CATEGORY, category);
        projectMap.put(Constants.FIELD_CREATED_AT, Timestamp.now());

        docRef.set(projectMap)
                .addOnSuccessListener(unused -> callback.onSuccess(docRef.getId()))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to create project.")));
    }

    public void updateProject(
            String projectId,
            String projectName,
            String description,
            String category,
            DataCallback<Void> callback
    ) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()) {
            callback.onError("Invalid project ID.");
            return;
        }
        Map<String, Object> updates = new HashMap<>();
        updates.put(Constants.FIELD_PROJECT_NAME, projectName.trim());
        updates.put(Constants.FIELD_DESCRIPTION, description.trim());
        updates.put(Constants.FIELD_CATEGORY, category);

        db.collection(Constants.COLLECTION_PROJECTS)
                .document(projectId)
                .update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to update project.")));
    }

    public void addMemberToProject(String projectId, String memberUid, DataCallback<Void> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()
                || memberUid == null || memberUid.trim().isEmpty()) {
            callback.onError("Invalid project or member identifier.");
            return;
        }
        db.collection(Constants.COLLECTION_PROJECTS)
                .document(projectId)
                .update(Constants.FIELD_MEMBER_IDS, FieldValue.arrayUnion(memberUid))
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to add project member.")));
    }

    /**
     * Removes a non-owner member from the project and reassigns any project tasks currently
     * assigned to them back to the project owner so no orphaned tasks remain.
     */
    public void removeMemberFromProject(
            String projectId,
            String memberUid,
            String ownerId,
            DataCallback<Void> callback
    ) {
        String currentUid = requireAuthenticatedUid(callback);
        if (currentUid == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()
                || memberUid == null || memberUid.trim().isEmpty()) {
            callback.onError("Invalid project or member identifier.");
            return;
        }
        if (memberUid.equals(ownerId)) {
            callback.onError("The project owner cannot be removed.");
            return;
        }

        String fallbackAssignee = (ownerId != null && !ownerId.trim().isEmpty())
                ? ownerId : currentUid;

        db.collection(Constants.COLLECTION_TASKS)
                .whereEqualTo(Constants.FIELD_PROJECT_ID, projectId)
                .get()
                .addOnSuccessListener(taskSnap -> {
                    List<DocumentReference> taskRefs = new ArrayList<>();
                    for (DocumentSnapshot taskDoc : taskSnap.getDocuments()) {
                        String assignee = taskDoc.getString(Constants.FIELD_ASSIGNED_TO);
                        if (memberUid.equals(assignee)) {
                            taskRefs.add(taskDoc.getReference());
                        }
                    }
                    commitReassignAndRemoveBatches(
                            projectId,
                            memberUid,
                            fallbackAssignee,
                            taskRefs,
                            0,
                            callback
                    );
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(
                                e,
                                "Failed to check member's assigned tasks."
                        )));
    }

    private void commitReassignAndRemoveBatches(
            String projectId,
            String memberUid,
            String fallbackAssignee,
            List<DocumentReference> taskRefs,
            int startIndex,
            DataCallback<Void> callback
    ) {
        WriteBatch batch = db.batch();
        int endIndex = Math.min(startIndex + MAX_BATCH_OPERATIONS, taskRefs.size());
        for (int i = startIndex; i < endIndex; i++) {
            batch.update(taskRefs.get(i), Constants.FIELD_ASSIGNED_TO, fallbackAssignee);
        }

        boolean isFinalBatch = endIndex >= taskRefs.size();
        if (isFinalBatch) {
            batch.update(
                    db.collection(Constants.COLLECTION_PROJECTS).document(projectId),
                    Constants.FIELD_MEMBER_IDS,
                    FieldValue.arrayRemove(memberUid)
            );
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (isFinalBatch) {
                        callback.onSuccess(null);
                    } else {
                        commitReassignAndRemoveBatches(
                                projectId,
                                memberUid,
                                fallbackAssignee,
                                taskRefs,
                                endIndex,
                                callback
                        );
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to remove project member.")));
    }

    /**
     * Deletes all tasks linked to the project in chunked batches (safe for any task count)
     * and deletes the project document in the final batch.
     */
    public void deleteProjectWithTasks(String projectId, DataCallback<Void> callback) {
        if (requireAuthenticatedUid(callback) == null) {
            return;
        }
        if (projectId == null || projectId.trim().isEmpty()) {
            callback.onError("Invalid project ID.");
            return;
        }
        db.collection(Constants.COLLECTION_TASKS)
                .whereEqualTo(Constants.FIELD_PROJECT_ID, projectId)
                .get()
                .addOnSuccessListener(taskSnap -> {
                    List<DocumentReference> taskRefs = new ArrayList<>();
                    for (DocumentSnapshot taskDoc : taskSnap.getDocuments()) {
                        taskRefs.add(taskDoc.getReference());
                    }
                    commitDeleteBatches(projectId, taskRefs, 0, callback);
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to delete project tasks.")));
    }

    private void commitDeleteBatches(
            String projectId,
            List<DocumentReference> taskRefs,
            int startIndex,
            DataCallback<Void> callback
    ) {
        WriteBatch batch = db.batch();
        int endIndex = Math.min(startIndex + MAX_BATCH_OPERATIONS, taskRefs.size());
        for (int i = startIndex; i < endIndex; i++) {
            batch.delete(taskRefs.get(i));
        }

        boolean isFinalBatch = endIndex >= taskRefs.size();
        if (isFinalBatch) {
            batch.delete(db.collection(Constants.COLLECTION_PROJECTS).document(projectId));
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (isFinalBatch) {
                        callback.onSuccess(null);
                    } else {
                        commitDeleteBatches(projectId, taskRefs, endIndex, callback);
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        FirebaseErrorMapper.getErrorMessage(e, "Failed to delete project.")));
    }
}
