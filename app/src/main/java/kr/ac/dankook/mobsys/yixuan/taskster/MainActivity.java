package kr.ac.dankook.mobsys.yixuan.taskster;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private ToDoListAdapter toDoListAdapter;
    private List<ToDoList> toDoLists = new ArrayList<>();
    private FirebaseFirestore db;
    private CollectionReference listsCollection;
    private EditText listNameEditText;
    private View saveListButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = FirebaseFirestore.getInstance();
        listsCollection = db.collection("lists");

        listNameEditText = findViewById(R.id.listNameEditText);
        saveListButton = findViewById(R.id.saveListButton);
        Button logoutButton = findViewById(R.id.logoutButton);
        recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        toDoListAdapter = new ToDoListAdapter(toDoLists, this::openTaskActivity, this::editList);
        recyclerView.setAdapter(toDoListAdapter);

        enableSwipeToDeleteForLists();

        saveListButton.setOnClickListener(v -> saveNewList());

        logoutButton.setOnClickListener(v -> logoutUser());

        fetchLists();
    }

    @Override
    protected void onStart() {
        super.onStart();
        Log.d("MainActivity", "onStart triggered.");

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Log.d("MainActivity", "User not logged in. Redirecting to LoginActivity.");
            Intent intent = new Intent(this, LoginActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        String userEmail = currentUser.getEmail();
        String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : currentUser.getUid();

        SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);

        boolean cameFromTaskActivity = sharedPreferences.getBoolean("cameFromTaskActivity_" + userKey, false);

        if (!cameFromTaskActivity) {
            boolean isFirstLogin = sharedPreferences.getBoolean("isFirstLogin_" + userKey, true);
            boolean hasReopenedApp = sharedPreferences.getBoolean("hasReopenedApp_" + userKey, false);

            Log.d("MainActivity", "onStart: isFirstLogin = " + isFirstLogin + ", hasReopenedApp = " + hasReopenedApp);

            if (isFirstLogin || hasReopenedApp) {
                String welcomeMessage = "Welcome, " + (userEmail != null ? userEmail : "User");
                Snackbar.make(findViewById(android.R.id.content), welcomeMessage, Snackbar.LENGTH_SHORT).show();

                SharedPreferences.Editor editor = sharedPreferences.edit();
                editor.putBoolean("isFirstLogin_" + userKey, false);
                editor.putBoolean("hasReopenedApp_" + userKey, false);
                editor.apply();

                Log.d("MainActivity", "onStart: Flags reset for userKey = " + userKey);
            }
        }

        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean("cameFromTaskActivity_" + userKey, false);
        editor.apply();
    }




    @Override
    protected void onStop() {
        super.onStop();
        Log.d("MainActivity", "onStop triggered.");

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String userEmail = currentUser.getEmail();
            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : currentUser.getUid();

            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("hasReopenedApp_" + userKey, true);
            editor.apply();

            Log.d("MainActivity", "Reopen flag set for userKey: " + userKey);
        }
    }

    private void openTaskActivity(ToDoList list) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Snackbar.make(findViewById(android.R.id.content), "User not authenticated", Snackbar.LENGTH_SHORT).show();
            return;
        }


        String userId = currentUser.getUid();
        CollectionReference userListsCollection = db.collection("users").document(userId).collection("lists");

        userListsCollection.whereEqualTo("name", list.getName())
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!querySnapshot.isEmpty()) {
                        String documentId = querySnapshot.getDocuments().get(0).getId();
                        Intent intent = new Intent(MainActivity.this, TaskActivity.class);
                        intent.putExtra("listId", documentId);
                        intent.putExtra("listName", list.getName());
                        startActivity(intent);
                    }
                })
                .addOnFailureListener(e ->
                        Snackbar.make(findViewById(android.R.id.content), "Failed to find list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show()
                );
    }

    private void editList(ToDoList list) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Snackbar.make(findViewById(android.R.id.content), "User not authenticated", Snackbar.LENGTH_SHORT).show();
            return;
        }


        String userId = currentUser.getUid();
        CollectionReference userListsCollection = db.collection("users").document(userId).collection("lists");

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_list, null);

        EditText editListNameEditText = dialogView.findViewById(R.id.editListNameEditText);
        editListNameEditText.setText(list.getName());

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        builder.setTitle("Edit List Name");
        builder.setView(dialogView);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newName = editListNameEditText.getText().toString().trim();
            if (newName.isEmpty()) {
                Snackbar.make(recyclerView, "List name cannot be empty", Snackbar.LENGTH_SHORT).show();
                return;
            }

            userListsCollection.whereEqualTo("name", list.getName())
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        if (!querySnapshot.isEmpty()) {
                            querySnapshot.getDocuments().get(0).getReference().update("name", newName)
                                    .addOnSuccessListener(aVoid -> {
                                        list.setName(newName);
                                        toDoListAdapter.notifyDataSetChanged();
                                        Snackbar.make(recyclerView, "List updated successfully!", Snackbar.LENGTH_SHORT).show();
                                    })
                                    .addOnFailureListener(e -> {
                                        Snackbar.make(recyclerView, "Failed to update list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show();
                                    });
                        } else {
                            Snackbar.make(recyclerView, "List not found", Snackbar.LENGTH_SHORT).show();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Snackbar.make(recyclerView, "Failed to find list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show();
                    });
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void saveNewList() {
        String listName = listNameEditText.getText().toString().trim();
        if (listName.isEmpty()) {
            Snackbar.make(recyclerView, "List name cannot be empty", Snackbar.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Snackbar.make(recyclerView, "User not authenticated", Snackbar.LENGTH_SHORT).show();
            return;
        }


        String userId = currentUser.getUid();
        CollectionReference userListsCollection = db.collection("users").document(userId).collection("lists");

        ToDoList newList = new ToDoList(listName);

        toDoLists.add(newList);
        int position = toDoLists.size() - 1;
        toDoListAdapter.notifyItemInserted(position);
        listNameEditText.setText("");

        Snackbar.make(recyclerView, "List added successfully!", Snackbar.LENGTH_SHORT).show();

        userListsCollection.add(newList)
                .addOnFailureListener(e ->
                        Snackbar.make(findViewById(android.R.id.content), "Failed to save list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show()
                );
    }


    private void fetchLists() {
        toDoLists.clear();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Snackbar.make(findViewById(android.R.id.content), "User not authenticated", Snackbar.LENGTH_SHORT).show();
            return;
        }


        String userId = currentUser.getUid();

        CollectionReference userListsCollection = db.collection("users").document(userId).collection("lists");

        userListsCollection.addSnapshotListener((value, error) -> {
            if (value != null) {
                toDoLists.clear();
                for (DocumentSnapshot doc : value) {
                    String name = doc.getString("name");
                    if (name != null) {
                        toDoLists.add(new ToDoList(name));
                    }
                }
                toDoListAdapter.notifyDataSetChanged();
            }
        });
    }

    private void logoutUser() {
        FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
    }


    private void enableSwipeToDeleteForLists() {
        ItemTouchHelper.SimpleCallback simpleCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                int position = viewHolder.getAdapterPosition();
                ToDoList listToDelete = toDoLists.get(position);

                toDoLists.remove(position);
                toDoListAdapter.notifyItemRemoved(position);

                Snackbar.make(recyclerView, "List deleted successfully!", Snackbar.LENGTH_LONG)
                        .setAction("UNDO", v -> {
                            toDoLists.add(position, listToDelete);
                            toDoListAdapter.notifyItemInserted(position);
                        })
                        .addCallback(new Snackbar.Callback() {
                            @Override
                            public void onDismissed(Snackbar snackbar, int event) {
                                if (event != Snackbar.Callback.DISMISS_EVENT_ACTION) {
                                    deleteListFromFirestore(listToDelete);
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

    private void deleteListFromFirestore(ToDoList list) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Snackbar.make(findViewById(android.R.id.content), "User not authenticated", Snackbar.LENGTH_SHORT).show();
            return;
        }


        String userId = currentUser.getUid();
        CollectionReference userListsCollection = db.collection("users").document(userId).collection("lists");

        userListsCollection.whereEqualTo("name", list.getName())
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    if (!querySnapshot.isEmpty()) {
                        querySnapshot.getDocuments().get(0).getReference().delete()
                                .addOnFailureListener(e ->
                                        Snackbar.make(findViewById(android.R.id.content), "Failed to delete list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show()
                                );
                    }
                })
                .addOnFailureListener(e ->
                        Snackbar.make(findViewById(android.R.id.content), "Failed to find list: " + e.getMessage(), Snackbar.LENGTH_SHORT).show()
                );
    }

}
