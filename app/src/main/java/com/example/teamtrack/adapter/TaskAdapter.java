package com.example.teamtrack.adapter;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.teamtrack.R;
import com.example.teamtrack.model.TaskItem;
import com.example.teamtrack.util.Constants;
import com.example.teamtrack.util.DateUtils;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reusable RecyclerView adapter for task cards across Project Details and My Tasks.
 */
public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    public interface TaskActionListener {
        void onTaskClick(TaskItem task);

        void onTaskCompletionToggled(TaskItem task, boolean isCompleted);
    }

    private final List<TaskItem> tasks = new ArrayList<>();
    private final Map<String, String> projectNames = new HashMap<>();
    private final Map<String, String> assigneeNames = new HashMap<>();
    private final boolean showProjectContext;
    private final TaskActionListener listener;

    public TaskAdapter(boolean showProjectContext, TaskActionListener listener) {
        this.showProjectContext = showProjectContext;
        this.listener = listener;
    }

    public void updateData(
            List<TaskItem> newTasks,
            Map<String, String> newProjectNames,
            Map<String, String> newAssigneeNames
    ) {
        tasks.clear();
        if (newTasks != null) {
            tasks.addAll(newTasks);
        }
        projectNames.clear();
        if (newProjectNames != null) {
            projectNames.putAll(newProjectNames);
        }
        assigneeNames.clear();
        if (newAssigneeNames != null) {
            assigneeNames.putAll(newAssigneeNames);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        TaskItem task = tasks.get(position);
        holder.bind(task, showProjectContext, projectNames, assigneeNames, listener);
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {

        private final CheckBox cbCompleted;
        private final TextView tvTitle;
        private final TextView tvPriority;
        private final TextView tvContext;
        private final TextView tvStatus;
        private final ImageView ivDeadlineIcon;
        private final TextView tvDeadline;
        private final TextView tvProgressText;
        private final LinearProgressIndicator progressIndicator;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            cbCompleted = itemView.findViewById(R.id.cbTaskCompleted);
            tvTitle = itemView.findViewById(R.id.tvTaskTitle);
            tvPriority = itemView.findViewById(R.id.tvTaskPriority);
            tvContext = itemView.findViewById(R.id.tvTaskContext);
            tvStatus = itemView.findViewById(R.id.tvTaskStatus);
            ivDeadlineIcon = itemView.findViewById(R.id.ivDeadlineIcon);
            tvDeadline = itemView.findViewById(R.id.tvTaskDeadline);
            tvProgressText = itemView.findViewById(R.id.tvTaskProgressText);
            progressIndicator = itemView.findViewById(R.id.progressTask);
        }

        void bind(
                TaskItem task,
                boolean showProjectContext,
                Map<String, String> projectNames,
                Map<String, String> assigneeNames,
                TaskActionListener listener
        ) {
            Context context = itemView.getContext();
            boolean completed = task.isCompleted();

            cbCompleted.setOnCheckedChangeListener(null);
            cbCompleted.setChecked(completed);
            cbCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (listener != null) {
                    listener.onTaskCompletionToggled(task, isChecked);
                }
            });

            tvTitle.setText(task.getTitle());
            if (completed) {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            } else {
                tvTitle.setPaintFlags(tvTitle.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
                tvTitle.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
            }

            if (showProjectContext) {
                String pName = projectNames.getOrDefault(task.getProjectId(), "Project");
                tvContext.setText("Project: " + pName);
            } else {
                String aName = assigneeNames.getOrDefault(task.getAssignedTo(), "Unassigned");
                tvContext.setText("Assigned to: " + aName);
            }

            bindPriorityBadge(context, task.getPriority());
            bindStatusBadge(context, task.getStatus());

            boolean overdue = DateUtils.isOverdue(task.getDeadline(), task.getStatus());
            tvDeadline.setText(DateUtils.formatDeadlineStatus(task.getDeadline(), task.getStatus()));
            int deadlineColor = ContextCompat.getColor(
                    context,
                    overdue ? R.color.error : R.color.text_secondary
            );
            tvDeadline.setTextColor(deadlineColor);
            ivDeadlineIcon.setImageTintList(ColorStateList.valueOf(deadlineColor));

            int progress = completed ? 100 : task.getProgress();
            tvProgressText.setText(progress + "%");
            progressIndicator.setProgress(progress);
            int indicatorColor = ContextCompat.getColor(
                    context,
                    completed ? R.color.success : R.color.primary
            );
            progressIndicator.setIndicatorColor(indicatorColor);
            tvProgressText.setTextColor(indicatorColor);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onTaskClick(task);
                }
            });
        }

        private void bindPriorityBadge(Context context, String priority) {
            tvPriority.setText(priority);
            int bgRes;
            int textRes;
            if (Constants.PRIORITY_HIGH.equalsIgnoreCase(priority)) {
                bgRes = R.color.error_container;
                textRes = R.color.error;
            } else if (Constants.PRIORITY_MEDIUM.equalsIgnoreCase(priority)) {
                bgRes = R.color.warning_container;
                textRes = R.color.warning_text;
            } else {
                bgRes = R.color.info_container;
                textRes = R.color.info;
            }
            tvPriority.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, bgRes))
            );
            tvPriority.setTextColor(ContextCompat.getColor(context, textRes));
        }

        private void bindStatusBadge(Context context, String status) {
            tvStatus.setText(status);
            int bgRes;
            int textRes;
            if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
                bgRes = R.color.success_container;
                textRes = R.color.success;
            } else if (Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) {
                bgRes = R.color.primary_container;
                textRes = R.color.on_primary_container;
            } else {
                bgRes = R.color.bg_surface_variant;
                textRes = R.color.text_secondary;
            }
            tvStatus.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, bgRes))
            );
            tvStatus.setTextColor(ContextCompat.getColor(context, textRes));
        }
    }
}
