package com.example.todo;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TodoApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TodoRepository todoRepository;

    @Test
    void 할일을_생성하면_대기_상태이다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("테스트 할일");

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("테스트 할일"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void 제목_없는_할일은_만들_수_없다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 빈_문자열_제목으로_할일을_만들_수_없다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("   ");

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void 과거_마감일로_할일을_만들_수_없다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("테스트");
        request.setDueDate(LocalDate.now().minusDays(1));

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void 우선순위_기본값은_보통이다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("기본 우선순위 테스트");

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void 할일_목록을_조회한다() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void 존재하지_않는_할일을_조회하면_404를_반환한다() throws Exception {
        mockMvc.perform(get("/api/todos/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 대기에서_진행중으로_상태를_변경한다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("상태 변경 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest statusRequest = new TodoStatusUpdateRequest();
        statusRequest.setStatus(TodoStatus.IN_PROGRESS);

        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void 진행중에서_완료로_상태를_변경한다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("완료 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)));

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toDone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void 완료된_할일의_상태는_바꿀_수_없다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("완료 후 변경 불가 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)));

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toDone)));

        TodoStatusUpdateRequest toPending = new TodoStatusUpdateRequest();
        toPending.setStatus(TodoStatus.PENDING);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toPending)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 존재하는_할일을_단건_조회한다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("단건 조회 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/todos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("단건 조회 테스트"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void 마감일이_있는_할일을_생성한다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("마감일 테스트");
        request.setDueDate(LocalDate.now().plusDays(7));

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("마감일 테스트"))
                .andExpect(jsonPath("$.dueDate").isNotEmpty());
    }

    @Test
    void 높은_우선순위로_할일을_생성한다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("우선순위 높음 테스트");
        request.setPriority(TodoPriority.HIGH);

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void 존재하지_않는_할일의_상태를_변경하면_404를_반환한다() throws Exception {
        TodoStatusUpdateRequest request = new TodoStatusUpdateRequest();
        request.setStatus(TodoStatus.IN_PROGRESS);

        mockMvc.perform(patch("/api/todos/99999/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 진행중에서_대기로_되돌릴_수_없다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("역방향 전환 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)));

        TodoStatusUpdateRequest toPending = new TodoStatusUpdateRequest();
        toPending.setStatus(TodoStatus.PENDING);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toPending)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void 잘못된_상태값으로_변경하면_400을_반환한다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("잘못된 상태값 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"INVALID\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 완료된_할일을_진행중으로_되돌릴_수_없다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("완료 후 진행중 변경 불가 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)));

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toDone)));

        TodoStatusUpdateRequest backToInProgress = new TodoStatusUpdateRequest();
        backToInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(backToInProgress)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 동일_상태로_변경하면_거부한다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("동일 상태 변경 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toPending = new TodoStatusUpdateRequest();
        toPending.setStatus(TodoStatus.PENDING);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toPending)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void 오늘_마감일로_할일을_생성할_수_있다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("오늘 마감일 테스트");
        request.setDueDate(LocalDate.now());

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().toString()));
    }

    @Test
    void 상태값_없이_상태_변경하면_400을_반환한다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("null 상태 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 잘못된_상태_변경은_거부한다_대기에서_완료() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("잘못된 상태 변경 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);

        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toDone)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void 낮은_우선순위로_할일을_생성한다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("우선순위 낮음 테스트");
        request.setPriority(TodoPriority.LOW);

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("LOW"));
    }

    @Test
    void 잘못된_우선순위로_할일을_만들_수_없다() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"테스트\", \"priority\": \"URGENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 잘못된_형식의_ID로_조회하면_400을_반환한다() throws Exception {
        mockMvc.perform(get("/api/todos/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 완료된_할일을_완료로_다시_변경할_수_없다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("완료 후 완료 변경 불가 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)));

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toDone)));

        TodoStatusUpdateRequest toDoneAgain = new TodoStatusUpdateRequest();
        toDoneAgain.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toDoneAgain)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 빈_요청_본문으로_할일을_만들_수_없다() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 목록_조회에서_생성한_할일이_포함된다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("목록 검증용 할일");
        request.setPriority(TodoPriority.HIGH);

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long createdId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[?(@.id == " + createdId + ")].title").value("목록 검증용 할일"))
                .andExpect(jsonPath("$[?(@.id == " + createdId + ")].priority").value("HIGH"));
    }

    @Test
    void 진행중에서_진행중으로_변경할_수_없다() throws Exception {
        TodoCreateRequest createRequest = new TodoCreateRequest();
        createRequest.setTitle("진행중 중복 변경 테스트");

        String response = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(response).get("id").asLong();

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(toInProgress)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toInProgress)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 잘못된_마감일_형식으로_요청하면_400을_반환한다() throws Exception {
        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"테스트\", \"dueDate\": \"not-a-date\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 상태_변경_시_잘못된_형식의_ID이면_400을_반환한다() throws Exception {
        TodoStatusUpdateRequest request = new TodoStatusUpdateRequest();
        request.setStatus(TodoStatus.IN_PROGRESS);

        mockMvc.perform(patch("/api/todos/abc/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void 생성_응답에_ID가_자동_생성된다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("ID 자동생성 검증");

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.id").value(greaterThan(0)));
    }

    @Test
    void 마감일_없이_생성하면_dueDate가_null이다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("마감일 없는 할일");

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("마감일 없는 할일"))
                .andExpect(jsonPath("$.dueDate").doesNotExist());
    }

    @Test
    void 할일_전체_라이프사이클을_검증한다() throws Exception {
        TodoCreateRequest request = new TodoCreateRequest();
        request.setTitle("라이프사이클 테스트");
        request.setDueDate(LocalDate.now().plusDays(3));
        request.setPriority(TodoPriority.HIGH);

        String createResponse = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        Long id = objectMapper.readTree(createResponse).get("id").asLong();

        mockMvc.perform(get("/api/todos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("라이프사이클 테스트"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(3).toString()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        TodoStatusUpdateRequest toInProgress = new TodoStatusUpdateRequest();
        toInProgress.setStatus(TodoStatus.IN_PROGRESS);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toInProgress)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        TodoStatusUpdateRequest toDone = new TodoStatusUpdateRequest();
        toDone.setStatus(TodoStatus.DONE);
        mockMvc.perform(patch("/api/todos/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(toDone)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mockMvc.perform(get("/api/todos/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("라이프사이클 테스트"))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(3).toString()));
    }
}
