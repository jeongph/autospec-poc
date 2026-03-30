package com.example.todo;

public class TodoStatusUpdateRequest {

    private TodoStatus status;

    public TodoStatusUpdateRequest() {}

    public TodoStatus getStatus() { return status; }
    public void setStatus(TodoStatus status) { this.status = status; }
}
