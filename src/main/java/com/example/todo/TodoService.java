package com.example.todo;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    @Transactional
    public Todo create(TodoCreateRequest request) {
        validateTitle(request.getTitle());
        validateDueDate(request.getDueDate());

        Todo todo = new Todo(request.getTitle(), request.getDueDate(), request.getPriority());
        return todoRepository.save(todo);
    }

    public List<Todo> findAll() {
        return todoRepository.findAll();
    }

    public Todo findById(Long id) {
        return todoRepository.findById(id)
                .orElseThrow(() -> new TodoNotFoundException(id));
    }

    @Transactional
    public Todo updateStatus(Long id, TodoStatus newStatus) {
        if (newStatus == null) {
            throw new InvalidTodoException("변경할 상태값은 필수입니다");
        }
        Todo todo = findById(id);
        validateStatusTransition(todo.getStatus(), newStatus);
        todo.setStatus(newStatus);
        return todoRepository.save(todo);
    }

    private void validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new InvalidTodoException("제목은 필수이며 빈 문자열일 수 없습니다");
        }
    }

    private void validateDueDate(LocalDate dueDate) {
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) {
            throw new InvalidTodoException("마감일은 과거 날짜일 수 없습니다");
        }
    }

    private void validateStatusTransition(TodoStatus current, TodoStatus next) {
        if (current == TodoStatus.DONE) {
            throw new InvalidTodoException("완료된 할일의 상태는 변경할 수 없습니다");
        }
        if (current == TodoStatus.PENDING && next != TodoStatus.IN_PROGRESS) {
            throw new InvalidTodoException("대기 상태에서는 진행중으로만 변경할 수 있습니다");
        }
        if (current == TodoStatus.IN_PROGRESS && next != TodoStatus.DONE) {
            throw new InvalidTodoException("진행중 상태에서는 완료로만 변경할 수 있습니다");
        }
    }
}
