# 노바리움 마법학교 (Novarium Academy)

옛 마법학교 웹게임에서 영감을 받은 **오리지널** 2D 픽셀 웹게임.
원소 마을 출신 신입생이 되어 마법을 배우고, 들판에서 싸우고, 펫을 키우고, 기숙사 방을 꾸민다.

**백엔드 포트폴리오 프로젝트**다. 게임 규칙·보상·확률은 전부 서버가 판정하고, 클라이언트는 보여 주기만 한다.
그래서 동시성(같은 보상 두 번, 동시 구매, 교착), 트랜잭션 경계, 시간·난수 주입 테스트 같은 문제를 실제로 만나고 풀었다.

| | |
|---|---|
| 규모 | 서버 패키지 15개 · REST 엔드포인트 35개 · 테이블 21개(Flyway V1~V14) |
| 테스트 | 서버 418개 · 클라이언트 216개 · MVP 시나리오 E2E 1개(가입 → 2학년 진급, 실제 HTTP) |
| MVP | 아바타 → 학교장 미션 → 마법 수업 → 들판 전투·레벨업 → 펫 부화·동행 → 상점 → Lv10 진급 시험 → 2학년 |

## 시연

| 연습장 (마법 이펙트) | 전투 (턴제, 서버 판정) |
|---|---|
| ![연습장](docs/media/m1-practice-room.gif) | ![전투](docs/media/m4-battle.gif) |

| 퀘스트 게시판 | 기숙사 내 방 | 로살린 가구점 |
|---|---|---|
| ![퀘스트 게시판](docs/media/quest-board.png) | ![기숙사](docs/media/dorm-room.png) | ![가구점](docs/media/furniture-shop.png) |

## 기술 스택

| 영역 | 기술 |
|---|---|
| Server | Java 21 · Spring Boot 4 · Spring Data JPA · Spring Security(OAuth2 Resource Server, JWT) · Flyway · Bean Validation |
| DB | H2(로컬, MySQL 호환 모드) · MySQL |
| Client | Vite · TypeScript(strict) · Phaser 4 · [pixelfx](https://github.com/patch-gg/pixelfx) |
| 테스트 | JUnit 5 · AssertJ · MockMvc · Vitest |
| 실행 | Docker Compose (MySQL 8.4 · 서버 · nginx 리버스 프록시) |
| 개발 도구 | Claude Code + [ECC](https://github.com/affaan-m/ECC)(계획·TDD·리뷰·보안 스캔) + pixelfx skill |

## 아키텍처

```mermaid
flowchart LR
  subgraph Client["클라이언트 (Phaser + TypeScript)"]
    Scenes["씬 · HTML 패널<br/>(보여 주기만)"] --> Api["src/api<br/>fetch 래퍼 · 토큰 회전 single-flight"]
  end
  Api -- "REST /api/v1 · Bearer JWT" --> Sec
  subgraph Server["서버 (Spring Boot)"]
    Sec["Spring Security<br/>JWT 검증"] --> Ctl["Controller<br/>DTO(record) · @Valid<br/>로그인 횟수 제한"]
    Ctl --> Svc["Service<br/>트랜잭션 경계 · 소유자 확인"]
    Svc --> Dom["Domain<br/>전투 엔진 · 성장 · 배치 검증<br/>(순수 Java, Clock·RandomProvider 주입)"]
    Svc -- "도메인 이벤트 (동기, 같은 트랜잭션)" --> Lst["미션 · 일일 퀘스트 리스너"]
    Svc --> Repo["Repository<br/>JPA · 조건부 UPDATE · upsert · FOR UPDATE"]
  end
  Repo --> DB[("H2 / MySQL<br/>Flyway V1~V14<br/>CHECK · UNIQUE · FK")]
```

- **패키지는 도메인별** `controller / service / domain / repository / dto`. 의존은 한 방향(예: `battle → pet`)이고, 거꾸로 물어야 할 때는 인터페이스를 쓰는 쪽에 두는 의존성 역전으로 순환을 끊었다.
- **진행도는 도메인 이벤트로 센다.** 전투·수업·펫은 "무슨 일이 있었다"(`BattleWon`, `PetFed` …)만 발행하고, 미션·일일 퀘스트가 같은 트랜잭션 안에서 듣는다. 보상이 롤백되면 진행도도 함께 롤백된다.

```mermaid
sequenceDiagram
  participant C as 클라이언트
  participant B as BattleService
  participant M as 미션·퀘스트 리스너
  participant DB
  C->>B: POST /battles/{id}/commands {turn, action}
  B->>DB: 전투 상태 저장 (@Version, turn 확인 → 같은 명령 두 번은 409)
  B->>DB: 학생 경험치·별가루, 인벤토리 upsert
  B-->>M: BattleWon · MonsterDefeated (동기 이벤트)
  M->>DB: 진행도 +1 (조건을 채웠을 때만)
  B-->>C: 이벤트 목록 (클라이언트는 순서대로 연출만)
  Note over B,DB: 하나라도 실패하면 전부 롤백
```

## 백엔드에서 신경 쓴 것

| 주제 | 한 일 | 코드 |
|---|---|---|
| 인증 | Access JWT(30분) + DB 리프레시 토큰(SHA-256 해시 저장, 재발급마다 회전, 재사용 탐지 시 계정 토큰 전부 폐기), 로그인·가입 횟수 제한((IP, 이메일) 쌍 + IP 전체 → 429) | `auth/` |
| 동시성 | 같은 보상 두 번 방지(@Version + flush 순서), 동시 구매는 조건부 UPDATE(`WHERE stardust >= :cost`), 첫 획득은 upsert, 기숙사 저장은 클라이언트 version으로 낙관적 락 | `shop/` `dorm/` `battle/` |
| 교착 | 퀘스트 받기와 전투 보상의 잠금 순서를 학생 → 퀘스트로 맞춤(`SELECT … FOR UPDATE`) — 아래 트러블슈팅 | `quest/service/QuestService` |
| 데이터 무결성 | 마지막 방어선은 DB: UNIQUE(진행 중 전투 1개, 계정당 학생 1명), CHECK(수량 0~999, 받은 퀘스트는 완료), 복합 FK(조우표엔 그 들판 몬스터만) | `db/migration/` |
| 서버 판정 | 전투·확률·보상·시간은 서버만. 수업 시간은 서버 시계로 재고, 클라이언트는 결과값을 보내지 않는다(알려진 예외 1건은 문서화) | `battle/domain/BattleEngine` |
| 테스트 가능성 | 시간은 `Clock`, 난수는 `RandomProvider` 주입 → 60초·10분·하루를 기다리지 않고, 같은 시드로 같은 전투를 재현 | `common/` |
| 검증 | TDD, 중요한 동시성은 `CountDownLatch`로 두 트랜잭션을 동시에 출발시켜 불변식 확인, 일부러 코드를 깨서 테스트가 잡는지 확인(뮤테이션) | `src/test/` |

## 트러블슈팅

### 1. 퀘스트 보상을 받는 순간 전투가 끝나면 교착(Deadlock)

**상황.** 일일 퀘스트 받기는 ① 퀘스트 행을 조건부 UPDATE(받음 표시) → ② 학생 행(별가루)을 바꾼다. 전투 보상은 ① 학생 행을 flush → ② 이벤트 리스너가 같은 퀘스트 행을 upsert(진행도 +1)한다. 코드 리뷰에서 "둘이 동시에 돌면 서로가 잠근 행을 기다린다"는 지적이 나왔다.

**재현.** 두 작업을 `CountDownLatch`로 동시에 출발시키는 테스트를 먼저 썼다. 잠금을 빼면 H2가 실제로 `Deadlock detected`를 내며 한쪽을 강제 롤백했다 — 사용자에게는 500, 전투 보상까지 취소될 수 있는 상황.

**해결.** 잠금 **순서를 맞췄다.** 받기가 처음에 학생 행을 `SELECT … FOR UPDATE`(`@Lock(PESSIMISTIC_WRITE)`)로 잠그게 해 두 경로 모두 "학생 → 퀘스트" 순서가 됐다. 먼저 잡은 쪽이 커밋하면 다른 쪽이 이어서 진행한다. 덤으로 같은 학생의 받기끼리도 차례로 처리돼 "그날 3개를 다 받았나(보너스)" 판정이 엇갈리지 않게 됐다.

**배운 것.** 교착은 "두 트랜잭션이 같은 행들을 반대 순서로 잠글 때" 생긴다. 충돌이 드문 전투는 낙관적 락(@Version + 재시도), 여러 경로가 같은 행들을 짧게 바꾸는 받기는 비관적 락으로 순서를 고정 — 상황에 따라 섞어 쓴다.
([QuestService](server/src/main/java/com/novarium/quest/service/QuestService.java), [QuestFlowTest](server/src/test/java/com/novarium/quest/controller/QuestFlowTest.java))

### 2. 절반 확률로 실패하는 테스트 — 나노초 시계와 마이크로초 컬럼

**상황.** 수업은 60초가 지나면 만료된다. "정확히 60초째에는 아직 제출할 수 있다"는 경계 테스트가 다른 기능을 만들던 중 실패하기 시작했다. 변경을 되돌리면(stash) 통과해서 처음엔 내 코드 탓이라고 생각했다.

**원인.** 여러 번 돌려 보니 약 50% 확률로 실패했다. 테스트 시계는 `Instant.now()`라 100나노초 단위인데, DB 컬럼은 `TIMESTAMP(6)`(마이크로초)이고 저장할 때 **반올림**된다. 나노초 끝자리에 따라 저장된 시작 시각이 실제보다 조금 크거나 작아져, `>=` 비교 결과가 실행마다 달랐다.

**해결.** 테스트 시계를 저장 정밀도와 같은 마이크로초로 자르고(`truncatedTo(MICROS)`), 여러 번 연속 통과를 확인했다. 같은 시기에 "진행 중 수업" 쿼리(`>`)와 만료 판정(`>=`)의 부등호가 어긋난 버그도 찾아 맞췄다.

**배운 것.** "내 변경 전엔 통과했다"는 한 번의 실행으로는 약한 증거다. 경계 비교에 쓰는 시각은 저장 정밀도와 맞추고, 같은 규칙은 한 곳에서 표현한다.
([MutableClock](server/src/test/java/com/novarium/support/MutableClock.java))

<details>
<summary>그 밖에 겪은 문제들</summary>

| 문제 | 원인 | 해결 |
|---|---|---|
| 전투 중 다른 탭에서 쓴 물약·펫 먹이가 사라짐 | 전투가 끝날 때 전투 쪽 HP로 덮어씀 (같은 값의 주인이 둘) | 진행 중 전투가 있으면 전투 밖 회복은 409 |
| 동시 명령에서 409 대신 500 | Hibernate는 flush 때 INSERT를 UPDATE보다 먼저 보냄 → 버전 충돌보다 PK 중복이 먼저 | 보상 반영 전에 전투 행을 먼저 `saveAndFlush` |
| 휴식 확인 직후 시작된 전투에 회복이 덮어써짐 | 전투 시작은 학생 행을 안 바꿔서 @Version이 못 막음 | 전투를 만들 때 `OPTIMISTIC_FORCE_INCREMENT` |
| 아주 큰 좌표로 500 | `x + 너비`가 int 범위를 넘어 음수 → 범위 검사 통과 | 더하지 않고 빼서 비교 |
| 동시 저장 테스트가 버그를 못 잡음 | 두 요청이 실제로 엇갈리지 않아 앞의 검사가 막아 줌 | 판정 문장(조건부 UPDATE)을 직접 두 번 부르는 결정적 테스트 |
| MySQL로 띄우자 첫 기숙사 조회가 동시에 오면 500 (36번 중 27번) | MySQL 기본 REPEATABLE READ는 첫 읽기 스냅숏이 끝까지 가서, upsert 뒤 다시 읽어도 다른 요청이 막 넣은 행이 안 보임. 테스트는 모두 H2(READ COMMITTED)에서 돌았음 | 운영 연결도 READ COMMITTED (테스트가 검증한 수준과 맞춤) → 40번 중 0번 |

</details>

## 실행 방법

**Docker로 한 번에** (준비물: Docker) — MySQL + 서버 + 클라이언트(nginx)

```bash
cp .env.example .env   # JWT_SECRET(32바이트 이상)과 DB_PASSWORD를 채운다 — .env는 커밋하지 않는다
docker compose up --build
# → http://localhost:8080 (APP_PORT로 변경). 밖에 열리는 건 nginx 하나: /api만 서버로 넘기고, DB·서버 포트·Swagger는 닫혀 있다
```

```mermaid
flowchart LR
  B["브라우저"] -- ":8080" --> N["nginx<br/>정적 파일 · /api 프록시<br/>X-Forwarded-For 덮어쓰기"]
  N -- "/api" --> S["Spring Boot (prod)<br/>Swagger 끔"]
  S --> M[("MySQL 8.4<br/>볼륨 저장")]
```

**개발 모드** (준비물: JDK — 빌드용 JDK 21은 Gradle이 자동 설치, Node 20.19+ (Vite 8))

```bash
# 1. 시크릿: .env.example을 .env로 복사하고 JWT_SECRET(32바이트 이상)을 채운다 — .env는 커밋하지 않는다
cp .env.example .env
#    예) JWT_SECRET=$(openssl rand -base64 48)

# 2. 서버 — http://localhost:8080 (API 문서 /swagger-ui.html, 헬스 /actuator/health). 기본 DB는 인메모리 H2
cd server && ./gradlew bootRun

# 3. 클라이언트 — http://localhost:5173 (/api는 개발 서버 프록시로 8080에 넘긴다)
cd client && npm install && npm run dev
```

테스트:

```bash
cd server && ./gradlew spotlessCheck test    # 서버 단위·통합 테스트 (H2)
cd server && ./gradlew e2eTest               # MVP 시나리오 E2E — 실제 포트·HTTP로 가입부터 2학년 진급까지 (약 1분)
cd client && npm run lint && npm test && npm run build
```

## 문서

| 문서 | 내용 |
|---|---|
| [기획서](docs/01-기획서.md) | 컨셉, 핵심 재미, MVP 범위 |
| [세계관](docs/02-세계관.md) | 학교·마을·NPC·펫 설정 |
| [시스템 설계](docs/03-시스템설계.md) | 마법·펫·기숙사·상점·퀘스트 규칙과 수치 |
| [기술 설계](docs/04-기술설계.md) | 구조, API, ERD, 테스트·보안 |
| [개발 로드맵](docs/05-개발로드맵.md) | 마일스톤 M0~M8 |
| [진행 기록](docs/PROGRESS.md) | 작업 로그, 결정 사항(ADR 요약) |
| [이펙트 매핑](docs/06-이펙트매핑.md) | 게임 상황 ↔ pixelfx 이펙트 |
| [IP 가이드](docs/07-IP가이드.md) | 오마주 범위와 금지 사항 |

## Claude Code로 개발하기

이 프로젝트는 Claude Code로 "계획 → 테스트 먼저 → 구현 → 실행 확인 → 코드 리뷰 → 기록 → 커밋"을 작업마다 반복하며 만들었다 (`CLAUDE.md`의 작업 방식).

**1. 저장소 받기**
```bash
git clone https://github.com/<계정>/novarium.git
cd novarium
claude
```

**2. 플러그인 설치 (Claude Code 안에서, 처음 한 번)**
```
/plugin marketplace add patch-gg/pixelfx
/plugin install pixelfx@pixelfx
/plugin marketplace add https://github.com/affaan-m/ECC
/plugin install ecc@ecc
```
설치 후 Claude Code를 다시 시작한다.

**3. 진행**
```
/next      # 로드맵의 다음 작업을 한 사이클 진행
/status    # 진행 상황 요약
```

Claude Code는 `CLAUDE.md` → `docs/PROGRESS.md` → `docs/05-개발로드맵.md` 순으로 읽고 작업한다.

## 라이선스

코드: 추후 결정 · pixelfx 이펙트: MIT (patch-gg)
