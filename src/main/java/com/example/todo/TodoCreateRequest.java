package com.example.todo;

import java.time.LocalDate;

public class TodoCreateRequest {

    private String title;
    private TodoPriority priority;
    private LocalDate dueDate;

    public TodoCreateRequest() {}

    public TodoCreateRequest(String title, TodoPriority priority, LocalDate dueDate) {
        this.title = title;
        this.priority = priority;
        this.dueDate = dueDate;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public TodoPriority getPriority() { return priority; }
    public void setPriority(TodoPriority priority) { this.priority = priority; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
}
