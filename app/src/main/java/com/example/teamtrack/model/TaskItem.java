package com.example.teamtrack.model;

import com.example.teamtrack.util.Constants;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

/**
 * Represents a project task stored in the Firestore {@code tasks} collection.
 */
public class TaskItem {

    private String id;
    private String title;
    private String description;
    private String projectId;
    private String assignedTo;
    private String priority;
    private String status;
    private int progress;
    private Timestamp deadline;
    private Timestamp createdAt;

    public TaskItem() {
        // Required empty constructor for Firestore deserialization.
    }

    public TaskItem(
            String id,
            String title,
            String description,
            String projectId,
            String assignedTo,
            String priority,
            String status,
            int progress,
            Timestamp deadline,
            Timestamp createdAt
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.projectId = projectId;
        this.assignedTo = assignedTo;
        this.priority = priority;
        this.status = status;
        this.progress = progress;
        this.deadline = deadline;
        this.createdAt = createdAt;
    }

    @Exclude
    public String getId() {
        return id;
    }

    @Exclude
    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getProjectId() {
        return projectId != null ? projectId : "";
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getAssignedTo() {
        return assignedTo != null ? assignedTo : "";
    }

    public void setAssignedTo(String assignedTo) {
        this.assignedTo = assignedTo;
    }

    public String getPriority() {
        return priority != null ? priority : Constants.PRIORITY_MEDIUM;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getStatus() {
        return status != null ? status : Constants.STATUS_TODO;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getProgress() {
        return Math.max(0, Math.min(100, progress));
    }

    public void setProgress(int progress) {
        this.progress = Math.max(0, Math.min(100, progress));
    }

    public Timestamp getDeadline() {
        return deadline;
    }

    public void setDeadline(Timestamp deadline) {
        this.deadline = deadline;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    @Exclude
    public boolean isCompleted() {
        return Constants.STATUS_COMPLETED.equalsIgnoreCase(getStatus()) || getProgress() >= 100;
    }
}
