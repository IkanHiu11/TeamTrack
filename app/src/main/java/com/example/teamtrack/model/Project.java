package com.example.teamtrack.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a group academic project stored in the Firestore {@code projects} collection.
 */
public class Project {

    private String id;
    private String projectName;
    private String description;
    private String ownerId;
    private List<String> memberIds;
    private String category;
    private Timestamp createdAt;

    public Project() {
        // Required empty constructor for Firestore deserialization.
        this.memberIds = new ArrayList<>();
    }

    public Project(
            String id,
            String projectName,
            String description,
            String ownerId,
            List<String> memberIds,
            String category,
            Timestamp createdAt
    ) {
        this.id = id;
        this.projectName = projectName;
        this.description = description;
        this.ownerId = ownerId;
        this.memberIds = memberIds != null ? new ArrayList<>(memberIds) : new ArrayList<>();
        this.category = category;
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

    public String getProjectName() {
        return projectName != null ? projectName : "";
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getDescription() {
        return description != null ? description : "";
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOwnerId() {
        return ownerId != null ? ownerId : "";
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public List<String> getMemberIds() {
        if (memberIds == null) {
            memberIds = new ArrayList<>();
        }
        return memberIds;
    }

    public void setMemberIds(List<String> memberIds) {
        this.memberIds = memberIds != null ? new ArrayList<>(memberIds) : new ArrayList<>();
    }

    public String getCategory() {
        return category != null ? category : "";
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
