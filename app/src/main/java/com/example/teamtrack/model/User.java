package com.example.teamtrack.model;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.Exclude;

/**
 * Represents a student user profile stored in the Firestore {@code users} collection.
 */
public class User {

    private String uid;
    private String name;
    private String email;
    private String studentId;
    private Timestamp createdAt;

    public User() {
        // Required empty constructor for Firestore deserialization.
    }

    public User(String uid, String name, String email, String studentId, Timestamp createdAt) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.studentId = studentId;
        this.createdAt = createdAt;
    }

    @Exclude
    public String getUid() {
        return uid;
    }

    @Exclude
    public void setUid(String uid) {
        this.uid = uid;
    }

    public String getName() {
        return name != null ? name : "";
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email != null ? email : "";
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStudentId() {
        return studentId != null ? studentId : "";
    }

    public void setStudentId(String studentId) {
        this.studentId = studentId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    @Exclude
    public String getInitials() {
        String source = getName().trim();
        if (source.isEmpty()) {
            return "TT";
        }
        String[] parts = source.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    @Exclude
    public String getDisplayLabel() {
        if (getStudentId().isEmpty()) {
            return getName();
        }
        return getName() + " (" + getStudentId() + ")";
    }
}
