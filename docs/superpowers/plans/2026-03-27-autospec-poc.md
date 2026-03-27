# autospec PoC 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 사람이 자연어로 작성한 도메인 문서(.autospec/)를 기반으로 AI가 Spring Boot 서비스 코드를 작성하고 로컬에서 검증하는 한 사이클 PoC를 구현한다.

**Architecture:** 두 단계로 나뉜다. (1) 사람이 준비하는 뼈대: Spring Boot 프로젝트 + .autospec/ 도메인 문서, (2) AI가 수행하는 사이클: 도메인 문서를 읽고 → 코드 작성 → 테스트 생성 → 로컬 검증. 이 계획은 (1)번 뼈대 준비까지를 구현한다. (2)번 AI 사이클은 뼈대 완성 후 Claude Code에게 program.md를 읽고 수행하도록 지시하여 실행한다.

**Tech Stack:** Java 17, Spring Boot 3.4.x, Spring Web, Spring Data JPA, H2, JUnit 5, Gradle (wrapper)

---

## 파일 구조

```
autospec-poc/
├── .autospec/
│   ├── program.md
│   ├── common/
│   │   ├── 기술스택.md
│   │   ├── 응답규약.md
│   │   └── 인프라규약.md
│   ├── domain/
│   │   └── 할일.md
│   └── eval.md
│
├── src/main/java/com/example/todo/
│   ├── TodoApplication.java
│   ├── Todo.java
│   ├── TodoStatus.java
│   ├── TodoPriority.java
│   ├── TodoRepository.java
│   ├── TodoService.java
│   └── TodoController.java
│
├── src/main/resources/
│   └── application.yaml
│
├── src/test/java/com/example/todo/
│   └── TodoApplicationTests.java
│
├── build.gradle
├── settings.gradle
├── .gitignore
└── docs/
    └── specs/
        └── 2026-03-27-autospec-poc-design.md
```

---

### Task 1: Gradle 프로젝트 초기화

**Files:**
- Create: `build.gradle`
- Create: `settings.gradle`
- Create: `.gitignore`

- [ ] **Step 1: Spring Initializr로 프로젝트 생성**

Spring Initializr에서 프로젝트를 생성한다. Gradle wrapper가 포함된다.

```bash
cd /home/jeonguk/dev/lighthouse/repositories/autospec-poc
curl -s https://start.spring.io/starter.tgz \
  -d type=gradle-project \
  -d language=java \
  -d bootVersion=3.4.4 \
  -d baseDir=. \
  -d groupId=com.example \
  -d artifactId=todo \
  -d name=todo \
  -d packageName=com.example.todo \
  -d javaVersion=17 \
  -d dependencies=web,data-jpa,h2 \
  | tar -xzf - --strip-components=1
```

- [ ] **Step 2: .gitignore 보강**

생성된 .gitignore에 추가 항목을 넣는다:

```
# 기존 Spring Initializr 내용 유지하고 추가
.DS_Store
*.swp
*.swo
```

- [ ] **Step 3: 빌드 확인**

```bash
./gradlew build
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 4: 커밋**

```bash
git add build.gradle settings.gradle gradlew gradlew.bat gradle/ .gitignore src/
git commit -m "chore: Spring Boot 프로젝트 초기화

- Spring Boot 3.4.4, Java 17, Gradle
- 의존성: spring-boot-starter-web, spring-boot-starter-data-jpa, h2"
```

---

### Task 2: application.yaml 설정

**Files:**
- Modify: `src/main/resources/application.properties` → `src/main/resources/application.yaml`로 교체

- [ ] **Step 1: application.properties 삭제 후 application.yaml 생성**

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:tododb
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: create-drop
    properties:
      hibernate:
        format_sql: true
    open-in-view: false
  h2:
    console:
      enabled: true

server:
  port: 8080
```

- [ ] **Step 2: 빌드 확인**

```bash
./gradlew build
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 3: 커밋**

```bash
git add src/main/resources/
git commit -m "chore: application.yaml H2 및 JPA 설정 추가"
```

---

### Task 3: 엔티티 뼈대 작성

**Files:**
- Create: `src/main/java/com/example/todo/TodoStatus.java`
- Create: `src/main/java/com/example/todo/TodoPriority.java`
- Modify: `src/main/java/com/example/todo/Todo.java` (Initializr가 생성 안 하므로 신규)

- [ ] **Step 1: TodoStatus enum 작성**

```java
package com.example.todo;

public enum TodoStatus {
    PENDING,
    IN_PROGRESS,
    DONE
}
```

- [ ] **Step 2: TodoPriority enum 작성**

```java
package com.example.todo;

public enum TodoPriority {
    HIGH,
    MEDIUM,
    LOW
}
```

- [ ] **Step 3: Todo 엔티티 작성 (필드만, 로직 없음)**

```java
package com.example.todo;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.Instant;

@Entity
@Table(name = "todos")
public class Todo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TodoStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TodoPriority priority;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Todo() {}

    // getter, setter
    public Long getId() { return id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public TodoStatus getStatus() { return status; }
    public void setStatus(TodoStatus status) { this.status = status; }

    public TodoPriority getPriority() { return priority; }
    public void setPriority(TodoPriority priority) { this.priority = priority; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
```

- [ ] **Step 4: 빌드 확인**

```bash
./gradlew build
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/com/example/todo/Todo.java \
        src/main/java/com/example/todo/TodoStatus.java \
        src/main/java/com/example/todo/TodoPriority.java
git commit -m "feat(Todo): 할일 엔티티 및 enum 뼈대 추가

- Todo: id, title, status, priority, dueDate, createdAt 필드만 정의
- TodoStatus: PENDING, IN_PROGRESS, DONE
- TodoPriority: HIGH, MEDIUM, LOW
- 로직 없음 (AI가 채울 영역)"
```

---

### Task 4: Repository, Service, Controller 뼈대 작성

**Files:**
- Create: `src/main/java/com/example/todo/TodoRepository.java`
- Create: `src/main/java/com/example/todo/TodoService.java`
- Create: `src/main/java/com/example/todo/TodoController.java`

- [ ] **Step 1: TodoRepository 작성 (빈 인터페이스)**

```java
package com.example.todo;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TodoRepository extends JpaRepository<Todo, Long> {
}
```

- [ ] **Step 2: TodoService 작성 (빈 클래스)**

```java
package com.example.todo;

import org.springframework.stereotype.Service;

@Service
public class TodoService {

    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

    // AI가 도메인 문서를 기반으로 로직을 채울 영역
}
```

- [ ] **Step 3: TodoController 작성 (빈 엔드포인트)**

```java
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
```

- [ ] **Step 4: 빌드 확인**

```bash
./gradlew build
```

Expected: BUILD SUCCESSFUL

- [ ] **Step 5: 커밋**

```bash
git add src/main/java/com/example/todo/TodoRepository.java \
        src/main/java/com/example/todo/TodoService.java \
        src/main/java/com/example/todo/TodoController.java
git commit -m "feat: Repository, Service, Controller 뼈대 추가

- TodoRepository: JpaRepository 빈 인터페이스
- TodoService: 생성자 주입만, 로직 없음
- TodoController: /api/todos 매핑만, 엔드포인트 없음
- AI가 도메인 문서 기반으로 로직을 채울 영역"
```

---

### Task 5: .autospec/ 도메인 문서 작성

**Files:**
- Create: `.autospec/program.md`
- Create: `.autospec/common/기술스택.md`
- Create: `.autospec/common/응답규약.md`
- Create: `.autospec/common/인프라규약.md`
- Create: `.autospec/domain/할일.md`
- Create: `.autospec/eval.md`

- [ ] **Step 1: program.md 작성**

```markdown
# autospec 에이전트 지침

## 너의 목표
.autospec/domain/ 폴더의 문서에 서술된 비즈니스 규칙을 코드가 완벽히 만족하도록 하라.
.autospec/eval.md의 모든 기준을 통과할 때까지 작업하라.

## 작업 순서

1. .autospec/common/ 의 모든 문서를 읽고 기술/인프라 규약을 파악한다
2. .autospec/domain/ 의 모든 문서를 읽고 비즈니스 규칙을 파악한다
3. src/ 소스 코드를 읽고 현재 구현 상태를 파악한다
4. 도메인 규칙과 구현 사이의 간극(gap)을 목록으로 정리한다
5. 간극을 메우기 위해 코드를 수정하고 테스트를 작성한다
6. 빌드하고 테스트를 실행하여 검증한다
7. 서버를 띄우고 API를 호출하여 실제 동작을 검증한다
8. .autospec/eval.md 기준으로 결과를 평가한다

## 수정할 수 있는 것
- src/main/java/** (서비스 코드)
- src/test/java/** (테스트 코드)

## 건드리면 안 되는 것
- .autospec/** (사람의 영역)
- build.gradle, settings.gradle
- application.yaml
- gradlew, gradle/

## 제약
- 한 사이클 제한시간: 10분
- 기존 public API 시그니처를 함부로 바꾸지 말 것
- 확신 없는 큰 변경보다 작은 확실한 변경을 우선하라
- 새 파일을 만들 수 있다 (DTO, 예외 클래스 등)
```

- [ ] **Step 2: common/기술스택.md 작성**

```markdown
# 기술 스택

## 언어 및 프레임워크
Java 17을 사용한다.
Spring Boot 3.x 기반이며, Gradle로 빌드한다.

## 데이터베이스
개발 환경에서는 H2 인메모리 데이터베이스를 사용한다.
JPA/Hibernate로 접근하며, 테이블은 자동 생성한다.

## 테스트
JUnit 5와 Spring Boot Test를 사용한다.
API 테스트는 MockMvc 또는 실제 서버를 띄워서 수행한다.
```

- [ ] **Step 3: common/응답규약.md 작성**

```markdown
# 응답 규약

## 성공 응답
정상 처리된 요청은 데이터를 직접 반환한다.
목록 조회는 배열로 반환한다.
생성 성공은 201, 그 외 성공은 200을 반환한다.

## 에러 응답
에러가 발생하면 다음 형태로 반환한다:
- status: HTTP 상태 코드
- message: 사람이 읽을 수 있는 에러 메시지

존재하지 않는 리소스 요청은 404를 반환한다.
잘못된 입력은 400을 반환한다.
서버 내부 오류는 500을 반환한다.
```

- [ ] **Step 4: common/인프라규약.md 작성**

```markdown
# 인프라 규약

## 패키지 구조
com.example.{도메인} 하위에 엔티티, 리포지토리, 서비스, 컨트롤러를 둔다.

## 네이밍
테이블명과 컬럼명은 snake_case를 사용한다.
API 경로는 복수형 명사를 사용한다. (예: /api/todos)
JSON 필드명은 camelCase를 사용한다.

## 기타
모든 엔티티는 생성일시를 가진다.
ID는 Long 타입 자동 생성을 사용한다.
```

- [ ] **Step 5: domain/할일.md 작성**

```markdown
# 할일

## 개요
사용자가 해야 할 일을 등록하고 관리한다.

## 할일의 흐름
할일을 만들면 "대기" 상태가 된다.
작업을 시작하면 "진행중"으로 바뀌고, 끝나면 "완료"가 된다.
완료된 할일은 다시 되돌릴 수 없다.

## 기본 규칙
- 할일에는 반드시 제목이 있어야 한다
- 제목은 빈 문자열일 수 없다
- 마감일을 설정할 수 있고, 과거 날짜는 안 된다
- 우선순위는 높음, 보통, 낮음 중 하나이며 기본은 보통이다

## 절대 깨지면 안 되는 것들
- 제목 없는 할일은 만들 수 없다
- 완료된 할일의 상태는 바꿀 수 없다
- 존재하지 않는 할일을 조회하면 적절히 알려줘야 한다
- 잘못된 상태 변경 요청은 거부해야 한다
```

- [ ] **Step 6: eval.md 작성**

```markdown
# 평가 기준

## 반드시 통과해야 하는 것 (하나라도 실패하면 reject)
- 빌드가 성공한다
- 서버가 정상적으로 뜬다
- 기존에 있던 테스트가 모두 통과한다
- domain/ 문서의 "절대 깨지면 안 되는 것들"이 전부 테스트로 검증된다
- 도메인 문서에 서술된 시나리오가 실제로 동작한다

## 검증 방법
1. ./gradlew build 실행 → 빌드 및 테스트 통과 확인
2. ./gradlew bootRun으로 서버 기동
3. curl로 API 호출하여 시나리오 동작 확인
4. 서버 종료

## 결과 보고
사이클 종료 후 다음을 보고한다:
- 발견한 간극 목록
- 수행한 코드 변경 요약
- 생성한 테스트 목록과 통과 여부
- API 호출 검증 결과
- 전체 평가 판정 (pass/fail)
```

- [ ] **Step 7: 커밋**

```bash
git add .autospec/
git commit -m "docs: .autospec/ 도메인 문서 및 에이전트 지침 추가

- program.md: AI 에이전트 행동 지침
- common/: 기술스택, 응답규약, 인프라규약
- domain/할일.md: 할일 도메인 비즈니스 규칙 (자연어)
- eval.md: 사이클 평가 기준"
```

---

### Task 6: autospec 한 사이클 실행

**Files:**
- 이 태스크는 코드 작성이 아니라 실행이다

- [ ] **Step 1: Claude Code에게 autospec 사이클 수행 지시**

프로젝트 루트에서 Claude Code를 실행하고 다음과 같이 지시한다:

```
.autospec/program.md를 읽고 한 사이클을 수행하라.
```

Claude Code가 다음을 자율적으로 수행하는지 관찰한다:
1. common/ 문서 읽기
2. domain/할일.md 읽기
3. 소스 코드 읽기 → 간극 발견
4. TodoService, TodoController에 로직 작성
5. 테스트 코드 생성
6. ./gradlew build 실행
7. 서버 기동 + curl로 API 검증
8. eval.md 기준 결과 보고

- [ ] **Step 2: 결과 확인**

AI가 생성한 코드와 테스트를 리뷰한다:
- 도메인 문서의 규칙이 코드에 반영되었는가?
- 테스트가 "절대 깨지면 안 되는 것들"을 검증하는가?
- API 호출 결과가 응답규약을 따르는가?

- [ ] **Step 3: 커밋**

AI가 작성한 코드가 정상이면 커밋한다:

```bash
git add src/
git commit -m "feat: autospec 한 사이클 실행 결과

- AI가 도메인 문서(.autospec/domain/할일.md)를 기반으로 코드 생성
- TodoService: CRUD + 상태 전이 + validation 로직
- TodoController: 엔드포인트 + 에러 핸들링
- 테스트 코드: 불변 규칙 검증"
```
