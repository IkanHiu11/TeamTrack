package com.example.teamtrack.util;

/**
 * Application-wide constants for Firestore collections, fields, intents, and spinner options.
 */
public final class Constants {

    private Constants() {
    }

    // Firestore Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_STUDENT_IDS = "studentIds";
    public static final String COLLECTION_PROJECTS = "projects";
    public static final String COLLECTION_TASKS = "tasks";

    // Firestore User & Reservation Fields
    public static final String FIELD_UID = "uid";
    public static final String FIELD_NAME = "name";
    public static final String FIELD_EMAIL = "email";
    public static final String FIELD_STUDENT_ID = "studentId";
    public static final String FIELD_CREATED_AT = "createdAt";

    // Firestore Project Fields
    public static final String FIELD_PROJECT_NAME = "projectName";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_OWNER_ID = "ownerId";
    public static final String FIELD_MEMBER_IDS = "memberIds";
    public static final String FIELD_CATEGORY = "category";

    // Firestore Task Fields
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_PROJECT_ID = "projectId";
    public static final String FIELD_ASSIGNED_TO = "assignedTo";
    public static final String FIELD_PRIORITY = "priority";
    public static final String FIELD_STATUS = "status";
    public static final String FIELD_PROGRESS = "progress";
    public static final String FIELD_DEADLINE = "deadline";

    // Intent Extras
    public static final String EXTRA_PROJECT_ID = "extra_project_id";
    public static final String EXTRA_TASK_ID = "extra_task_id";
    public static final String EXTRA_RECOVERY_MODE = "extra_recovery_mode";

    // Academic Demo Account (For Academic Evaluation Only)
    public static final String DEMO_NAME = "TeamTrack Demo";
    public static final String DEMO_STUDENT_ID = "2026000001";
    public static final String DEMO_EMAIL = "teamtrack.demo@example.com";
    public static final String DEMO_PASSWORD = "TeamTrackDemo2026!";

    // Task Priorities
    public static final String PRIORITY_LOW = "Low";
    public static final String PRIORITY_MEDIUM = "Medium";
    public static final String PRIORITY_HIGH = "High";

    // Task Statuses
    public static final String STATUS_TODO = "To Do";
    public static final String STATUS_IN_PROGRESS = "In Progress";
    public static final String STATUS_COMPLETED = "Completed";

    public static final String[] PROJECT_CATEGORIES = {
            "Academic",
            "Software Engineering",
            "Mobile Development",
            "Data Science",
            "Research",
            "UI/UX Design",
            "Business & Management",
            "Coursework",
            "Other"
    };

    public static final String[] TASK_PRIORITIES = {
            PRIORITY_LOW,
            PRIORITY_MEDIUM,
            PRIORITY_HIGH
    };

    public static final String[] TASK_STATUSES = {
            STATUS_TODO,
            STATUS_IN_PROGRESS,
            STATUS_COMPLETED
    };
}
