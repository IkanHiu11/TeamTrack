package com.example.teamtrack.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.DashboardStats;
import com.example.teamtrack.model.Project;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RecyclerView adapter displaying project summary cards with task counts and completion progress.
 */
public class ProjectAdapter extends RecyclerView.Adapter<ProjectAdapter.ProjectViewHolder> {

    public interface OnProjectClickListener {
        void onProjectClick(Project project);
    }

    private final List<Project> projects = new ArrayList<>();
    private final Map<String, DashboardStats> statsMap = new HashMap<>();
    private final OnProjectClickListener listener;

    public ProjectAdapter(OnProjectClickListener listener) {
        this.listener = listener;
    }

    public void updateData(List<Project> newProjects, Map<String, DashboardStats> newStats) {
        projects.clear();
        if (newProjects != null) {
            projects.addAll(newProjects);
        }
        statsMap.clear();
        if (newStats != null) {
            statsMap.putAll(newStats);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProjectViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_project, parent, false);
        return new ProjectViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProjectViewHolder holder, int position) {
        Project project = projects.get(position);
        DashboardStats stats = statsMap.get(project.getId());
        holder.bind(project, stats, listener);
    }

    @Override
    public int getItemCount() {
        return projects.size();
    }

    static class ProjectViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvCategory;
        private final TextView tvMemberCount;
        private final TextView tvProjectName;
        private final TextView tvDescription;
        private final TextView tvTaskCount;
        private final TextView tvProgress;
        private final LinearProgressIndicator progressIndicator;

        ProjectViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvProjectCategory);
            tvMemberCount = itemView.findViewById(R.id.tvMemberCount);
            tvProjectName = itemView.findViewById(R.id.tvProjectName);
            tvDescription = itemView.findViewById(R.id.tvProjectDescription);
            tvTaskCount = itemView.findViewById(R.id.tvTaskCount);
            tvProgress = itemView.findViewById(R.id.tvProjectProgress);
            progressIndicator = itemView.findViewById(R.id.progressProject);
        }

        void bind(Project project, DashboardStats stats, OnProjectClickListener listener) {
            tvCategory.setText(project.getCategory().isEmpty() ? "General" : project.getCategory());
            int members = project.getMemberIds().size();
            tvMemberCount.setText(members == 1 ? "1 member" : members + " members");

            tvProjectName.setText(project.getProjectName());
            String desc = project.getDescription();
            tvDescription.setText(desc.isEmpty() ? "No description provided." : desc);

            int totalTasks = stats != null ? stats.getTotalTasks() : 0;
            int completedTasks = stats != null ? stats.getCompletedTasks() : 0;
            int progress = stats != null ? stats.getOverallProgress() : 0;

            if (totalTasks == 0) {
                tvTaskCount.setText("No tasks yet");
            } else {
                tvTaskCount.setText(completedTasks + " of " + totalTasks + " tasks completed");
            }
            tvProgress.setText(progress + "%");
            progressIndicator.setProgress(progress);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onProjectClick(project);
                }
            });
        }
    }
}
