package com.example.teamtrack.model;

/**
 * Aggregated metrics for either the dashboard overview or an individual project card.
 */
public class DashboardStats {

    private final int totalProjects;
    private final int totalTasks;
    private final int completedTasks;
    private final int pendingTasks;
    private final int overallProgress;

    public DashboardStats(
            int totalProjects,
            int totalTasks,
            int completedTasks,
            int pendingTasks,
            int overallProgress
    ) {
        this.totalProjects = totalProjects;
        this.totalTasks = totalTasks;
        this.completedTasks = completedTasks;
        this.pendingTasks = pendingTasks;
        this.overallProgress = Math.max(0, Math.min(100, overallProgress));
    }

    public int getTotalProjects() {
        return totalProjects;
    }

    public int getTotalTasks() {
        return totalTasks;
    }

    public int getCompletedTasks() {
        return completedTasks;
    }

    public int getPendingTasks() {
        return pendingTasks;
    }

    public int getOverallProgress() {
        return overallProgress;
    }
}
