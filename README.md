# autospec

**Natural-language domain specs in, working Spring Boot service out.**

An autonomous keep-or-revert loop — inspired by [karpathy/autoresearch](https://github.com/karpathy/autoresearch) — that reads business rules written in plain Korean and iteratively builds, tests, and verifies a Spring Boot service until the spec is satisfied.

## What Happened

We wrote 5 domain documents (67 lines of Korean). The orchestrator ran **7 cycles in 26 minutes** and built a complete REST API from a 119-line skeleton:

| Cycle | What the AI Did | Tests | Lines | Time |
|-------|----------------|-------|-------|------|
| 1 | CRUD + validation + status transitions | 1 → 12 | +384 | 4m44s |
| 2 | Error response consistency + edge cases | 12 → 18 | +121 | 5m19s |
| 3 | 500 handler, null status check, test gaps | 18 → 22 | +97 | 4m29s |
| 4 | Lifecycle test, edge case coverage | 22 → 28 | +123 | 5m44s |
| 5 | Transactional safety, input validation tests | 28 → 34 | +101 | 5m58s |
| 6 | *(no changes — converging)* | 34 | 0 | 0m10s |
| 7 | *(no changes — converged, stop)* | — | — | — |

**Result:** 119-line skeleton → 950 lines of working Java. 34 passing tests. 5 accepts, 0 rejects. $0 cost (Claude Code CLI).

## How It Works

```
┌─────────────────────────┐
│  .autospec/domain/*.md  │  ← Human writes business rules (natural language)
│  .autospec/common/*.md  │  ← Human writes tech conventions (once)
└───────────┬─────────────┘
            │
            ▼
┌─────────────────────────┐
│    orchestrator.py      │  ← Loop controller (Python)
│                         │
│  1. Read previous runs  │
│  2. Build prompt        │
│  3. Call claude -p      │──────► Claude Code CLI
│  4. Evaluate result     │         reads specs,
│  5. Accept or reject    │         writes code,
│                         │         commits
└───────────┬─────────────┘
            │
            ▼
┌─────────────────────────┐
│     evaluator.py        │  ← Judge (no AI involvement)
│                         │
│  ./gradlew build        │
│  Parse JUnit XML        │
│  Count tests            │
│                         │
│  Accept: build pass +   │
│    tests pass +         │
│    test count ≥ prev    │
│                         │
│  Reject: rollback       │
│    git reset --hard     │
└─────────────────────────┘
```

Key principle: **the evaluator is outside the AI.** The AI writes code; a deterministic script judges it. Same as autoresearch's `prepare.py` being off-limits to the agent.

## Quick Start

```bash
# Clone
git clone https://github.com/jeongph/autospec.git
cd autospec

# Switch to the empty skeleton (domain docs + empty code)
git checkout demo/empty-to-working

# Requires: Java 17, Claude Code CLI (claude)
python3 .autospec/orchestrator.py
```

Watch the AI read your domain docs and build a REST API from scratch. Takes ~20-30 minutes, 0 API cost.

## Architecture

```
.autospec/                     # Human's area (AI cannot modify)
├── program.md                 # Agent instructions ("what to do")
├── common/                    # Tech conventions (all domains)
│   ├── 기술스택.md             #   Java 17, Spring Boot, H2, JUnit 5
│   ├── 응답규약.md             #   API response format, status codes
│   └── 인프라규약.md           #   Naming, package structure
├── domain/                    # Business rules (per domain)
│   └── 할일.md                #   Todo domain in plain Korean
├── eval.md                    # Evaluation criteria
├── orchestrator.py            # Loop controller
├── evaluator.py               # Build/test judge
└── history.py                 # Cycle records + AI context

src/                           # AI's area (AI writes here)
├── main/java/...              #   Service code
└── test/java/...              #   Test code
```

## Domain Documents

Domain docs are **pure natural language** — no code, no types, no API paths. Here's an excerpt from `할일.md`:

> 할일을 만들면 "대기" 상태가 된다.
> 작업을 시작하면 "진행중"으로 바뀌고, 끝나면 "완료"가 된다.
> 완료된 할일은 다시 되돌릴 수 없다.

The AI reads this, looks at the code, finds gaps, and fills them. It maps "대기" to `PENDING`, figures out which endpoint handles status changes, and writes the validation logic — all from natural language.

Technical conventions (response format, naming rules, DB settings) are separated into `common/` so domain docs stay business-pure.

## Safety

- **Reject on build failure** — if `./gradlew build` fails, the commit is reverted
- **Reject on test failure** — any failing test triggers rollback
- **Reject on test regression** — test count cannot decrease
- **Automatic rollback** — `git reset --hard HEAD~1` on reject
- **Max 3 consecutive failures** — stops if the AI can't make progress
- **Convergence detection** — stops when 2 consecutive cycles produce no changes
- **10-minute timeout** — per cycle, prevents runaway

## Cost & Time

| Metric | Value |
|--------|-------|
| AI cost | $0 (Claude Code CLI, included in subscription) |
| Demo duration | ~26 minutes (7 cycles) |
| Per-cycle time | 4-6 minutes |
| Lines generated | 826 (from 119-line skeleton) |
| Tests generated | 34 (from 1 context-load test) |
| Accept rate | 100% (5/5 in demo run) |

## Autoresearch Correspondence

| autoresearch | autospec |
|---|---|
| `program.md` | `.autospec/program.md` |
| `prepare.py` (eval, immutable) | `evaluator.py` (judge, no AI) |
| `train.py` (AI modifies) | `src/` (AI writes) |
| `val_bpb` (single metric) | test count + build pass (composite) |
| `uv run train.py` (5min) | `./gradlew build` + curl |

## License

[MIT](LICENSE)
