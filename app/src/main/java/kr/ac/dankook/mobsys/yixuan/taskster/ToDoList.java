package kr.ac.dankook.mobsys.yixuan.taskster;

public class ToDoList {
    private String name; // List name

    // Firestore requires an empty constructor
    public ToDoList() {}

    public ToDoList(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
