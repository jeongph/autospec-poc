package com.example.todo;

import java.time.LocalDate;

public class TodoCreateRequest {

    private String title;
    private LocalDate dueDate;
    private TodoPriority priority;

    public TodoCreateRequest() {}

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public TodoPriority getPriority() { return priority; }
    public void setPriority(TodoPriority priority) { this.priority = priority; }
}
