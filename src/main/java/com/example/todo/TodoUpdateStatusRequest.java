package com.example.todo;

public class TodoUpdateStatusRequest {

    private TodoStatus status;

    public TodoUpdateStatusRequest() {}

    public TodoUpdateStatusRequest(TodoStatus status) {
        this.status = status;
    }

    public TodoStatus getStatus() { return status; }
    public void setStatus(TodoStatus status) { this.status = status; }
}
