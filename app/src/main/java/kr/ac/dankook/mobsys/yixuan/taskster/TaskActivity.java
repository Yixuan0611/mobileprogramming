package kr.ac.dankook.mobsys.yixuan.taskster;

import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;

public class TaskActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private FirebaseFirestore db;
    private CollectionReference tasksCollection;
    private TaskAdapter taskAdapter;
    private List<Task> activeTaskList;
    private List<Task> completedTaskList;
    private HashMap<Task, String> taskIdMap;
    private String listId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task);

        listId = getIntent().getStringExtra("listId");
        String listName = getIntent().getStringExtra("listName");

        if (listId == null) {
            Snackbar.make(findViewById(R.id.recyclerView), "List ID is missing!", Snackbar.LENGTH_SHORT).show();
            finish();
            return;
        }

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(listName);
        }
        toolbar.setNavigationOnClickListener(v -> onBackPressed());

        recyclerView = findViewById(R.id.recyclerView);
        FloatingActionButton addTaskFab = findViewById(R.id.addTaskFab);

        activeTaskList = new ArrayList<>();
        completedTaskList = new ArrayList<>();
        taskIdMap = new HashMap<>();

        taskAdapter = new TaskAdapter(activeTaskList, completedTaskList, this::editTask, this::updateTaskCompletion);

        recyclerView.setAdapter(taskAdapter);

        db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Snackbar.make(findViewById(R.id.recyclerView), "User not authenticated", Snackbar.LENGTH_SHORT).show();
            finish();
            return;
        }

        String userId = currentUser.getUid();
        tasksCollection = db.collection("users").document(userId).collection("lists").document(listId).collection("tasks");

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        enableSwipeToDelete();

        addTaskFab.setOnClickListener(v -> showAddTaskDialog());

        fetchTasks();
    }

    private void showAddTaskDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Add Task");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_task, null);
        builder.setView(dialogView);

        EditText taskTitleInput = dialogView.findViewById(R.id.taskTitleInput);
        EditText taskDescriptionInput = dialogView.findViewById(R.id.taskDescriptionInput);
        EditText taskDueDateInput = dialogView.findViewById(R.id.taskDueDateInput);
        Spinner taskPriorityInput = dialogView.findViewById(R.id.taskPriorityInput);
        View saveTaskButton = dialogView.findViewById(R.id.saveTaskButton);

        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"High", "Medium", "Low"});
        priorityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        taskPriorityInput.setAdapter(priorityAdapter);
        taskPriorityInput.setSelection(priorityAdapter.getPosition("Low"));

        taskDueDateInput.setOnClickListener(v -> showDatePickerDialog(taskDueDateInput));

        android.app.AlertDialog dialog = builder.create();
        dialog.show();

        saveTaskButton.setOnClickListener(view -> {
            String title = taskTitleInput.getText().toString().trim();
            String description = taskDescriptionInput.getText().toString().trim();
            String dueDate = taskDueDateInput.getText().toString().trim();
            String priority = taskPriorityInput.getSelectedItem().toString();

            if (title.isEmpty() || dueDate.isEmpty()) {
                Snackbar.make(dialogView, "Please enter a title and due date", Snackbar.LENGTH_SHORT).show();
                return;
            }

            Task newTask = new Task(title, description, dueDate, priority, false);
            tasksCollection.add(newTask)
                    .addOnSuccessListener(documentReference -> {
                        Snackbar.make(recyclerView, "Task added successfully!", Snackbar.LENGTH_SHORT).show();
                        dialog.dismiss();
                    })
                    .addOnFailureListener(e -> Snackbar.make(recyclerView, "Failed to add task: " + e.getMessage(), Snackbar.LENGTH_SHORT).show());
        });
    }

    @Override
    public void onBackPressed() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String userEmail = currentUser.getEmail();
            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : currentUser.getUid();

            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("cameFromTaskActivity_" + userKey, true);
            editor.apply();
            Log.d("TaskActivity", "Set cameFromTaskActivity flag for userKey: " + userKey);
        }

        super.onBackPressed();
    }

    private void fetchTasks() {
        tasksCollection.addSnapshotListener((value, error) -> {
            if (error != null) {
                Snackbar.make(recyclerView, "Error fetching tasks", Snackbar.LENGTH_SHORT).show();
                return;
            }

            if (value != null) {
                activeTaskList.clear();
                completedTaskList.clear();
                taskIdMap.clear();

                for (DocumentSnapshot doc : value) {
                    Task task = doc.toObject(Task.class);
                    if (task != null) {
                        String taskId = doc.getId();
                        taskIdMap.put(task, taskId);
                        if (task.isCompleted()) {
                            completedTaskList.add(task);
                        } else {
                            activeTaskList.add(task);
                        }
                    }
                }

                sortTasks();
                taskAdapter.notifyDataSetChanged();
            }
        });
    }

    private void updateTaskCompletion(Task task, boolean isCompleted) {
        String taskId = taskIdMap.get(task);
        if (taskId == null) {
            Snackbar.make(recyclerView, "Failed to delete task", Snackbar.LENGTH_SHORT).show();
            return;
        }

        tasksCollection.document(taskId)
                .update("completed", isCompleted)
                .addOnFailureListener(e -> {
                    Snackbar.make(recyclerView, "Failed to update task completion", Snackbar.LENGTH_SHORT).show();
                });
    }

    private void editTask(Task task) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Edit Task");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_task, null);
        builder.setView(dialogView);

        EditText taskTitleInput = dialogView.findViewById(R.id.taskTitleInput);
        EditText taskDescriptionInput = dialogView.findViewById(R.id.taskDescriptionInput);
        EditText taskDueDateInput = dialogView.findViewById(R.id.taskDueDateInput);
        Spinner taskPriorityInput = dialogView.findViewById(R.id.taskPriorityInput);
        View saveTaskButton = dialogView.findViewById(R.id.saveTaskButton);

        ArrayAdapter<String> priorityAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new String[]{"High", "Medium", "Low"});
        priorityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        taskPriorityInput.setAdapter(priorityAdapter);

        taskTitleInput.setText(task.getTitle());
        taskDescriptionInput.setText(task.getDescription());
        taskDueDateInput.setText(task.getDueDate());
        taskPriorityInput.setSelection(priorityAdapter.getPosition(task.getPriority()));

        taskDueDateInput.setOnClickListener(v -> showDatePickerDialog(taskDueDateInput));

        android.app.AlertDialog dialog = builder.create();
        dialog.show();

        saveTaskButton.setOnClickListener(view -> {
            String updatedTitle = taskTitleInput.getText().toString().trim();
            String updatedDescription = taskDescriptionInput.getText().toString().trim();
            String updatedDueDate = taskDueDateInput.getText().toString().trim();
            String updatedPriority = taskPriorityInput.getSelectedItem().toString();

            if (updatedTitle.isEmpty() || updatedDueDate.isEmpty()) {
                Snackbar.make(dialogView, "Please fill out all fields", Snackbar.LENGTH_SHORT).show();
                return;
            }

            tasksCollection.whereEqualTo("title", task.getTitle())
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        if (!queryDocumentSnapshots.isEmpty()) {
                            DocumentSnapshot doc = queryDocumentSnapshots.getDocuments().get(0);
                            doc.getReference().update("title", updatedTitle, "description", updatedDescription,
                                            "dueDate", updatedDueDate, "priority", updatedPriority)
                                    .addOnSuccessListener(aVoid -> {
                                        task.setTitle(updatedTitle);
                                        task.setDescription(updatedDescription);
                                        task.setDueDate(updatedDueDate);
                                        task.setPriority(updatedPriority);

                                        taskAdapter.notifyDataSetChanged();
                                        Snackbar.make(recyclerView, "Task updated!", Snackbar.LENGTH_SHORT).show();
                                        dialog.dismiss();
                                    })
                                    .addOnFailureListener(e -> {
                                        Snackbar.make(recyclerView, "Failed to update task: " + e.getMessage(), Snackbar.LENGTH_SHORT).show();
                                    });
                        }
                    });
        });
    }

    private void enableSwipeToDelete() {
        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                Task taskToDelete = (position < activeTaskList.size()) ? activeTaskList.get(position) : completedTaskList.get(position - activeTaskList.size());

                if (activeTaskList.contains(taskToDelete)) {
                    activeTaskList.remove(taskToDelete);
                } else {
                    completedTaskList.remove(taskToDelete);
                }
                taskAdapter.notifyDataSetChanged();

                Snackbar.make(recyclerView, "Task deleted", Snackbar.LENGTH_LONG)
                        .setAction("UNDO", v -> {
                            if (taskToDelete.isCompleted()) {
                                completedTaskList.add(taskToDelete);
                            } else {
                                activeTaskList.add(taskToDelete);
                            }

                            sortTasks();
                            taskAdapter.notifyDataSetChanged();
                        })
                        .addCallback(new Snackbar.Callback() {
                            @Override
                            public void onDismissed(Snackbar snackbar, int event) {
                                if (event != Snackbar.Callback.DISMISS_EVENT_ACTION) {
                                    deleteTaskFromFirestore(taskToDelete);
                                }
                            }
                        }).show();
            }

            @Override
            public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView recyclerView,
                                    @NonNull RecyclerView.ViewHolder viewHolder, float dX, float dY,
                                    int actionState, boolean isCurrentlyActive) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                    Paint paint = new Paint();
                    paint.setColor(0xFFFFCCCB);

                    View itemView = viewHolder.itemView;
                    if (dX > 0) {
                        c.drawRect((float) itemView.getLeft(), (float) itemView.getTop(),
                                dX, (float) itemView.getBottom(), paint);
                    } else if (dX < 0) {
                        c.drawRect((float) itemView.getRight() + dX, (float) itemView.getTop(),
                                (float) itemView.getRight(), (float) itemView.getBottom(), paint);
                    }
                }
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive);
            }
        };

        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(simpleCallback);
        itemTouchHelper.attachToRecyclerView(recyclerView);
    }

    private void deleteTaskFromFirestore(Task task) {
        String taskId = taskIdMap.get(task);
        if (taskId == null) {
            Snackbar.make(recyclerView, "Failed to find task ID", Snackbar.LENGTH_SHORT).show();
            return;
        }

        tasksCollection.document(taskId)
                .delete()
                .addOnSuccessListener(aVoid -> Snackbar.make(recyclerView, "Task deleted successfully!", Snackbar.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Snackbar.make(recyclerView, "Failed to delete task", Snackbar.LENGTH_SHORT).show());
    }

    private void showDatePickerDialog(EditText dueDateInput) {
        final Calendar calendar = Calendar.getInstance();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        int day = calendar.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(this, (view, year1, month1, dayOfMonth) -> {
            String selectedDate = year1 + "-" + String.format("%02d", (month1 + 1)) + "-" + String.format("%02d", dayOfMonth);
            dueDateInput.setText(selectedDate);
        }, year, month, day);

        datePickerDialog.show();
    }

    private void sortTasks() {
        activeTaskList.sort((task1, task2) -> {
            int dueDateComparison = task1.getDueDate().compareTo(task2.getDueDate());
            if (dueDateComparison != 0) return dueDateComparison;

            int priorityComparison = getPriorityValue(task1.getPriority()) - getPriorityValue(task2.getPriority());
            if (priorityComparison != 0) return priorityComparison;

            return task1.getTitle().compareToIgnoreCase(task2.getTitle());
        });

        completedTaskList.sort((task1, task2) -> {
            int dueDateComparison = task1.getDueDate().compareTo(task2.getDueDate());
            if (dueDateComparison != 0) return dueDateComparison;

            int priorityComparison = getPriorityValue(task1.getPriority()) - getPriorityValue(task2.getPriority());
            if (priorityComparison != 0) return priorityComparison;

            return task1.getTitle().compareToIgnoreCase(task2.getTitle());
        });
    }

    private int getPriorityValue(String priority) {
        switch (priority.toLowerCase()) {
            case "high":
                return 1;
            case "medium":
                return 2;
            case "low":
                return 3;
            default:
                return Integer.MAX_VALUE;
        }
    }


}
