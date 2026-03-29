package com.example.todo;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class TodoServiceTest {

    @Autowired
    private TodoService todoService;

    @Nested
    @DisplayName("할일 생성")
    class Create {

        @Test
        @DisplayName("제목 없는 할일은 만들 수 없다")
        void cannotCreateWithoutTitle() {
            TodoCreateRequest request = new TodoCreateRequest(null, null, null);
            assertThrows(InvalidTodoRequestException.class, () -> todoService.create(request));
        }

        @Test
        @DisplayName("빈 문자열 제목으로 할일을 만들 수 없다")
        void cannotCreateWithEmptyTitle() {
            TodoCreateRequest request = new TodoCreateRequest("", null, null);
            assertThrows(InvalidTodoRequestException.class, () -> todoService.create(request));
        }

        @Test
        @DisplayName("공백만 있는 제목으로 할일을 만들 수 없다")
        void cannotCreateWithBlankTitle() {
            TodoCreateRequest request = new TodoCreateRequest("   ", null, null);
            assertThrows(InvalidTodoRequestException.class, () -> todoService.create(request));
        }

        @Test
        @DisplayName("할일을 만들면 대기 상태가 된다")
        void createdTodoHasPendingStatus() {
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", null, null);
            Todo todo = todoService.create(request);

            assertEquals(TodoStatus.PENDING, todo.getStatus());
        }

        @Test
        @DisplayName("우선순위를 지정하지 않으면 보통이 기본값이다")
        void defaultPriorityIsMedium() {
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", null, null);
            Todo todo = todoService.create(request);

            assertEquals(TodoPriority.MEDIUM, todo.getPriority());
        }

        @Test
        @DisplayName("우선순위를 지정하면 해당 우선순위가 설정된다")
        void canSetPriority() {
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", TodoPriority.HIGH, null);
            Todo todo = todoService.create(request);

            assertEquals(TodoPriority.HIGH, todo.getPriority());
        }

        @Test
        @DisplayName("과거 마감일은 설정할 수 없다")
        void cannotSetPastDueDate() {
            LocalDate pastDate = LocalDate.now().minusDays(1);
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", null, pastDate);

            assertThrows(InvalidTodoRequestException.class, () -> todoService.create(request));
        }

        @Test
        @DisplayName("미래 마감일은 설정할 수 있다")
        void canSetFutureDueDate() {
            LocalDate futureDate = LocalDate.now().plusDays(7);
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", null, futureDate);
            Todo todo = todoService.create(request);

            assertEquals(futureDate, todo.getDueDate());
        }

        @Test
        @DisplayName("생성일시가 설정된다")
        void createdAtIsSet() {
            TodoCreateRequest request = new TodoCreateRequest("테스트 할일", null, null);
            Todo todo = todoService.create(request);

            assertNotNull(todo.getCreatedAt());
        }
    }

    @Nested
    @DisplayName("할일 조회")
    class Find {

        @Test
        @DisplayName("존재하지 않는 할일을 조회하면 예외가 발생한다")
        void notFoundThrowsException() {
            assertThrows(TodoNotFoundException.class, () -> todoService.findById(999L));
        }

        @Test
        @DisplayName("전체 목록을 조회할 수 있다")
        void canFindAll() {
            todoService.create(new TodoCreateRequest("할일 1", null, null));
            todoService.create(new TodoCreateRequest("할일 2", null, null));

            assertEquals(2, todoService.findAll().size());
        }

        @Test
        @DisplayName("ID로 할일을 조회할 수 있다")
        void canFindById() {
            Todo created = todoService.create(new TodoCreateRequest("테스트 할일", null, null));
            Todo found = todoService.findById(created.getId());

            assertEquals(created.getId(), found.getId());
            assertEquals("테스트 할일", found.getTitle());
        }
    }

    @Nested
    @DisplayName("상태 전이")
    class StatusTransition {

        @Test
        @DisplayName("대기에서 진행중으로 변경할 수 있다")
        void pendingToInProgress() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));
            Todo updated = todoService.updateStatus(todo.getId(),
                    new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS));

            assertEquals(TodoStatus.IN_PROGRESS, updated.getStatus());
        }

        @Test
        @DisplayName("진행중에서 완료로 변경할 수 있다")
        void inProgressToDone() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS));
            Todo updated = todoService.updateStatus(todo.getId(),
                    new TodoUpdateStatusRequest(TodoStatus.DONE));

            assertEquals(TodoStatus.DONE, updated.getStatus());
        }

        @Test
        @DisplayName("완료된 할일의 상태는 바꿀 수 없다")
        void cannotChangeFromDone() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.DONE));

            assertThrows(IllegalStatusTransitionException.class,
                    () -> todoService.updateStatus(todo.getId(),
                            new TodoUpdateStatusRequest(TodoStatus.PENDING)));
        }

        @Test
        @DisplayName("완료에서 진행중으로 되돌릴 수 없다")
        void cannotRevertFromDoneToInProgress() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.DONE));

            assertThrows(IllegalStatusTransitionException.class,
                    () -> todoService.updateStatus(todo.getId(),
                            new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS)));
        }

        @Test
        @DisplayName("대기에서 완료로 직접 변경할 수 없다")
        void cannotChangePendingToDoneDirectly() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));

            assertThrows(IllegalStatusTransitionException.class,
                    () -> todoService.updateStatus(todo.getId(),
                            new TodoUpdateStatusRequest(TodoStatus.DONE)));
        }

        @Test
        @DisplayName("잘못된 상태 변경 요청은 거부해야 한다 - 진행중에서 대기로")
        void cannotRevertFromInProgressToPending() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));
            todoService.updateStatus(todo.getId(), new TodoUpdateStatusRequest(TodoStatus.IN_PROGRESS));

            assertThrows(IllegalStatusTransitionException.class,
                    () -> todoService.updateStatus(todo.getId(),
                            new TodoUpdateStatusRequest(TodoStatus.PENDING)));
        }

        @Test
        @DisplayName("변경할 상태를 지정하지 않으면 거부한다")
        void cannotUpdateWithNullStatus() {
            Todo todo = todoService.create(new TodoCreateRequest("테스트", null, null));

            assertThrows(InvalidTodoRequestException.class,
                    () -> todoService.updateStatus(todo.getId(),
                            new TodoUpdateStatusRequest(null)));
        }
    }
}
