package kr.ac.dankook.mobsys.yixuan.taskster;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ToDoListAdapter extends RecyclerView.Adapter<ToDoListAdapter.ToDoListViewHolder> {
    private final List<ToDoList> toDoLists;
    private final OnListClickListener onListClickListener;
    private final OnListEditListener onListEditListener;

    public interface OnListClickListener {
        void onListClick(ToDoList list);
    }

    public interface OnListEditListener {
        void onListEdit(ToDoList list);
    }

    public ToDoListAdapter(List<ToDoList> toDoLists, OnListClickListener onListClickListener, OnListEditListener onListEditListener) {
        this.toDoLists = toDoLists;
        this.onListClickListener = onListClickListener;
        this.onListEditListener = onListEditListener;
    }

    @NonNull
    @Override
    public ToDoListViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_todo_list, parent, false);
        return new ToDoListViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ToDoListViewHolder holder, int position) {
        ToDoList list = toDoLists.get(position);
        holder.listNameTextView.setText(list.getName());

        // Handle click on list name (navigate to tasks)
        holder.itemView.setOnClickListener(v -> onListClickListener.onListClick(list));

        // Handle click on edit button (rename list)
        holder.editButton.setOnClickListener(v -> onListEditListener.onListEdit(list));
    }

    @Override
    public int getItemCount() {
        return toDoLists.size();
    }

    public static class ToDoListViewHolder extends RecyclerView.ViewHolder {
        TextView listNameTextView;
        ImageButton editButton;

        public ToDoListViewHolder(@NonNull View itemView) {
            super(itemView);
            listNameTextView = itemView.findViewById(R.id.listNameTextView);
            editButton = itemView.findViewById(R.id.editButton);
        }
    }
}
