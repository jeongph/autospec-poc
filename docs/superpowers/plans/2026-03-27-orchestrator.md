# autospec Orchestrator 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Claude Code CLI를 반복 호출하여 autospec 사이클을 자동으로 돌리고, AI 바깥에서 빌드/테스트 결과를 평가하여 accept/reject 판정하는 orchestrator를 만든다.

**Architecture:** 3개 파일로 분리한다. evaluator.py가 Gradle JUnit XML을 파싱하여 메트릭을 수집하고, history.py가 사이클 기록을 관리하며, orchestrator.py가 루프를 돌면서 claude -p를 호출하고 종료 조건을 판단한다.

**Tech Stack:** Python 3.12, subprocess (claude CLI 호출), xml.etree.ElementTree (JUnit XML 파싱), pathlib

---

## 파일 구조

```
.autospec/
├── evaluator.py            ← Gradle 빌드 실행 + JUnit XML 파싱 + 판정
├── history.py              ← runs/ 기록 읽기/쓰기 + 이전 결과 요약 생성
├── orchestrator.py         ← 메인 진입점, 루프 관리, claude -p 호출
├── runs/                   ← (자동 생성) 사이클 실행 기록
└── (기존 파일들: program.md, common/, domain/, eval.md)
```

---

### Task 1: evaluator.py — 빌드 실행 및 테스트 결과 파싱

**Files:**
- Create: `.autospec/evaluator.py`
- Test: `.autospec/test_evaluator.py`

- [ ] **Step 1: 테스트용 JUnit XML 샘플 준비**

먼저 현재 프로젝트의 실제 JUnit XML 출력을 확인한다:

```bash
cd /home/jeonguk/dev/lighthouse/repositories/autospec-poc
./gradlew test
ls build/test-results/test/
cat build/test-results/test/TEST-com.example.todo.TodoServiceTest.xml | head -5
```

XML 형식을 파악한 후 테스트를 작성한다.

- [ ] **Step 2: test_evaluator.py 작성 — parse_test_results 테스트**

```python
# .autospec/test_evaluator.py
import tempfile
import os
from pathlib import Path
from evaluator import parse_test_results

def test_parse_junit_xml_all_pass():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.example.todo.TodoServiceTest" tests="5" skipped="0" failures="0" errors="0" time="1.234">
  <testcase name="test1" classname="com.example.todo.TodoServiceTest" time="0.1"/>
  <testcase name="test2" classname="com.example.todo.TodoServiceTest" time="0.2"/>
  <testcase name="test3" classname="com.example.todo.TodoServiceTest" time="0.1"/>
  <testcase name="test4" classname="com.example.todo.TodoServiceTest" time="0.1"/>
  <testcase name="test5" classname="com.example.todo.TodoServiceTest" time="0.1"/>
</testsuite>"""
    with tempfile.TemporaryDirectory() as tmpdir:
        path = Path(tmpdir) / "TEST-TodoServiceTest.xml"
        path.write_text(xml)
        result = parse_test_results(tmpdir)
        assert result["test_total"] == 5
        assert result["test_passed"] == 5
        assert result["test_failed"] == 0

def test_parse_junit_xml_with_failures():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="com.example.todo.TodoServiceTest" tests="3" skipped="0" failures="1" errors="0" time="0.5">
  <testcase name="test1" classname="com.example.todo.TodoServiceTest" time="0.1"/>
  <testcase name="test2" classname="com.example.todo.TodoServiceTest" time="0.2">
    <failure message="expected true">assertion failed</failure>
  </testcase>
  <testcase name="test3" classname="com.example.todo.TodoServiceTest" time="0.1"/>
</testsuite>"""
    with tempfile.TemporaryDirectory() as tmpdir:
        path = Path(tmpdir) / "TEST-TodoServiceTest.xml"
        path.write_text(xml)
        result = parse_test_results(tmpdir)
        assert result["test_total"] == 3
        assert result["test_passed"] == 2
        assert result["test_failed"] == 1

def test_parse_multiple_xml_files():
    xml1 = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="Suite1" tests="3" skipped="0" failures="0" errors="0" time="0.3">
  <testcase name="t1" classname="Suite1" time="0.1"/>
  <testcase name="t2" classname="Suite1" time="0.1"/>
  <testcase name="t3" classname="Suite1" time="0.1"/>
</testsuite>"""
    xml2 = """<?xml version="1.0" encoding="UTF-8"?>
<testsuite name="Suite2" tests="2" skipped="0" failures="0" errors="0" time="0.2">
  <testcase name="t1" classname="Suite2" time="0.1"/>
  <testcase name="t2" classname="Suite2" time="0.1"/>
</testsuite>"""
    with tempfile.TemporaryDirectory() as tmpdir:
        (Path(tmpdir) / "TEST-Suite1.xml").write_text(xml1)
        (Path(tmpdir) / "TEST-Suite2.xml").write_text(xml2)
        result = parse_test_results(tmpdir)
        assert result["test_total"] == 5
        assert result["test_passed"] == 5

def test_parse_empty_directory():
    with tempfile.TemporaryDirectory() as tmpdir:
        result = parse_test_results(tmpdir)
        assert result["test_total"] == 0
        assert result["test_passed"] == 0
        assert result["test_failed"] == 0
```

- [ ] **Step 3: 테스트 실행 — 실패 확인**

```bash
cd /home/jeonguk/dev/lighthouse/repositories/autospec-poc
python3 -m pytest .autospec/test_evaluator.py -v
```

Expected: FAIL (evaluator 모듈 없음)

- [ ] **Step 4: evaluator.py 구현 — parse_test_results**

```python
# .autospec/evaluator.py
"""autospec evaluator — 빌드 실행 및 테스트 결과 파싱"""

import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path


def parse_test_results(test_results_dir: str) -> dict:
    """JUnit XML 리포트를 파싱하여 테스트 결과를 반환한다."""
    total = 0
    failed = 0

    results_path = Path(test_results_dir)
    for xml_file in results_path.glob("TEST-*.xml"):
        tree = ET.parse(xml_file)
        root = tree.getroot()
        tests = int(root.attrib.get("tests", 0))
        failures = int(root.attrib.get("failures", 0))
        errors = int(root.attrib.get("errors", 0))
        skipped = int(root.attrib.get("skipped", 0))
        total += tests - skipped
        failed += failures + errors

    return {
        "test_total": total,
        "test_passed": total - failed,
        "test_failed": failed,
    }


def run_build(project_root: str) -> bool:
    """./gradlew build를 실행하고 성공 여부를 반환한다."""
    result = subprocess.run(
        ["./gradlew", "build"],
        cwd=project_root,
        capture_output=True,
        text=True,
        timeout=300,
    )
    return result.returncode == 0


def evaluate(project_root: str, previous_test_total: int) -> dict:
    """빌드 실행 후 평가 결과를 반환한다."""
    build_success = run_build(project_root)

    test_results_dir = str(Path(project_root) / "build" / "test-results" / "test")
    test_results = parse_test_results(test_results_dir)

    test_diff = test_results["test_total"] - previous_test_total

    return {
        "build_success": build_success,
        **test_results,
        "test_diff": test_diff,
    }


def judge(evaluation: dict) -> str:
    """평가 결과를 기반으로 accept/reject 판정한다."""
    if not evaluation["build_success"]:
        return "reject"
    if evaluation["test_failed"] > 0:
        return "reject"
    if evaluation["test_diff"] < 0:
        return "reject"
    return "accept"
```

- [ ] **Step 5: 테스트 실행 — 통과 확인**

```bash
python3 -m pytest .autospec/test_evaluator.py -v
```

Expected: 4 passed

- [ ] **Step 6: judge 함수 테스트 추가**

test_evaluator.py에 추가:

```python
from evaluator import judge

def test_judge_accept():
    evaluation = {"build_success": True, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 2}
    assert judge(evaluation) == "accept"

def test_judge_reject_build_failure():
    evaluation = {"build_success": False, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 0}
    assert judge(evaluation) == "reject"

def test_judge_reject_test_failure():
    evaluation = {"build_success": True, "test_total": 10, "test_passed": 9, "test_failed": 1, "test_diff": 0}
    assert judge(evaluation) == "reject"

def test_judge_reject_test_decrease():
    evaluation = {"build_success": True, "test_total": 8, "test_passed": 8, "test_failed": 0, "test_diff": -2}
    assert judge(evaluation) == "reject"

def test_judge_accept_no_change():
    evaluation = {"build_success": True, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 0}
    assert judge(evaluation) == "accept"
```

- [ ] **Step 7: 테스트 실행 — 전체 통과 확인**

```bash
python3 -m pytest .autospec/test_evaluator.py -v
```

Expected: 9 passed

- [ ] **Step 8: 커밋**

```bash
git add .autospec/evaluator.py .autospec/test_evaluator.py
git commit -m "feat(evaluator): JUnit XML 파싱 및 accept/reject 판정 구현

- parse_test_results: Gradle JUnit XML 리포트 파싱
- run_build: gradlew build 실행
- evaluate: 빌드 + 테스트 결과 수집
- judge: accept/reject 판정 규칙
- 테스트 9개 통과"
```

---

### Task 2: history.py — 사이클 기록 관리

**Files:**
- Create: `.autospec/history.py`
- Test: `.autospec/test_history.py`

- [ ] **Step 1: test_history.py 작성**

```python
# .autospec/test_history.py
import tempfile
from pathlib import Path
from history import write_run, read_runs, summarize_runs

def test_write_run_creates_file():
    with tempfile.TemporaryDirectory() as tmpdir:
        runs_dir = Path(tmpdir) / "runs"
        write_run(
            runs_dir=str(runs_dir),
            cycle=1,
            verdict="accept",
            evaluation={"build_success": True, "test_total": 25, "test_passed": 25, "test_failed": 0, "test_diff": 3},
            commit_message="feat: 금액 검증 추가",
            changed_files=["TodoService.java", "TodoServiceTest.java"],
        )
        run_file = runs_dir / "run-001.md"
        assert run_file.exists()
        content = run_file.read_text()
        assert "사이클: 1" in content
        assert "accept" in content
        assert "25/25" in content
        assert "금액 검증 추가" in content

def test_write_run_sequential_numbering():
    with tempfile.TemporaryDirectory() as tmpdir:
        runs_dir = Path(tmpdir) / "runs"
        write_run(runs_dir=str(runs_dir), cycle=1, verdict="accept",
                  evaluation={"build_success": True, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 2},
                  commit_message="feat: a", changed_files=["A.java"])
        write_run(runs_dir=str(runs_dir), cycle=2, verdict="reject",
                  evaluation={"build_success": False, "test_total": 10, "test_passed": 8, "test_failed": 2, "test_diff": 0},
                  commit_message="fix: b", changed_files=["B.java"])
        assert (runs_dir / "run-001.md").exists()
        assert (runs_dir / "run-002.md").exists()

def test_read_runs_empty():
    with tempfile.TemporaryDirectory() as tmpdir:
        runs_dir = Path(tmpdir) / "runs"
        runs_dir.mkdir()
        result = read_runs(str(runs_dir))
        assert result == []

def test_read_runs_returns_sorted():
    with tempfile.TemporaryDirectory() as tmpdir:
        runs_dir = Path(tmpdir) / "runs"
        write_run(runs_dir=str(runs_dir), cycle=1, verdict="accept",
                  evaluation={"build_success": True, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 2},
                  commit_message="feat: a", changed_files=["A.java"])
        write_run(runs_dir=str(runs_dir), cycle=2, verdict="accept",
                  evaluation={"build_success": True, "test_total": 15, "test_passed": 15, "test_failed": 0, "test_diff": 5},
                  commit_message="feat: b", changed_files=["B.java"])
        runs = read_runs(str(runs_dir))
        assert len(runs) == 2
        assert "사이클: 1" in runs[0]
        assert "사이클: 2" in runs[1]

def test_summarize_runs_empty():
    result = summarize_runs([])
    assert result == "이전 사이클 결과: 없음 (첫 사이클)"

def test_summarize_runs_with_data():
    with tempfile.TemporaryDirectory() as tmpdir:
        runs_dir = Path(tmpdir) / "runs"
        write_run(runs_dir=str(runs_dir), cycle=1, verdict="accept",
                  evaluation={"build_success": True, "test_total": 10, "test_passed": 10, "test_failed": 0, "test_diff": 2},
                  commit_message="feat: 금액 검증 추가", changed_files=["A.java"])
        runs = read_runs(str(runs_dir))
        summary = summarize_runs(runs)
        assert "Run 001" in summary
        assert "금액 검증 추가" in summary
        assert "accept" in summary
```

- [ ] **Step 2: 테스트 실행 — 실패 확인**

```bash
python3 -m pytest .autospec/test_history.py -v
```

Expected: FAIL (history 모듈 없음)

- [ ] **Step 3: history.py 구현**

```python
# .autospec/history.py
"""autospec history — 사이클 실행 기록 관리"""

from pathlib import Path


def write_run(
    runs_dir: str,
    cycle: int,
    verdict: str,
    evaluation: dict,
    commit_message: str,
    changed_files: list[str],
) -> Path:
    """사이클 실행 결과를 runs/run-{NNN}.md에 기록한다."""
    runs_path = Path(runs_dir)
    runs_path.mkdir(parents=True, exist_ok=True)

    run_file = runs_path / f"run-{cycle:03d}.md"

    test_total = evaluation["test_total"]
    test_passed = evaluation["test_passed"]
    test_diff = evaluation["test_diff"]
    build_status = "성공" if evaluation["build_success"] else "실패"
    diff_str = f"+{test_diff}" if test_diff >= 0 else str(test_diff)
    files_str = ", ".join(changed_files) if changed_files else "없음"

    content = f"""# Run {cycle:03d}
- 사이클: {cycle}
- 판정: {verdict}
- 빌드: {build_status}
- 테스트: {test_passed}/{test_total} (이전 대비 {diff_str})
- AI 커밋 메시지: "{commit_message}"
- 변경 파일: {files_str}
"""
    run_file.write_text(content)
    return run_file


def read_runs(runs_dir: str) -> list[str]:
    """runs/ 디렉토리의 모든 run 기록을 순서대로 읽는다."""
    runs_path = Path(runs_dir)
    if not runs_path.exists():
        return []

    run_files = sorted(runs_path.glob("run-*.md"))
    return [f.read_text() for f in run_files]


def summarize_runs(runs: list[str]) -> str:
    """run 기록들을 AI에게 전달할 요약으로 변환한다."""
    if not runs:
        return "이전 사이클 결과: 없음 (첫 사이클)"

    lines = ["이전 사이클 결과:"]
    for run_content in runs:
        run_num = ""
        verdict = ""
        commit = ""
        test_info = ""
        for line in run_content.strip().split("\n"):
            line = line.strip()
            if line.startswith("# Run"):
                run_num = line.replace("# ", "")
            elif line.startswith("- 판정:"):
                verdict = line.split(":")[1].strip()
            elif line.startswith("- AI 커밋 메시지:"):
                commit = line.split(":", 1)[1].strip().strip('"')
            elif line.startswith("- 테스트:"):
                test_info = line.split(":", 1)[1].strip()
        lines.append(f"- {run_num}: {commit}, 테스트 {test_info}, {verdict}")

    return "\n".join(lines)
```

- [ ] **Step 4: 테스트 실행 — 통과 확인**

```bash
python3 -m pytest .autospec/test_history.py -v
```

Expected: 6 passed

- [ ] **Step 5: 커밋**

```bash
git add .autospec/history.py .autospec/test_history.py
git commit -m "feat(history): 사이클 기록 관리 구현

- write_run: 사이클 결과를 runs/run-NNN.md에 기록
- read_runs: 기록을 순서대로 읽기
- summarize_runs: AI에게 전달할 이전 사이클 요약 생성
- 테스트 6개 통과"
```

---

### Task 3: orchestrator.py — 메인 루프

**Files:**
- Create: `.autospec/orchestrator.py`

- [ ] **Step 1: orchestrator.py 구현**

```python
#!/usr/bin/env python3
"""autospec orchestrator — AI 자율 개선 루프"""

import subprocess
import sys
from pathlib import Path

from evaluator import evaluate, judge
from history import write_run, read_runs, summarize_runs

# 종료 조건 기본값
MAX_CYCLES = 10
MAX_CONSECUTIVE_FAILURES = 3
MAX_NO_IMPROVEMENT = 2
TIMEOUT_SECONDS = 600  # 10분


def get_project_root() -> Path:
    """orchestrator.py 기준으로 프로젝트 루트를 반환한다."""
    return Path(__file__).resolve().parent.parent


def get_last_commit_message(project_root: Path) -> str:
    """가장 최근 커밋 메시지를 반환한다."""
    result = subprocess.run(
        ["git", "log", "-1", "--pretty=%s"],
        cwd=str(project_root),
        capture_output=True, text=True,
    )
    return result.stdout.strip()


def get_changed_files_in_last_commit(project_root: Path) -> list[str]:
    """가장 최근 커밋에서 변경된 파일 목록을 반환한다."""
    result = subprocess.run(
        ["git", "diff", "--name-only", "HEAD~1", "HEAD"],
        cwd=str(project_root),
        capture_output=True, text=True,
    )
    return [f for f in result.stdout.strip().split("\n") if f]


def get_head_sha(project_root: Path) -> str:
    """현재 HEAD의 SHA를 반환한다."""
    result = subprocess.run(
        ["git", "rev-parse", "HEAD"],
        cwd=str(project_root),
        capture_output=True, text=True,
    )
    return result.stdout.strip()


def rollback(project_root: Path) -> None:
    """마지막 커밋을 되돌린다."""
    subprocess.run(
        ["git", "reset", "--hard", "HEAD~1"],
        cwd=str(project_root),
        capture_output=True,
    )


def build_prompt(program_md: str, previous_summary: str) -> str:
    """AI에게 전달할 프롬프트를 구성한다."""
    return f"""{program_md}

---

{previous_summary}

주의:
- 이전 사이클에서 이미 수행한 작업은 반복하지 마라
- 아직 해결되지 않은 간극을 찾아서 해결하라
- 작업이 끝나면 반드시 커밋하라
- 커밋 메시지는 한글로 작성하라
"""


def run_cycle(project_root: Path, prompt: str) -> bool:
    """claude -p를 호출하여 한 사이클을 수행한다. 새 커밋이 생겼으면 True."""
    sha_before = get_head_sha(project_root)

    try:
        subprocess.run(
            ["claude", "-p", prompt, "--allowedTools",
             "Edit,Write,Bash,Read,Glob,Grep"],
            cwd=str(project_root),
            capture_output=True, text=True,
            timeout=TIMEOUT_SECONDS,
        )
    except subprocess.TimeoutExpired:
        print("  AI 타임아웃 (10분 초과)")
        return False

    sha_after = get_head_sha(project_root)
    return sha_before != sha_after


def main():
    project_root = get_project_root()
    autospec_dir = project_root / ".autospec"
    runs_dir = str(autospec_dir / "runs")
    program_md = (autospec_dir / "program.md").read_text()

    print(f"autospec orchestrator v0.1")
    print(f"프로젝트: {project_root}")
    print(f"최대 사이클: {MAX_CYCLES}")
    print()

    consecutive_failures = 0
    no_improvement_count = 0
    previous_test_total = 0

    # 기존 테스트 수 파악
    initial_eval = evaluate(str(project_root), 0)
    if initial_eval["build_success"]:
        previous_test_total = initial_eval["test_total"]
        print(f"초기 상태: 빌드 성공, 테스트 {previous_test_total}개")
    else:
        print("초기 빌드 실패. 종료.")
        sys.exit(1)
    print()

    for cycle in range(1, MAX_CYCLES + 1):
        print(f"[사이클 {cycle}/{MAX_CYCLES}]")

        # 1. 이전 기록 읽기 + 요약
        runs = read_runs(runs_dir)
        summary = summarize_runs(runs)

        # 2. 프롬프트 구성 + AI 실행
        prompt = build_prompt(program_md, summary)
        print("  AI 실행 중... (timeout: 10분)")
        has_new_commit = run_cycle(project_root, prompt)

        if not has_new_commit:
            print("  AI 완료: 커밋 없음 (변경 사항 없음)")
            no_improvement_count += 1
            if no_improvement_count >= MAX_NO_IMPROVEMENT:
                print(f"  수렴: 연속 {MAX_NO_IMPROVEMENT}회 개선 없음")
                break
            print(f"  개선 없음 ({no_improvement_count}/{MAX_NO_IMPROVEMENT})")
            write_run(runs_dir, cycle, "no_change",
                      {"build_success": True, "test_total": previous_test_total,
                       "test_passed": previous_test_total, "test_failed": 0, "test_diff": 0},
                      "(변경 없음)", [])
            print()
            continue

        commit_msg = get_last_commit_message(project_root)
        changed_files = get_changed_files_in_last_commit(project_root)
        print(f'  AI 완료: 커밋 발견 "{commit_msg}"')

        # 3. 평가
        evaluation = evaluate(str(project_root), previous_test_total)
        verdict = judge(evaluation)
        test_str = f"{evaluation['test_passed']}/{evaluation['test_total']}"
        diff_str = f"+{evaluation['test_diff']}" if evaluation['test_diff'] >= 0 else str(evaluation['test_diff'])
        print(f"  평가: {'빌드 성공' if evaluation['build_success'] else '빌드 실패'}, 테스트 {test_str} ({diff_str})")

        # 4. 판정
        if verdict == "reject":
            print(f"  판정: reject ✗ → 롤백")
            rollback(project_root)
            consecutive_failures += 1
            if consecutive_failures >= MAX_CONSECUTIVE_FAILURES:
                print(f"  중단: 연속 {MAX_CONSECUTIVE_FAILURES}회 실패")
                break
        else:
            print(f"  판정: accept ✓")
            consecutive_failures = 0
            if evaluation["test_diff"] == 0:
                no_improvement_count += 1
                if no_improvement_count >= MAX_NO_IMPROVEMENT:
                    print(f"  수렴: 연속 {MAX_NO_IMPROVEMENT}회 개선 없음")
                    write_run(runs_dir, cycle, verdict, evaluation, commit_msg, changed_files)
                    break
                print(f"  개선 없음 ({no_improvement_count}/{MAX_NO_IMPROVEMENT})")
            else:
                no_improvement_count = 0
            previous_test_total = evaluation["test_total"]

        # 5. 기록
        write_run(runs_dir, cycle, verdict, evaluation, commit_msg, changed_files)
        print()

    # 최종 요약
    print()
    final_runs = read_runs(runs_dir)
    accept_count = sum(1 for r in final_runs if "판정: accept" in r)
    reject_count = sum(1 for r in final_runs if "판정: reject" in r)
    print(f"완료: {len(final_runs)} 사이클, {accept_count} accept, {reject_count} reject")
    print(f"최종 테스트: {previous_test_total}개")


if __name__ == "__main__":
    main()
```

- [ ] **Step 2: 실행 권한 부여 및 동작 확인**

```bash
chmod +x .autospec/orchestrator.py
python3 .autospec/orchestrator.py --help 2>&1 || echo "(인자 없이 실행됨)"
```

단순히 import가 되는지, 초기 빌드 확인까지 동작하는지 확인한다. 실제 루프는 claude -p가 필요하므로 수동 테스트로 한다.

- [ ] **Step 3: 드라이런 테스트**

orchestrator.py 첫 부분만 실행하여 초기 빌드 + 테스트 수 파악이 되는지 확인:

```bash
cd /home/jeonguk/dev/lighthouse/repositories/autospec-poc
python3 -c "
import sys
sys.path.insert(0, '.autospec')
from evaluator import evaluate
result = evaluate('.', 0)
print(result)
"
```

Expected: `{'build_success': True, 'test_total': 25, 'test_passed': 25, 'test_failed': 0, 'test_diff': 25}`

- [ ] **Step 4: 커밋**

```bash
git add .autospec/orchestrator.py
git commit -m "feat(orchestrator): 자율 루프 메인 진입점 구현

- Claude Code CLI(claude -p)를 반복 호출하여 사이클 자동 실행
- 이전 사이클 결과를 프롬프트에 포함하여 중복 작업 방지
- 종료 조건: 최대 사이클, 연속 실패, 수렴 감지
- accept 시 유지, reject 시 git reset으로 롤백"
```

---

### Task 4: program.md 업데이트 — 커밋 지시 강화

**Files:**
- Modify: `.autospec/program.md`

orchestrator가 AI의 커밋 여부로 "변경이 있었는지" 판단하므로, program.md에 커밋 관련 지시를 명확히 해야 한다.

- [ ] **Step 1: program.md 수정**

기존 program.md의 "## 제약" 섹션 아래에 다음을 추가:

```markdown
## 커밋 규칙
- 작업이 끝나면 반드시 git commit을 수행하라
- 변경 사항이 없으면 커밋하지 마라
- 커밋 메시지는 한글로 작성하되, type prefix는 영문을 사용한다 (예: feat: 할일 삭제 기능 추가)
- 한 사이클에 하나의 커밋만 생성하라
```

- [ ] **Step 2: 커밋**

```bash
git add .autospec/program.md
git commit -m "docs(program): 커밋 규칙 섹션 추가

- orchestrator가 커밋 여부로 변경 감지하므로 커밋 규칙 명확화
- 한 사이클 한 커밋, 변경 없으면 커밋 금지"
```

---

### Task 5: 통합 테스트 — 실제 한 사이클 실행

**Files:**
- 이 태스크는 코드 작성이 아니라 실행 및 검증이다

- [ ] **Step 1: 모든 Python 테스트 통과 확인**

```bash
cd /home/jeonguk/dev/lighthouse/repositories/autospec-poc
python3 -m pytest .autospec/ -v
```

Expected: 15 passed (evaluator 9 + history 6)

- [ ] **Step 2: orchestrator.py로 한 사이클 실행**

```bash
python3 .autospec/orchestrator.py
```

관찰할 것:
- 초기 빌드 성공 + 테스트 수 출력
- AI 실행 → 새 커밋 생성
- evaluator가 빌드/테스트 결과 파싱
- accept/reject 판정
- runs/run-001.md 생성

첫 사이클이 완료되면 Ctrl+C로 중단해도 된다 (결과 확인이 목적).

- [ ] **Step 3: run 기록 확인**

```bash
cat .autospec/runs/run-001.md
```

기대: 사이클 번호, 판정, 테스트 결과, 커밋 메시지, 변경 파일이 기록되어 있음

- [ ] **Step 4: 결과 커밋 및 push**

```bash
git add .autospec/runs/
git commit -m "chore: orchestrator 첫 실행 결과 기록"
git push
```
