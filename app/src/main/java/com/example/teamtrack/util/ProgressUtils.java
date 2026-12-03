package com.example.teamtrack.util;

import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.example.teamtrack.model.TaskItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reusable helpers for aggregating task progress and synchronizing task status with progress values.
 */
public final class ProgressUtils {

    private ProgressUtils() {
    }

    public static DashboardStats computeDashboardStats(List<Project> projects, List<TaskItem> tasks) {
        int projectCount = projects != null ? projects.size() : 0;
        if (tasks == null || tasks.isEmpty()) {
            return new DashboardStats(projectCount, 0, 0, 0, 0);
        }

        int totalTasks = tasks.size();
        int completedTasks = 0;
        int totalProgress = 0;

        for (TaskItem task : tasks) {
            if (task.isCompleted()) {
                completedTasks++;
                totalProgress += 100;
            } else {
                totalProgress += task.getProgress();
            }
        }

        int pendingTasks = totalTasks - completedTasks;
        int overallProgress = Math.round((float) totalProgress / totalTasks);
        return new DashboardStats(projectCount, totalTasks, completedTasks, pendingTasks, overallProgress);
    }

    public static Map<String, DashboardStats> computeProjectStatsMap(
            List<Project> projects,
            List<TaskItem> allTasks
    ) {
        Map<String, List<TaskItem>> grouped = new HashMap<>();
        if (projects != null) {
            for (Project project : projects) {
                grouped.put(project.getId(), new java.util.ArrayList<>());
            }
        }
        if (allTasks != null) {
            for (TaskItem task : allTasks) {
                List<TaskItem> list = grouped.get(task.getProjectId());
                if (list != null) {
                    list.add(task);
                }
            }
        }
        Map<String, DashboardStats> result = new HashMap<>();
        for (Map.Entry<String, List<TaskItem>> entry : grouped.entrySet()) {
            result.put(entry.getKey(), computeDashboardStats(null, entry.getValue()));
        }
        return result;
    }

    public static String resolveStatusFromProgress(int progress, boolean markedCompleted) {
        int clamped = ValidationUtils.clampProgress(progress);
        if (markedCompleted || clamped >= 100) {
            return Constants.STATUS_COMPLETED;
        }
        if (clamped > 0) {
            return Constants.STATUS_IN_PROGRESS;
        }
        return Constants.STATUS_TODO;
    }

    public static int resolveProgressForStatus(String status, int currentProgress) {
        if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            return 100;
        }
        if (Constants.STATUS_TODO.equalsIgnoreCase(status)) {
            return 0;
        }
        if (currentProgress <= 0 || currentProgress >= 100) {
            return 50;
        }
        return currentProgress;
    }
}
