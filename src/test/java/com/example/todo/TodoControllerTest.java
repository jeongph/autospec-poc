package com.example.todo;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TodoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Nested
    @DisplayName("POST /api/todos")
    class CreateTodo {

        @Test
        @DisplayName("정상적으로 할일을 생성하면 201을 반환한다")
        void createSuccess() throws Exception {
            String body = """
                    {"title": "테스트 할일"}
                    """;

            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("테스트 할일"))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.priority").value("MEDIUM"));
        }

        @Test
        @DisplayName("제목 없이 생성하면 400을 반환한다")
        void createWithoutTitleReturns400() throws Exception {
            String body = """
                    {"priority": "HIGH"}
                    """;

            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("빈 제목으로 생성하면 400을 반환한다")
        void createWithEmptyTitleReturns400() throws Exception {
            String body = """
                    {"title": ""}
                    """;

            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Nested
    @DisplayName("GET /api/todos")
    class FindAll {

        @Test
        @DisplayName("전체 목록을 배열로 반환한다")
        void findAllReturnsArray() throws Exception {
            mockMvc.perform(get("/api/todos"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }
    }

    @Nested
    @DisplayName("GET /api/todos/{id}")
    class FindById {

        @Test
        @DisplayName("존재하지 않는 할일 조회 시 404를 반환한다")
        void notFoundReturns404() throws Exception {
            mockMvc.perform(get("/api/todos/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    @Nested
    @DisplayName("에러 응답 형식")
    class ErrorResponseFormat {

        @Test
        @DisplayName("잘못된 JSON을 보내면 400과 ErrorResponse 형식으로 반환한다")
        void invalidJsonReturns400WithErrorResponse() throws Exception {
            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{invalid json}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("잘못된 상태 enum 값을 보내면 400과 ErrorResponse 형식으로 반환한다")
        void invalidEnumValueReturns400WithErrorResponse() throws Exception {
            String createBody = """
                    {"title": "enum 테스트"}
                    """;
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createBody))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "INVALID_STATUS"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("잘못된 우선순위 enum 값을 보내면 400과 ErrorResponse 형식으로 반환한다")
        void invalidPriorityEnumReturns400WithErrorResponse() throws Exception {
            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "우선순위 테스트", "priority": "INVALID"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    @Nested
    @DisplayName("할일 흐름")
    class TodoLifecycle {

        @Test
        @DisplayName("생성 → 진행중 → 완료 전체 흐름이 동작한다")
        void fullLifecycle() throws Exception {
            // 1. 생성 - 모든 필드 검증
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "흐름 테스트", "priority": "HIGH", "dueDate": "2099-12-31"}
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").exists())
                    .andExpect(jsonPath("$.title").value("흐름 테스트"))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.priority").value("HIGH"))
                    .andExpect(jsonPath("$.dueDate").value("2099-12-31"))
                    .andExpect(jsonPath("$.createdAt").exists())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            // 2. 단건 조회로 데이터 일치 확인
            mockMvc.perform(get("/api/todos/" + id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("흐름 테스트"))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.priority").value("HIGH"));

            // 3. 진행중으로 변경
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

            // 4. 완료로 변경
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "DONE"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("DONE"));

            // 5. 완료 후 상태 변경 불가 확인
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "PENDING"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Nested
    @DisplayName("POST /api/todos - 마감일 검증")
    class CreateTodoDueDate {

        @Test
        @DisplayName("과거 마감일로 생성하면 400을 반환한다")
        void createWithPastDueDateReturns400() throws Exception {
            mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "마감일 테스트", "dueDate": "2020-01-01"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }
    }

    @Nested
    @DisplayName("PATCH /api/todos/{id}/status")
    class UpdateStatus {

        @Test
        @DisplayName("존재하지 않는 할일의 상태를 변경하면 404를 반환한다")
        void updateStatusOfNonExistentTodoReturns404() throws Exception {
            mockMvc.perform(patch("/api/todos/999/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("진행중에서 대기로 되돌리면 400을 반환한다")
        void cannotRevertFromInProgressToPending() throws Exception {
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "역전이 테스트"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isOk());

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "PENDING"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("완료에서 진행중으로 되돌리면 400을 반환한다")
        void cannotRevertFromDoneToInProgress() throws Exception {
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "완료역전이 테스트"}
                                    """))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isOk());

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "DONE"}
                                    """))
                    .andExpect(status().isOk());

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("대기에서 완료로 직접 변경하면 400을 반환한다")
        void cannotChangePendingToDoneDirectly() throws Exception {
            String createBody = """
                    {"title": "직접완료 테스트"}
                    """;
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createBody))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "DONE"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }

        @Test
        @DisplayName("완료된 할일의 상태를 변경하면 400을 반환한다")
        void cannotChangeStatusOfDoneTodo() throws Exception {
            // 생성
            String createBody = """
                    {"title": "완료 테스트"}
                    """;
            String createResult = mockMvc.perform(post("/api/todos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createBody))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();

            Long id = objectMapper.readTree(createResult).get("id").asLong();

            // 진행중으로 변경
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "IN_PROGRESS"}
                                    """))
                    .andExpect(status().isOk());

            // 완료로 변경
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "DONE"}
                                    """))
                    .andExpect(status().isOk());

            // 완료에서 대기로 변경 시도 -> 400
            mockMvc.perform(patch("/api/todos/" + id + "/status")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"status": "PENDING"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").exists());
        }
    }
}
