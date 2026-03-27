package com.example.todo;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/todos")
public class TodoController {

    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    // AI가 도메인 문서를 기반으로 엔드포인트를 채울 영역
}
