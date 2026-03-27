package com.example.todo;

public class TodoNotFoundException extends RuntimeException {

    public TodoNotFoundException(Long id) {
        super("할일을 찾을 수 없습니다. id=" + id);
    }
}
