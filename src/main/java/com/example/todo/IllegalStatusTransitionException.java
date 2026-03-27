package com.example.todo;

public class IllegalStatusTransitionException extends RuntimeException {

    public IllegalStatusTransitionException(TodoStatus from, TodoStatus to) {
        super("상태를 " + from + "에서 " + to + "(으)로 변경할 수 없습니다.");
    }
}
