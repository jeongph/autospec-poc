package com.example.todo;

public class InvalidTodoRequestException extends RuntimeException {

    public InvalidTodoRequestException(String message) {
        super(message);
    }
}
