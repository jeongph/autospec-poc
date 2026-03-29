package com.example.todo;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    public Todo create(TodoCreateRequest request) {
        validateTitle(request.getTitle());
        validateDueDate(request.getDueDate());

        Todo todo = new Todo();
        todo.setTitle(request.getTitle().trim());
        todo.setStatus(TodoStatus.PENDING);
        todo.setPriority(request.getPriority() != null ? request.getPriority() : TodoPriority.MEDIUM);
        todo.setDueDate(request.getDueDate());
        todo.setCreatedAt(Instant.now());

        return todoRepository.save(todo);
    }

    public List<Todo> findAll() {
        return todoRepository.findAll();
    }

    public Todo findById(Long id) {
        return todoRepository.findById(id)
                .orElseThrow(() -> new TodoNotFoundException(id));
    }

    public Todo updateStatus(Long id, TodoUpdateStatusRequest request) {
        if (request.getStatus() == null) {
            throw new InvalidTodoRequestException("변경할 상태를 지정해야 합니다.");
        }

        Todo todo = findById(id);
        validateStatusTransition(todo.getStatus(), request.getStatus());
        todo.setStatus(request.getStatus());

        return todoRepository.save(todo);
    }

    private void validateTitle(String title) {
        if (title == null || title.trim().isEmpty()) {
            throw new InvalidTodoRequestException("제목은 필수이며 빈 문자열일 수 없습니다.");
        }
    }

    private void validateDueDate(LocalDate dueDate) {
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) {
            throw new InvalidTodoRequestException("마감일은 과거 날짜일 수 없습니다.");
        }
    }

    private void validateStatusTransition(TodoStatus current, TodoStatus target) {
        if (current == target) {
            return;
        }
        if (current == TodoStatus.DONE) {
            throw new IllegalStatusTransitionException(current, target);
        }
        // 대기 -> 진행중, 진행중 -> 완료만 허용 (도메인 규칙: 대기 → 진행중 → 완료)
        if (current == TodoStatus.PENDING && target == TodoStatus.IN_PROGRESS) {
            return;
        }
        if (current == TodoStatus.IN_PROGRESS && target == TodoStatus.DONE) {
            return;
        }
        throw new IllegalStatusTransitionException(current, target);
    }
}
