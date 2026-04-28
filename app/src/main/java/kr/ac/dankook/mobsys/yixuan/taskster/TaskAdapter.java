package kr.ac.dankook.mobsys.yixuan.taskster;

import android.graphics.Color;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {

    private List<Task> activeTaskList;
    private List<Task> completedTaskList;
    private OnTaskClickListener onTaskClickListener;
    private OnTaskStatusChangedListener onTaskStatusChangedListener;

    // Interfaces for handling task clicks and status changes
    public interface OnTaskClickListener {
        void onTaskClick(Task task);
    }

    public interface OnTaskStatusChangedListener {
        void onTaskStatusChanged(Task task, boolean isCompleted);
    }

    // Constructor
    public TaskAdapter(List<Task> activeTaskList, List<Task> completedTaskList,
                       OnTaskClickListener onTaskClickListener,
                       OnTaskStatusChangedListener onTaskStatusChangedListener) {
        this.activeTaskList = activeTaskList;
        this.completedTaskList = completedTaskList;
        this.onTaskClickListener = onTaskClickListener;
        this.onTaskStatusChangedListener = onTaskStatusChangedListener;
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
        // Check whether to bind from active or completed list
        Task task = (position < activeTaskList.size()) ? activeTaskList.get(position) : completedTaskList.get(position - activeTaskList.size());

        holder.titleTextView.setText(task.getTitle());
        holder.descriptionTextView.setText(task.getDescription());
        holder.dueDateTextView.setText("Due: " + task.getDueDate());
        holder.priorityTextView.setText("Priority: " + task.getPriority());

        // Color-coding
        switch (task.getPriority()) {
            case "High":
                holder.priorityTextView.setTextColor(Color.parseColor("#FF0000")); // Red for high priority
                break;
            case "Medium":
                holder.priorityTextView.setTextColor(Color.parseColor("#FFA500")); // Orange for medium priority
                break;
            case "Low":
                holder.priorityTextView.setTextColor(Color.parseColor("#008000")); // Green for low priority
                break;
            default:
                holder.priorityTextView.setTextColor(Color.parseColor("#000000")); // Default to black color
        }

        // Handle click event for editing the task
        holder.itemView.setOnClickListener(v -> onTaskClickListener.onTaskClick(task));

        // If the task is completed, apply strikethrough and grey out
        if (task.isCompleted()) {
            holder.titleTextView.setPaintFlags(holder.titleTextView.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.titleTextView.setTextColor(0xFF888888); // Gray color
            holder.taskCheckbox.setChecked(true);
        } else {
            holder.titleTextView.setPaintFlags(holder.titleTextView.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            holder.titleTextView.setTextColor(0xFF000000); // Black color
            holder.taskCheckbox.setChecked(false);
        }

        // Handle checkbox click to mark task as completed/uncompleted
        holder.taskCheckbox.setOnClickListener(v -> {
            boolean isCompleted = holder.taskCheckbox.isChecked();
            onTaskStatusChangedListener.onTaskStatusChanged(task, isCompleted);
        });
    }

    @Override
    public int getItemCount() {
        return activeTaskList.size() + completedTaskList.size(); // Show both active and completed tasks
    }

    @Override
    public int getItemViewType(int position) {
        return position < activeTaskList.size() ? 0 : 1; // Different view types for active and completed tasks
    }

    public static class TaskViewHolder extends RecyclerView.ViewHolder {
        TextView titleTextView, descriptionTextView, dueDateTextView, priorityTextView;
        CheckBox taskCheckbox;

        public TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            titleTextView = itemView.findViewById(R.id.titleTextView);
            descriptionTextView = itemView.findViewById(R.id.descriptionTextView);
            dueDateTextView = itemView.findViewById(R.id.dueDateTextView);
            priorityTextView = itemView.findViewById(R.id.priorityTextView);
            taskCheckbox = itemView.findViewById(R.id.taskCheckbox);
        }
    }
}
