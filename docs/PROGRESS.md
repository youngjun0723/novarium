# 진행 기록

> Claude Code는 작업을 마칠 때마다 맨 위 "현재 상태"를 고치고, "작업 로그" 맨 위에 한 줄 이상 추가한다.

## 현재 상태

- **현재 마일스톤**: M8 MVP 마무리 — **MVP 완료** (M0~M8)
- **다음 작업**: M9 완료. 로드맵 필수 작업 없음 — 남은 것은 M5-2b 룬 서버 채점(선택)과 "후속 (MVP 이후)" 목록. 무엇을 할지 사용자와 정한다
- **막힌 것**: 없음

## 실행 방법

**Docker로 한 번에** (M8-4): `.env`에 `JWT_SECRET`·`DB_PASSWORD`를 채우고 `docker compose up --build` → http://localhost:8080 (APP_PORT로 변경). MySQL 8.4 + 서버(prod 프로필) + nginx, 밖에 열리는 건 nginx 하나.

개발 모드 준비물: Node 20.19+(Vite 8), JDK 아무 버전(빌드용 JDK 21은 Gradle이 자동 설치). **`.env.example`을 루트 `.env`로 복사하고 `JWT_SECRET`(32바이트 이상)을 채워야 서버가 뜬다** (서버가 `../.env`를 자동으로 읽음).

```
# 서버 — http://localhost:8080 (헬스: /actuator/health, API 문서: /swagger-ui.html)
cd server && ./gradlew bootRun

# 클라이언트 — http://localhost:5173
cd client && npm install && npm run dev
```

검사 (커밋 전에 돌린다):

```
# 서버: 포맷 검사 + 테스트  (포맷 자동 정리: ./gradlew spotlessApply)
cd server && ./gradlew spotlessCheck test

# MVP 시나리오 E2E (docs/01 §6, 약 1분 — 가입부터 2학년 진급까지 실제 HTTP로)
cd server && ./gradlew e2eTest

# 클라이언트: 린트 + 포맷 검사 + 테스트 + 빌드  (포맷 자동 정리: npm run format)
cd client && npm run lint && npm run format:check && npm test && npm run build
```

## 버전 기록

| 항목 | 버전 | 확인일 |
|---|---|---|
| pixelfx | 0.3.1 (project scope, commit 5294518) | 2026-11-20 |
| ECC | 2.2.3 (project scope, commit 4adeee6) | 2026-11-20 |
| Java | 21 (Gradle toolchain 자동 설치, 로컬 JDK는 24) | 2026-11-20 |
| Spring Boot | 4.1.2 (Gradle 9.9.1, springdoc 3.2.0) | 2026-11-20 |
| 포맷·린트 | Spotless 8.11.0 + google-java-format 2.0.0 / ESLint 10.15 + typescript-eslint 8.73 + Prettier 3.10 | 2026-11-20 |
| Phaser | 4.2.1 (Vite 8.3.8, TypeScript 6.0.3, pixelfx는 커밋 5294518 고정) | 2026-11-20 |

## 주요 결정 (ADR 요약)

| 날짜 | 결정 | 이유 |
|---|---|---|
| 2026-11-20 | 모노레포(client/server/docs) | 문서·코드를 한곳에서 관리, Claude Code가 전체 맥락을 읽기 쉬움 |
| 2026-11-20 | 시간 의존 값은 접속 시 계산 | 스케줄러 없이 단순, 테스트 쉬움 |
| 2026-11-20 | Java 21은 Gradle toolchain(foojay)으로 자동 설치 | 개발 PC JDK 버전과 무관하게 같은 JDK로 빌드 |
| 2026-11-20 | 보안 기본값: health·Swagger만 공개, 나머지 401 | JWT(M2-1) 전에도 API가 실수로 열리지 않게 |
| 2026-11-20 | 화면 확대는 Scale.NONE + 정수 zoom(창 크기에 맞춰 재계산) | Scale.FIT은 소수 배율이 나와 픽셀이 뭉개짐 |
| 2026-11-20 | 클라이언트 TypeScript 7 → 6.0.3으로 내림 | typescript-eslint가 TS <6.1만 지원. 지원되면 다시 올림 |
| 2026-11-20 | pixelfx import 제한을 ESLint 규칙(no-restricted-imports)으로 강제 | src/fx/ 밖에서 직접 쓰면 lint 실패 |
| 2026-11-20 | 이펙트는 실시간 합성(FxLayer) 방식 확정, 스프라이트 시트 전환 불필요 | 스파이크에서 frost-nova 5개 동시 재생 60fps, 투명 합성 정상 |
| 2026-11-20 | FxLayer는 back/front 두 CanvasTexture, 이펙트가 없으면 합성 생략 | 캐릭터 앞뒤 배치 + 대기 중 CPU 낭비 방지 |
| 2026-11-20 | FIRE_1 이펙트를 fire/candle → impacts/hit-spark로 변경 (사용자 확인) | candle은 양초 소품 루프, hit-flash는 피격 반응이라 "불씨 튕기기"와 안 맞음 |
| 2026-11-20 | 프리셋 id ↔ pixelfx 모듈 일치를 Vitest로 자동 검사 | pixelfx 업데이트로 id가 바뀌면 테스트가 바로 실패 |
| 2026-11-20 | 연습장 허수아비는 시전자에서 190px 고정, act 없는 마법은 자체 act(자세·타격)를 붙임 | fireball-throw의 대상 거리가 190 고정. 6종 모두 같은 연출 흐름(시전→타격 정지→흔들림→허수아비 반응) |
| 2026-11-20 | FxLayer를 step()/render()로 분리 | 시전 act가 끝난 프레임에 대기 자세로 바꿔 캐릭터가 사라지는 프레임을 없앰 |
| 2026-11-20 | 리프레시 토큰은 DB 저장 + 회전 + 재사용 탐지 (사용자 확인, refresh_token 테이블 추가) | 탈취·로그아웃 대응 가능. access는 무상태 JWT 유지 |
| 2026-11-20 | JWT 검증은 Spring Security OAuth2 Resource Server(Nimbus, HS256) | 직접 만든 필터보다 서명·만료 검증 실수가 적음 |
| 2026-11-20 | 재발급 실패 시에도 "모두 폐기"는 커밋 (`@Transactional(noRollbackFor = BusinessException)`) | 예외로 롤백되면 탈취 대응이 사라짐. 통합 테스트로 확인 |
| 2026-11-20 | 리프레시 재사용 유예 10초 + 동시 요청은 거절만 | 탭 2개·재시도 같은 정상 상황을 탈취로 오인해 전부 로그아웃시키지 않게 (코드 리뷰 반영) |
| 2026-11-20 | 보안용 난수는 SecureRandom (RandomProvider 규칙의 예외, CLAUDE.md에 명시) | 토큰은 예측 불가능해야 함 |
| 2026-11-20 | 기력은 조회 때 계산만, 소비 직전에만 저장(남은 시간 이월) | 스케줄러·잦은 쓰기 없이 정확. 고정 Clock으로 경계값 테스트 |
| 2026-11-20 | 외형은 JSON 대신 skin/hair/outfit 정수 컬럼 3개(@Embeddable) | 범위를 DB·검증으로 강제 가능, JSON 직렬화 불필요. ERD 수정 |
| 2026-11-20 | 계정 id는 `@CurrentAccountId`(JWT sub)로만 받는다 | 본문·경로로 받지 않아 남의 계정으로 위장 불가 = 소유자 확인을 구조로 보장 |
| 2026-11-20 | 수치는 game-balance.yml(balance.student.*) | CLAUDE.md 규칙, 문서 03과 함께 관리 |
| 2026-11-20 | 토큰은 localStorage 저장 (httpOnly 쿠키는 보류) | 새로고침 유지가 목적, 서버 변경 없이 단순. XSS 시 노출 위험은 access 30분·리프레시 회전·재사용 탐지로 완화 |
| 2026-11-20 | 클라이언트 리프레시는 single-flight(동시 401도 1회) | 서버가 같은 리프레시 토큰의 두 번째 사용을 거절하므로 |
| 2026-11-20 | 입력 UI는 캔버스 위 HTML 오버레이(src/ui), 캔버스 한글은 쓰지 않음 | 한글 IME·자동완성 기본 지원. 8px 캔버스 한글은 뭉개짐 (사용자 확인) |
| 2026-11-20 | 개발 서버는 Vite 프록시로 /api → 8080 | 같은 출처라 CORS 설정 불필요 |
| 2026-11-20 | 맵은 문자 격자 데이터(src/data/maps) + 순수 파서(src/world), 타일 그림은 코드로 생성 | 외부 에셋·라이선스 없이 오리지널, 맵 규칙(테두리 막힘·스폰·문 도달)을 단위 테스트 |
| 2026-11-20 | 충돌은 타일 번호가 아니라 맵 데이터의 solid로, 플레이어는 발밑 히트박스(10×6) | 같은 그림도 막힘 여부를 따로 정할 수 있고 벽 앞까지 자연스럽게 접근 |
| 2026-11-20 | 장소는 WorldScene 하나 + 맵 레지스트리(문 마커 → 목적지·도착 마커), 링크 무결성은 Vitest | 장소가 늘어도 씬 코드는 그대로, 끊긴 문·도착 즉시 재이동을 테스트로 막음 |
| 2026-11-20 | 전환은 항상 떠 있는 TransitionScene이 iris 재생, 완전히 닫힌 순간(1.05초)에 맵 교체 | 씬이 바뀌어도 연출이 끊기지 않음 |
| 2026-11-20 | 마을 날씨(M3 완료 조건)를 M3-2에 포함: 잿불 언덕 횃불·화로, 서리호수 오로라(alpha 0.25)·눈보라(0.4) | 마을을 만드는 작업과 함께. 오로라는 하늘용이라 내려다보는 맵에선 약하게 |
| 2026-11-20 | **게임 재설계: 턴제 전투·레벨·진급을 MVP 핵심으로** (사용자 결정) | 원작의 중심이 턴제 RPG였음. 생활 콘텐츠(기숙사)는 부가로. 03 시스템설계 전면 개정, 로드맵 M4~M8 재편 |
| 2026-11-20 | 전투는 CTB(내 차례엔 시간 정지), 상성은 불↔서리·자연↔번개 쌍, 패배 페널티 없음 | 서버 결정적 판정·테스트 재현, 다른 원소 학습 동기, 하루 10~20분 게임 |
| 2026-11-20 | 능력치는 저장하지 않고 GrowthRule(레벨·원소·장비)로 계산, 현재 HP·MP만 저장 | 수치를 바꿔도 데이터 마이그레이션 불필요, 계산이 순수 함수라 테스트 쉬움 |
| 2026-11-20 | 1학년 Lv10 상한에선 경험치만 쌓고, 진급하면 쌓인 경험치로 즉시 레벨업 | 상한 때문에 사냥한 노력이 사라지지 않게 |
| 2026-11-23 | 전투는 상태(BattleState·BattleUnit)와 규칙(BattleEngine·BattleRule)을 분리한 순수 도메인, 결과는 이벤트 목록 | Spring·DB 없이 단위 테스트, 상태만 저장하면 이어하기, 클라이언트는 이벤트 연출만 |
| 2026-11-23 | 전투 난수는 SeededRandom(SplitMix64, 상태 long 하나) | java.util.Random은 상태를 꺼낼 수 없음. 명령마다 상태 저장 → 복원해도 같은 결과(테스트로 확인) |
| 2026-11-23 | 배율·난수·도망 확률은 정수 퍼센트·통분 계산 | double 오차로 내림 결과가 1 달라지는 일 방지 (코드 리뷰 반영) |
| 2026-11-23 | 거절된 명령은 검사를 모두 통과하기 전엔 상태·난수를 건드리지 않음 | 400 응답 후에도 전투가 그대로 이어지고 재현성 유지 |
| 2026-11-23 | 마법은 DB spell 테이블(시드), 몬스터는 spell_code 1개(마력형만, 소모 MP 0), 조우표는 약한 쪽 위주 50/35/15 (사용자 결정) | 배울 조건·FK를 DB로, 몬스터 AI 33% 규칙을 실제로 사용, Lv1 초반 부담 낮게 |
| 2026-11-23 | 몬스터·마법·조우·드랍 표는 yml이 아니라 Flyway 시드 + 문서 대조 테스트 (CLAUDE.md 예외 명시) | 행이 여러 개인 관계형 데이터라 FK·CHECK로 무결성 보장 |
| 2026-11-23 | 조우표는 복합 FK (monster_code, field, exam=FALSE) → monster | 다른 들판·시험 몬스터가 조우표에 들어가는 것을 DB가 막음 (코드 리뷰 반영) |
| 2026-11-23 | 기준 데이터 엔티티는 @Immutable, 조우표는 ORDER BY로 순서 고정 | 실수로 바꿔도 DB에 안 써짐 / 같은 시드 → 같은 조우 |
| 2026-11-23 | 최소 인벤토리(student_id, item_code, quantity)를 M4-4에서 만들고 드랍 지급, 전투 중 ITEM은 M7-2까지 400 (사용자 결정) | 로드맵의 "드랍 한 트랜잭션" 충족, item 테이블·FK는 M7-1 |
| 2026-11-23 | 입학 때 주 원소 1단계 마법은 안다, M5-1 전까지 규칙으로 계산 (사용자 결정) | 전투 화면에 마법 메뉴가 비지 않게, 수업은 나머지 마법용 |
| 2026-11-23 | 진행 중 전투 1개는 ongoing_student_id(진행 중일 때만 값) UNIQUE로 DB가 보장 | 부분 유니크 인덱스 없이 MySQL·H2 모두 동작. NULL은 UNIQUE에서 중복 허용 |
| 2026-11-23 | 중복 명령 방지 두 겹: turn 불일치 409 + battle @Version 낙관적 락(먼저 flush) 409 | 재시도·연타는 turn으로, 동시 요청은 버전으로. 먼저 flush해야 인벤토리 PK 충돌 500이 안 남 (리뷰 반영) |
| 2026-11-23 | 상태 JSON은 BattleSnapshot 레코드로만 직렬화, 도메인엔 Jackson 어노테이션 없음 | 저장 형식과 도메인을 분리, 저장→복원→이어하기 = 끊김 없는 결과(테스트) |
| 2026-11-23 | 들판 심볼은 순수 로직(world/symbols.ts) + 맵 마커, 닿은 심볼은 전투 시작 성공 시 30초 숨김(결과 무관, 승패별은 M4-6) | Phaser 없이 Vitest, 실패한 요청으로 심볼이 사라지지 않게 (리뷰 반영) |
| 2026-11-23 | WorldScene은 create()마다 세대 번호를 올려 늦게 온 전투 시작 응답을 버린다 | Phaser가 맵이 바뀌어도 같은 씬 객체를 재사용해 isActive()만으로는 못 거름 (리뷰 반영) |
| 2026-11-23 | 전투 화면은 응답의 최종 상태에서 이벤트를 되돌려(rewind) 명령 전 화면을 만든 뒤 다시 적용하며 연출 | 이전 응답을 들고 있지 않아도(새로고침·이어하기) 처음부터 연출, 끝나면 서버 값으로 맞춤. 순수 함수라 Vitest |
| 2026-11-23 | 전투 응답에 field·fleeable 추가 | 다른 들판에서 이어진 전투의 배경·패배 시 마을, 진급 시험의 도망 버튼 (리뷰 반영) |
| 2026-11-23 | 전투에서는 pixelfx act 프리셋 대신 대상 위치 이펙트 (FIRE_2·FROST_3) | act는 캐릭터를 직접 그려 전투 화면의 스프라이트와 겹침 |
| 2026-11-24 | M_FIRST_LESSON 조건을 "출신 원소 1단계 습득" → "수업 1회"로 (사용자 결정) | 주 원소 1단계는 입학 때 이미 알아서 수락 즉시 완료되는 문제 |
| 2026-11-24 | 미션 진행도는 수락 후 이벤트만 센다, 다른 원소 1단계는 먼저 배운 것 인정 (사용자 결정) | 통계 카운터 없이 단순. 이미 배운 마법을 다시 배울 수 없어서 예외 |
| 2026-11-24 | 미션 집계는 도메인 이벤트(sealed GameEvent) + 동기 @EventListener(MANDATORY), AFTER_COMMIT 아님 | 전투·수업은 미션을 모름. 보상과 진행도가 함께 커밋·롤백 (비동기면 유실·중복 가능) |
| 2026-11-24 | 쉼터 30초는 화면 연출, 서버는 즉시 회복 (사용자 결정). 전투 시작은 학생 version을 강제로 올림 | 횟수·기력이 이미 제한. "확인 후 행동" 사이에 끼어드는 전투 시작을 낙관적 락으로 잡기 위해 (리뷰 반영) |
| 2026-11-24 | 구매: 별가루 조건부 UPDATE + 인벤토리 upsert, 상한은 DB CHECK가 최종 판정 | 동시 구매에도 잔액 음수·갱신 손실·돈만 빠짐 없음. 엔티티 @Version은 쓰지 않고 version만 같이 올려 다른 곳의 낙관적 락과 맞춤 |
| 2026-11-24 | 가구 시드는 M7-5, 돌봄소 상점은 먹이만 (사용자 결정) | 가구 가격·크기·테마는 문서에 없음. 알은 무료 입양 |
| 2026-11-24 | 남은 시간은 서버가 "남은 초"로 주고 클라이언트는 받은 순간(performance.now)부터 센다 | 기기 시계가 달라도 버튼이 일찍 켜지거나 늦게 켜지지 않음 (리뷰 반영, M5-2 수업 마감과 같은 방식) |
| 2026-11-24 | 돌봄소는 본관 조교 피핀 대화로 들어가는 마당 화면(NurseryScene) | 별도 맵 없이 강의실과 같은 진입 방식, 맵·타일 추가 없이 오리지널 배경 |
| 2026-11-24 | 진급 시험에도 파티 펫 동행, 펫 HP는 먹이로만 회복(가득) (사용자 결정) | 시험 몬스터는 혼자 버겁고 앞 미션이 펫 훈련. 쓰러진 펫이 HP 1에 갇히지 않게 |
| 2026-11-24 | 전투 ↔ 펫 연결은 battle/service/PetCompanions (battle → pet 한 방향), 유닛 code = 종 | 순환 의존 없이, 종마다 1마리(UNIQUE)라 종으로 펫을 다시 찾음 |
| 2026-11-24 | 펫 알은 돌봄소 무료 입양(종마다 1마리), 쓰다듬기 하루는 04:00 KST (사용자 결정) | 상점(M7) 전에도 미션 체인 진행, 일일 퀘스트와 같은 하루 기준 |
| 2026-11-24 | 아이템 차감은 조건부 UPDATE(quantity >= n)로 원자적으로 | 읽고-빼고-쓰기는 동시 요청에 마지막 1개를 두 번 씀 (리뷰 반영). @Version 없이 DB가 직렬화 |
| 2026-11-24 | 진급은 시험 승리가 아니라 M_EXAM 보고 때 (docs/03 §9.1), 시험 오케스트레이션은 별도 exam 패키지 | 미션 보상 흐름과 하나로. battle↔mission 순환 의존 없이 exam → battle·mission 한 방향 |
| 2026-11-24 | 미션 보상은 reward_json 대신 컬럼 + mission_reward_item 표, 미션 NPC는 MVP에서 모두 학교장 | CHECK·PK로 검증되고 시드 테스트로 대조. 돌봄소 NPC는 M6 |
| 2026-11-23 | 몬스터 그림은 원소별 심볼 2배 (종별 그림은 후속) | MVP, 이름은 화면 아래 글자로 구분 |
| 2026-11-23 | 수업 시간은 서버가 잰 시작~제출 간격, 클라이언트는 정확도만 (사용자 결정) | 시간 조작으로 S 불가. 정확도는 클라이언트 값이라는 위험은 문서에 명시, 서버 채점은 후속 |
| 2026-11-23 | 거부(3초 미만)·만료(60초 초과)여도 비용은 환불 없음, 진행 중 수업은 학생당 1개 (사용자 결정) | 시작만 반복해 이득 볼 수 없게. 409에 진행 중 수업 번호를 담아 새로고침해도 이어서 제출 |
| 2026-11-23 | 주 원소 1단계는 spell_progress 행 없이 "입학 때 앎"으로 계산(SpellBook), 전투도 SpellBook 사용 | 학생 생성·마이그레이션을 건드리지 않음 |
| 2026-11-23 | 수업 결과는 lesson_session(@Version)을 먼저 flush, spell_progress에도 @Version | 동시 제출이 진행도 INSERT·갱신 충돌보다 먼저 409로 걸러짐 (M4-4와 같은 교훈) |
| 2026-11-23 | 수업 비용은 1 이상 (규칙 검증) | 비용 0이면 학생 행이 안 바뀌어 @Version이 동시 시작을 못 막음 (리뷰 반영) |
| 2026-11-23 | 룬 정확도는 클라이언트 채점 유지, 서버 채점은 로드맵 M5-2b 후속 (사용자 결정) | MVP 일정 우선. CLAUDE.md 서버 계산 규칙의 알려진 예외로 명시 |
| 2026-11-23 | 룬 채점: 같은 수(32)로 리샘플 후 순서대로 짝지은 점 평균 거리 + 길이 비율 | 거꾸로·일부만 그리기는 자연히 낮은 점수, 순수 함수라 Vitest |
| 2026-11-23 | 강의실 남은 시간은 서버 값끼리(expiresAt−startedAt) 계산하고 0초가 돼도 화면이 끝내지 않음 | 기기 시계가 틀려도 비용만 날리는 일 없음, 만료는 서버가 판정 (리뷰 반영) |
| 2026-11-23 | 개발 서버에서만 window.game 노출 | 브라우저 자동 확인용, 배포 빌드엔 없음 |
| 2026-11-25 | 온실 쉼터는 별도 맵 없이 본관 서쪽 벽 유리문 → 쉼터 화면(RestScene) | 문서에 위치가 없고, 시설 하나라 맵을 늘리지 않음. 맵 spots로 NPC처럼 다가가 쓴다 |
| 2026-11-25 | 쉼터 30초는 다 채운 뒤 요청, 누를 때 서버 상태를 다시 읽어 거절될 휴식은 미리 막음 | 회복은 여전히 서버 판정. 기다린 뒤 거절당하는 경험만 없앰 (리뷰 반영) |
| 2026-11-25 | 쉬는 동안 이펙트 water/bubbles → status/sleep (docs/06 수정) | bubbles는 물속 수면선을 함께 그려 공중에서 어색함 |
| 2026-11-25 | 일일 퀘스트 목록은 (학생, 날짜) 시드로 계산, 행은 upsert로 지연 생성 | 자정 배치 없음, 같은 순간 첫 이벤트 두 개도 PK 충돌 없음. 목표 수치·펫 없을 때도 먹이 퀘스트는 사용자 결정 |
| 2026-11-25 | 로그인·가입 횟수 제한을 M8-2에 추가 ((IP, 이메일) 쌍 + IP 전체, 가입은 IP당), 서버 메모리 | 사용자 결정. 이메일만으로 세면 남의 계정을 잠글 수 있음. 여러 대로 늘리면 Redis |
| 2026-11-25 | AgentShield의 에이전트 설정 지적(권한 목록·훅·프롬프트 방어)은 조치 안 함 | 사용자 결정. 게임 코드가 아니라 작업 도구 설정 |
| 2026-11-25 | MVP E2E는 API E2E(실제 포트·HTTP, 테스트 시계로 시간만 앞당김, 별도 e2eTest 태스크) | 사용자 결정. 브라우저 E2E는 룬 그리기·전투 수백 판을 UI로 해야 해 느리고 불안정. 수치는 실제 값 그대로, 난수는 고정 시드(리뷰 반영) |
| 2026-11-25 | 가구 16종(깃발 ×4 따로)의 크기·가격·판매처, M7-5를 a/b로 나눔 | 사용자 결정. 마을 상점은 그 마을 깃발, 나머지는 로살린 가구점 |
| 2026-11-25 | 기숙사 저장의 낙관적 락은 JPA @Version 대신 조건부 UPDATE(`WHERE version = :읽은 값`) | 클라이언트가 들고 있던 version과 비교하는 것이 핵심이라 한 문장으로 판정, 진 쪽은 409. 배치가 같아도 version이 올라 "다른 탭에서 저장했다"를 항상 알아챔 |
| 2026-11-26 | 토큰 정리: 폐기 안 된 만료 행은 바로, 폐기된 행은 만료 뒤 30일 보관 후 · 1000개씩 · 매일 새벽 @Scheduled | 폐기된 행은 다시 오면 탈취 탐지에 필요(refresh가 폐기를 만료보다 먼저 봄, 리뷰 반영). 큰 DELETE 한 번은 잠금·undo 로그가 길어 로그인·재발급을 막음. 여러 대여도 멱등이라 분산 잠금은 보류 |
| 2026-11-26 | 로그아웃은 리프레시 토큰만 폐기, 모르는·폐기된 토큰도 204, 회전된 옛 토큰으로 로그아웃은 탈취 대응 안 함 | 멱등·존재 여부 비노출. 로그아웃은 새 토큰을 주지 않아 공격자 이득이 없고, 응답을 못 받은 클라이언트가 옛 토큰을 들고 있는 경우가 더 흔함 |
| 2026-11-26 | 로그아웃한 토큰이 유예 뒤 재발급에 다시 오면 계정 토큰 전부 폐기 (회전과 같은 규칙 유지) | 정상 클라이언트는 로그아웃 때 토큰을 지우므로 다시 나타나면 사본이 있다는 뜻. 폐기 사유 컬럼으로 나누는 안은 오탐 경로가 거의 없어 보류 |
| 2026-11-26 | 운영 MySQL 연결은 READ COMMITTED (Hikari transaction-isolation) | MySQL 기본 REPEATABLE READ에서 upsert 후 다시 읽기가 다른 요청의 행을 못 봐 500(compose 재현 27/36). 쿼리마다 고치는 대신 모든 테스트가 검증한 H2와 같은 수준으로 맞춤 → 0/40 |
| 2026-11-26 | Docker Compose: 밖에는 nginx 하나만, /api만 프록시, X-Forwarded-For는 덮어쓰기 | 서버·DB·actuator·Swagger를 밖에 안 보이게, 사용자가 보낸 XFF로 횟수 제한을 피하지 못하게 (compose에서 위조 XFF 6번 → 6번째 429 확인) |
| 2026-11-25 | 퀘스트 받기는 학생 행을 먼저 비관적 잠금(FOR UPDATE) | 전투 보상과 잠금 순서(학생 → 퀘스트)를 맞춰 교착 방지, 같은 학생의 받기도 직렬화돼 보너스 판정이 엇갈리지 않음 (리뷰 반영) |
| 2026-11-23 | state_json(LONGTEXT)은 String 매핑(@Lob 아님) | H2 MySQL 모드가 VARCHAR로 보고, Hibernate는 VARCHAR 계열을 같은 타입으로 검증. MySQL 기동은 미확인 |

## 작업 로그

- 2026-11-26 — [M9-2] 만료 토큰 정리: RefreshTokenCleanup(@Scheduled cron 04:30 Asia/Seoul, novarium.auth.token-cleanup — 잘못된 값이면 시작 실패), 폐기 안 된 만료 행(expires_at <= 지금, isExpired와 같은 경계)과 만료 뒤 30일 지난 폐기 행을 batch-size(1000)개씩 DELETE … LIMIT(네이티브), 묶음마다 TransactionTemplate 짧은 트랜잭션, 기준 시각 한 번 고정. V14 expires_at 인덱스. SchedulingConfig(@EnableScheduling, 게임 규칙은 여전히 접속 시 계산), test 프로필 cron "-". 테스트 먼저: RefreshTokenCleanupTest 3건(배치 2개씩 5개 모두 삭제·폐기 미만료와 활성은 남김, 폐기 행은 만료 직후 남고 30일 뒤 삭제, 만료 1µs 전은 남김) — 반복을 빼면 실패하는 것 확인(뮤테이션). 실행 확인: 리프레시 수명 1초·cron 5초로 띄워 로그인 3번 → "3개를 정리했습니다" 로그, 잘못된 cron은 시작 실패. MySQL 8.4 임시 컨테이너에서 DELETE … LIMIT 2씩·EXPLAIN이 인덱스 range 사용 확인(컨테이너 삭제). 리뷰 반영: 폐기 행을 만료 즉시 지우면 만료된 옛 토큰 재사용 탐지가 사라짐 → 30일 보관(테스트 먼저), 설정 검증(cron·zone·보관 기간), 경계 테스트. DELETE … ORDER BY는 H2 미지원이라 뺌(MySQL 8 기본 ROW binlog라 복제 문제 없음, 주석). 테스트 서버 418. 다음: 사용자와 결정
- 2026-11-26 — [M9-1] 서버 로그아웃: POST /api/v1/auth/logout {refreshToken} → 204, 조건부 UPDATE 한 문장(revokeIfActiveByHash)으로 그 토큰만 폐기. 멱등(두 번·모르는 토큰도 204), 회전된 옛 토큰으로 로그아웃해도 새 토큰은 살아 있음, 만료된 access가 붙어도 됨(/auth/** Bearer 무시), 빈 토큰 400. 로그아웃한 토큰을 나중에 재발급에 쓰면 기존 재사용 규칙대로 계정 토큰 전부 폐기(테스트로 고정). 클라이언트: src/api/logout.ts(토큰 먼저 지우고 → 서버 요청, 실패는 삼킴), HUD 로그아웃 버튼. 테스트 먼저: 서버 LogoutFlowTest 6건, 클라이언트 logout.test 4건. 브라우저 확인(8081/5175): 로그아웃 → POST /logout 204 → localStorage 비움 → 타이틀, 옛 토큰 재발급 401 — 확인 후 포트로 찾아 종료. 리뷰 반영: 리프레시 응답을 기다리는 중 로그아웃하면 서버가 새로 준 토큰이 살아 남던 것 → 그 토큰도 폐기 요청(테스트 먼저). 남긴 것(문서화): 서버 폐기 실패 시 그 토큰은 만료까지 유효, /logout 횟수 제한 없음(/refresh와 같음). 테스트 서버 415·클라이언트 216. 다음: M9-2
- 2026-11-26 — [M8-4] Docker Compose 실행: docker-compose.yml(MySQL 8.4 healthcheck → 서버 prod 프로필 healthcheck → nginx, 밖에는 nginx만 APP_PORT=8080), server/Dockerfile(JDK 빌드 → JRE 실행, root 아닌 사용자, sh ./gradlew + git 실행 권한), client/Dockerfile(node:22 빌드 — pixelfx가 GitHub 의존이라 git 필요 → nginx), client/nginx.conf(/api만 프록시, X-Forwarded-For 덮어쓰기, Docker DNS 재조회, server_tokens off), application-prod.yml(DB는 환경 변수만·기본값 없음, Swagger·H2 콘솔 끔, READ COMMITTED), .env.example(APP_PORT, compose 설명). 테스트 먼저: ProdProfileTest 3건(Swagger 404·헬스 200·격리 수준). 실제 compose 확인: Flyway V1~V13 MySQL에서 적용·JPA validate 통과, 스모크(가입·로그인·학생·기숙사 upsert·저장·409·전투 승리·퀘스트·위조 XFF 6번째 429·actuator/api-docs 밖에서 안 보임·화면), 컨테이너 다시 만들어도 데이터 유지, 브라우저로 가입 → 학생 등록 화면. 리뷰 반영: MySQL REPEATABLE READ에서 첫 기숙사 조회 동시 500·퀘스트 빈 목록(27/36 재현) → READ COMMITTED(0/40), gradlew 실행 권한(macOS·Linux 빌드 실패), healthcheck 비밀번호를 MYSQL_PWD로, 서버 healthcheck + nginx 재조회(서버만 다시 만들어도 401 정상 확인). 남긴 것(문서화): Docker Desktop에서는 모든 사용자가 게이트웨이 IP 하나로 보여 IP 단위 제한을 같이 받음, MySQL 자동 테스트(Testcontainers)는 없음 — compose로 수동 확인. 검증용 스택·볼륨·이미지·임시 .env는 지움. 테스트 서버 409·클라이언트 212. 다음: MVP 이후 작업을 사용자와 결정
- 2026-11-25 — [M8-3] 포트폴리오 README: 소개·규모(패키지 15, 엔드포인트 34, 테이블 21, 테스트 서버 401·클라이언트 212·E2E), 시연(기존 GIF 2 + 새 스크린샷 3: 퀘스트 게시판·기숙사 내 방·로살린 가구점, 검증 서버 8081/5175에서 찍어 게임 화면 960×540으로 자름 — 찍은 뒤 포트로 찾아 종료), 기술 스택, 아키텍처(Mermaid: 클라이언트 → JWT → Controller·Service·Domain·Repository → DB, 도메인 이벤트 시퀀스), 백엔드에서 신경 쓴 것 표, 트러블슈팅 2건(퀘스트 받기 교착·잠금 순서, 절반 확률로 실패하는 테스트·시각 정밀도) + 그 밖의 사례 5건 표, 실행 방법(.env → 서버 → 클라이언트, 테스트·E2E), 문서 표(PROGRESS 추가, 로드맵 M0~M8), Claude Code 개발 방식은 아래로. 상대 링크·이미지 16개 모두 실제 파일 확인. 리뷰 반영(README와 함께 M8-2 코드도 지적됨, 테스트 먼저): 먹이의 '전투 없음' 확인 직후 다른 탭에서 전투가 시작되면 여전히 먹이만 사라질 수 있던 것 → 먹이도 학생 version을 OPTIMISTIC_FORCE_INCREMENT(전투 시작과 같은 행이라 겹치면 409, 뮤테이션으로 테스트 확인), 펫 훈련도 HP를 채우므로 전투 중 409, 횟수 제한 기록이 1만 개를 넘으면 매 요청 전체를 훑던 것 → 상한 10만·정리는 1분에 한 번·가득 차면 새 주소는 세지 않음(fail-open), 프록시 뒤에서 모두가 같은 IP로 세지던 것 → server.forward-headers-strategy=native(내부망 프록시의 X-Forwarded-For만, 실제 포트 테스트), retryAfterSeconds 올림 + Retry-After 헤더, README 준비물 Node 20.19+(Vite 8, client/package.json engines)·아키텍처 그림에서 횟수 제한 위치(컨트롤러). 테스트 서버 406·클라이언트 212·E2E 통과. 다음: M8-4
- 2026-11-25 — [M8-2] 보안·리뷰: 사전 점검 — npm audit 0건, docs/04 §7 체크리스트 항목 모두 구현돼 있음, 로그인·가입 횟수 제한 없음 → 추가(사용자 결정). AuthRateLimiter(서버 메모리, 창 단위, Clock 주입): 로그인 실패는 (IP, 이메일) 쌍 15분 5번 + IP 전체 20번, 가입은 IP당 1시간 10번 → 429 TOO_MANY_ATTEMPTS(details.retryAfterSeconds). 막혀 있으면 BCrypt 비교 전에 거절, 성공하면 그 쌍만 지움, 없는 계정도 똑같이 셈, 끝난 창은 1만 개 넘으면 치움. 설정 novarium.auth.limit(잘못되면 시작 실패), test 프로필은 넉넉히. 테스트 10건(단위 7: 쌍·IP·창·성공 초기화·가입·정리, API 3: 맞는 비밀번호도 429·다른 IP는 통과·없는 계정·가입). 전체 코드 /code-review(server/src/main/java, client/src): 중요 1 — 전투 중 펫 먹이는 먹이만 쓰고 HP가 전투 끝에 덮어써짐 → 409 BATTLE_ALREADY_ONGOING(재현 테스트 먼저). pet → battle 순환을 피하려고 pet에 OngoingBattles 인터페이스, 구현은 battle 패키지(의존성 역전). 그 밖에 전투 화면 recover가 다른 전투를 이어받던 것 → id가 다르면 끝난 것으로, Student @Version 주석 위치, 시드 비트 수 주석. 남긴 것(문서화): 응답을 잃은 전투 결과를 HP ≤ 1로 추정(서버가 마지막 전투 결과를 주는 API는 후속), 전투 중 미션 보고 레벨업 회복 덮어쓰기(화면상 불가), Swagger 공개(M8-4 운영 프로필에서 끔). 테스트 서버 401·클라이언트 212·E2E 통과(같은 시드 같은 결과). /security-scan: B(78) 그대로 — 지적은 에이전트 설정뿐(조치 안 함, 사용자 결정). 다음: M8-3
- 2026-11-25 — [M8-1] E2E 시나리오: API E2E로 결정(사용자). MvpScenarioE2ETest(@Tag e2e, RANDOM_PORT, java.net.http로 실제 HTTP, MutableClock): 가입·아바타 → M_WELCOME(학교장 대화) → M_FIRST_LESSON(서리 숨결 수업, 서버 시계 +5초) → 견습 지팡이 장착 → M_SCOUT(재바람 들판 5마리) → M_OTHER_ELEMENT(서리 숨결 습득) → M_PET(알 → +10분 → 부화 → 동행) → M_TRAINING(펫과 10승) → Lv10까지 들판 전투 → 참나무 지팡이·체력 물약 구매·장착 → M_EXAM(숯불 골렘, 지면 회복 후 재도전 5회까지) → 2학년. 전투 규칙: 학생은 HP 35% 아래면 물약, 아니면 상성(docs/03 §2.4)을 본 가장 센 마법이 평타보다 셀 때 마법, 펫은 스킬 우선, 가장 약한 적부터. 전투 사이 HP 절반 아래면 쉼터(횟수·기력이 없으면 시계를 하루 앞당김), 다친 펫은 먹이(없으면 돌봄소에서 삼). JWT 검증도 같은 시계라 시간을 앞당기면 다시 로그인. 실패하면 메시지에 지나온 단계. Gradle: test는 e2e 제외, e2eTest 태스크 추가. 3회 연속 통과(159~171판, 시험 1회차 통과, 약 1분), 일반 테스트 390 그대로. 리뷰 반영: 실제 난수라 운에 따라 실패할 수 있던 것 → 고정 시드 RandomProvider(@Primary SeededRandom, CLAUDE.md 규칙대로, -De2e.seed로 바꿀 수 있음 — 같은 시드 두 번 결과 동일, 시드 42도 통과), 하루를 앞당기면 펫 배고픔이 0이 돼 전투에서 빠지는데 HP만 보고 먹이를 줘서 영영 못 돌아오던 것 → 배고픔도 보고 먹임, 먹이 실패는 PET_FULL만 허용, 상점 가격을 테스트에 박지 않고 서버에서 읽음, e2eTest가 UP-TO-DATE로 건너뛰지 않게. 다음: M8-2
- 2026-11-25 — [M7-5b] 기숙사 화면: 본관 동쪽 벽 안쪽에 나무 아치문(DORM_ARCH, 마을 이동문처럼 테두리 안 칸 — 테두리는 막혀 있어야 한다는 맵 테스트) → 새 맵 기숙사 별채(20×12, 학생 방 문 ROOM_DOOR, 내 방은 spots kind 'room'), 로살린 NPC(가구점 ROSALYN_FURNITURE). DormScene: 서버 방 크기로 나무 바닥, 가구 16종을 코드로 그린 텍스처(furnitureTexture), 들기·놓기·다시 들기·R 회전(90·270이면 가로세로 바뀜, 그림은 가운데 기준 회전)·ESC·되돌리기·저장, 놓을 자리 미리보기(초록/빨강). 순수 함수 src/dorm/layout.ts(차지 칸·놓을 수 있나 범위→겹침→남은 개수·칸의 가구·남은 수·변경 여부) + Vitest 6건, 레지스트리·NPC 테스트 갱신(총 212). 브라우저 확인(8081/5175): 본관 아치문 → 별채, 로살린 대화 → 가구점(가구 설명·크기), 내 방: 러그·의자 놓기, 겹침 안내, 저장 → version 1, 다른 탭(curl)이 먼저 저장 → 화면 저장 409 → 최신 방(version 2) 다시 불러옴, 변경 있으면 나가기 두 번. 확인 끝난 검증 서버·클라이언트는 포트로 찾아 종료 — M7-4b 때는 백그라운드 작업만 멈춰서 java·vite 프로세스가 남아 있었음(이번에 발견해 정리). 리뷰 반영: 든 가구가 있을 때 저장하면 그 가구가 방에서 사라지던 것 → 먼저 놓거나 내려놓으라고 막음, 409 뒤 다시 불러오기가 실패하면 버튼이 모두 잠기고 '불러왔다'고 거짓 안내하던 것 → 성공했을 때만 안내·실패해도 render, 들었다 같은 자리에 놓아도 '변경 있음'이던 것 → 놓인 자리 집합으로 비교(테스트 먼저), 주석 위치 2곳, 로살린 대사(모든 방 문에 별 문패가 있어 '왼쪽에서 두 번째 문'으로). /security-scan(마일스톤 끝, npx ecc-agentshield): B(78), 시크릿·훅·MCP 100, 권한 90, 지적 14건은 모두 에이전트 설정(CLAUDE.md 프롬프트 방어 항목, settings.json permissions 블록·PreToolUse 훅 없음) — 이전 마일스톤과 동일, 조치 안 함. **M7 완료.** 다음: M8-1
- 2026-11-25 — [M7-5a] 기숙사 API: M7-5를 a(서버)/b(화면)로 나눔·가구 표(사용자 결정). Flyway V13: item에 width·height·theme(+CHECK: 1~2칸, 가구가 아니면 1×1), 가구 16종, 로살린 가구점(ROSALYN_FURNITURE, 공용 12 + 나무·폭풍 깃발), 잿불 대장간·서리 공방에 그 마을 깃발, dorm_room(UNIQUE 학생)·furniture_placement(CHECK 좌표 0~9·0~5, 회전 0/90/180/270). balance.dorm(10×6, DB 범위 밖이면 시작 실패). dorm 패키지: DormLayout(순수 검증 — 가구인가·회전 → 범위 → 겹침 → 보유), DormService(방은 upsert로 지연 생성, 저장은 version 확인 → 검증 → 조건부 UPDATE로 version +1 → 지우고 다시 넣기), GET/PUT /dorm/room. 응답에 가진 가구(놓은 수 포함), 상점 목록에 width·height·theme. NPC rosalyn. 테스트 18건 추가(총 390): 배치 검증 8, 흐름 10(빈 방, 저장·가방 유지, 같은 배치도 version +1, 옛 version 409·그대로, 검증 400·그대로, 형식, 학생별 방, 가구점·NPC, 동시 저장, 조건부 UPDATE). 뮤테이션: version 조건을 지워도 HTTP 동시 테스트는 통과(두 요청이 실제로 엇갈리지 않아 앞의 version 비교가 막음) → 조건부 UPDATE를 직접 두 번 부르는 테스트를 추가해 잡음. 리뷰 반영: 아주 큰 좌표(x = int 최대)에서 x + 너비가 넘쳐 범위 검사를 통과하고 500이 나던 것 → 빼서 비교(재현 테스트 먼저), 방 조회마다 INSERT … ON DUPLICATE KEY를 보내던 것 → 있으면 읽기만, 60개 상한 주석(밸런스가 아니라 DB 최대 방 기준의 요청 크기 제한), 마을 상점의 깃발 설명이 빈칸이던 것 → 클라이언트 itemEffectText에 가구(기숙사 가구 · 칸 크기)와 ShopItem width·height·theme. 다음: M7-5b
- 2026-11-25 — [M7-4b] 퀘스트 게시판 화면: src/api에 quests.daily/claim과 타입, 본관 게시판 칸(B)을 시설 자리(spots kind 'quests', SpotKind = rest|quests)로 — NPC가 아니라 서버 NPC 목록은 그대로, 게시판 타일에 부엉이 '노트'를 그림. QuestPanel: 노트의 한마디(남은 일·받을 것·끝 — 날짜 경계는 숫자 없이 '날이 바뀌면'), 3개의 이름·진행도·받기/받음/진행 중, 보상·보너스 안내(서버 값). 받기 버튼은 서버가 완료라고 준 것에만, 두 번 눌러도 busy로 한 번, 받은 뒤 HUD와 목록을 서버에서 다시 읽음, 실패(409 이미 받음·400 날이 바뀜)도 메시지 후 목록 다시 읽기. 보는 동안 걷기·HUD 패널 잠금. 순수 함수 src/quest/view.ts + Vitest 6건(총 197). 브라우저 확인(검증용 서버·클라이언트를 8081/5175에 따로 띄움 — 8080/5173은 이미 다른 프로세스가 쓰고 있어 건드리지 않음): 수업 1회 후 받기 → 별가루 100→115(두 번 클릭해도 한 번), 받음 표시·노트 대사 갱신, 이미 받은 퀘스트 다시 받기 → 409 메시지·목록 재조회, 닫으면 다시 걸음. 리뷰 반영: 받은 뒤 목록 재조회가 실패하면 성공 문구에 '목록을 다시 읽지 못했어요'를 붙임(실패 문구로 덮지 않음), 받기 실패 시 ApiError가 아닌 네트워크 오류(응답만 잃고 서버는 지급했을 수 있음)도 목록·HUD를 다시 읽음, places 주석. 다음: M7-5(부가)
- 2026-11-25 — [M7-4a] 일일 퀘스트 API: M7-4를 a(서버)/b(게시판 화면)로 나눔(사용자 결정). Flyway V12(daily_quest, UNIQUE(학생·날짜·종류), CHECK 진행도 ≤ 목표·받았으면 완료), balance.quest(하루 3개, 목표 전투 3승·수업 1·먹이 2·휴식 1 — 사용자 결정, 별가루 15 + 학점 1, 보너스 30, 04시 KST), quest 패키지: DailyQuests.pick((학생·날짜) 시드로 4종 중 3개 — 저장 없이 하루 동안 같음, 펫 없어도 먹이 퀘스트 나옴), QuestType.counts, QuestService(이벤트 리스너는 upsert 한 문장으로 진행도 +1·목표에서 멈춤, 목록을 열기 전 일도 셈 / 받기는 내 것→오늘→안 받음→완료 확인 후 조건부 UPDATE, 세 번째 수령에 보너스), GET /quests/daily·POST /quests/daily/{id}/claim. 새 이벤트 PetFed·Rested(먹이·휴식을 실제로 쓴 뒤에만 발행). 테스트 14건 추가(총 356) + PetFlowTest에 PetFed 확인: 고르기 결정성·분포, 이벤트 매핑, 목표에서 멈춤, 목록 전 이벤트, 보상·보너스·두 번 받기 409, 남의 것 404, 지난 날 QUEST_EXPIRED, 동시 수령 보상 불변식, 쉼터 Rested. 리스너 집계 제거 뮤테이션 4건 실패 확인. 리뷰 반영: 받기(퀘스트 → 학생 순)와 전투 보상(학생 → 퀘스트 순)의 잠금 순서가 반대라 교착 → 받기가 학생 행을 먼저 SELECT … FOR UPDATE(재현 테스트: 잠금 없으면 H2 "Deadlock detected"), 고정 시드는 의도된 예외로 문서화. 다음: M7-4b

- 2026-11-25 — [M7-3b] 상점·가방·쉼터 화면 (클라이언트): api에 shops·inventory·equip·greenhouse 추가(서버 DTO 그대로), shop/view.ts(아이템 설명·수량 1~99·가방 버튼·전투 물약 목록·쉼터 사전 판정·진행률, Vitest). 상점: 도르칸=잿불 대장간, 세이라=서리 공방, 피핀=돌봄소 먹이 — NPC 대화 끝 선택 패널(offerClassroom·offerNursery를 offerVisit 하나로), ShopPanel(진열·가진 수·별가루, 구매 후 HUD 갱신). HUD "가방"(BagPanel: 지팡이 장착·해제, 물약 쓰기). 전투 "아이템" 메뉴(서버 가방에서 물약 → 살아 있는 아군 대상, ITEM_USED 연출 + holy/heal). 온실 쉼터: 본관 서쪽 벽 유리문 타일(맵 spots), RestScene(코드로 그린 유리 온실·벤치, water/fountain, 쉬는 30초 status/sleep, 다 쉬면 holy/heal-aoe). 클라이언트 테스트 17건 추가(총 191). 브라우저 확인: 가득이면 미리 거절, 30초 뒤 HP·MP 가득·기력 −10·남은 횟수 −1, 구매·잔액 부족·수량 150→99, 장착 마력 10→13→10, 가득일 때 물약 거절, 전투 물약 HP 54→60·물약 없음 안내. 리뷰 반영: 쉬기 누를 때 서버 상태(기력·횟수·진행 중 전투)를 다시 읽어 판정(오래된 기력·전투 중 30초 뒤 409 방지), 상점·선택 패널 동안 HUD 버튼 잠금(패널 겹침), 쉼터 문구에서 서버 수치 제거, 상점 이름 주석 정정. docs/01 첫 줄 "치며"는 사용자 편집이라 커밋에서 제외. 다음: M7-4

- 2026-11-24 — [M7-3a] 온실 쉼터 API: M7-3이 커서 a(서버)/b(화면)로 나눔. Flyway V11(student.rest_count·rest_date), balance.rest(기력 10·하루 5회·04시 KST), Student.rest/restsLeft(오늘 횟수 → 가득이면 기력 보호 → 기력 순서, 거절되면 그대로), greenhouse 패키지(RestBalance·RestService·GreenhouseController: GET/POST /students/me/rest — student ↔ battle 순환 없이 진행 중 전투 확인), 30초는 화면 연출만(사용자 결정). 테스트 8건 추가(총 342): 회복·기력·남은 횟수, 하루 5회·다음 날, 가득이면 거절, 기력 부족 그대로, 전투 중 409, 전투 시작 시 학생 version 증가. 리뷰 반영: 휴식(또는 전투 밖 물약)의 "전투 없음" 확인 직후 전투가 시작되면 회복이 덮어써짐 → 전투 생성 때 학생 행 OPTIMISTIC_FORCE_INCREMENT로 겹치면 409. 다음: M7-3b

- 2026-11-24 — [M7-2] 장비·소모품: Flyway V10(student.staff_item_code FK item), Student.equipStaff·stats(rule, staffMag)(학생 정보·전투 능력치에 지팡이 마력), inventory 패키지 EquipmentService·EquipmentController(PUT /students/me/equipment {itemCode|null}: 지팡이·보유·레벨·학년 확인, 장착해도 가방에 남음 / POST /inventory/{code}/use: 학생에게 물약, 원자적 차감, 가득이면 ITEM_NO_EFFECT, 전투 중이면 409), 전투 ITEM 명령(서버 아이템 데이터로 회복량, 같은 트랜잭션 1개 차감, 엔진이 효과 없으면 ITEM_NO_EFFECT로 거절 → 차감 롤백). 테스트 9건 추가(총 334): 장착·해제·마력 반영, 레벨·학년·종류 거절, 전투 밖 물약(효과 없음·회복·없음·종류), 전투 중 물약(회복·차감·턴), 쓸 수 없는/없는 아이템은 턴 그대로, 전투 중 전투 밖 사용 409·가득 찬 대상 차감 롤백, 엔진 효과 없음 거절. 차감 줄 제거 뮤테이션으로 3건 실패 확인. 리뷰 반영: 전투 진행 중 전투 밖 물약이 전투 종료 때 덮어써져 사라짐 → 409, 전투에서 가득 찬 대상에게 물약 소모 → 거절, toAction ITEM 500 → 400, 없는 코드 장착은 ITEM_NOT_EQUIPPABLE, import. 클라이언트(전투 아이템 메뉴·가방 화면)는 M7-3과 함께. 다음: M7-3

- 2026-11-24 — [M7-1] 아이템·상점·인벤토리: Flyway V9(item 6종·shop 3곳·shop_item 시드, effect_json 대신 효과 컬럼·CHECK, inventory·mission_reward_item·monster_drop에 item FK), item 패키지(Item·ItemType·ItemRepository — shop·inventory가 함께 쓰도록 분리해 순환 의존 방지), shop 패키지(GET /shops/{code}/items, POST /shops/{code}/purchase {itemCode, quantity 1~99}), GET /inventory(이름·종류 포함). 구매 = 별가루 조건부 UPDATE(stardust >= cost, version +1) → 인벤토리 upsert(INSERT … ON DUPLICATE KEY UPDATE, 상한은 DB CHECK가 판정) 한 트랜잭션. 드랍·보상 addAll도 upsert로(동시 첫 획득 PK 충돌 제거). 테스트 14건 추가(총 326): 시드 ↔ 문서 대조, 목록·구매·인벤토리, 잔액 부족 롤백, 진열 안 된 물건·수량·가득 찬 가방, 동시 구매 2건(잔액 초과 → 한 번만 성공·20 남음 / 같은 새 물건 → 둘 다 반영 / 상한 초과 → 한쪽 INVENTORY_FULL·돈 그대로). 조건부 차감 조건 제거 뮤테이션으로 2건 실패 확인. 겪은 문제: H2가 VALUES 안 LEAST(?, ?) 타입 추론 실패 → 처음 값은 Java에서 계산. 리뷰 반영: 동시 구매로 상한 넘으면 돈만 빠지던 문제 → 구매는 자르지 않는 upsert + CHECK 위반을 INVENTORY_FULL로, 상한을 파라미터로, 상점·인벤토리 목록 N+1 제거. 다음: M7-2

- 2026-11-24 — [M6-3] 돌봄소 화면: 본관 조교 피핀(NPC, 서버 Npc에도 추가) 대화 → 돌봄소 안내 → NurseryScene(코드로 그린 마당·둥지, 오리지널 펫 도트 gfx/petTexture: 알·피코·모찌 아기/성체), HTML 패널(펫 카드·부화 카운트다운·먹이·쓰다듬기·훈련 3종·동행 토글·알 받기), fx/nursery.ts(부화 egg-hatch, 성장 halo+respawn-beam, 훈련 실패 confused, 먹이 heal), 순수 모듈 pet/view.ts, api pets·http.put. 전투 화면: 펫 그림·이름, 스킬 이름(불꽃 할퀴기·서리 깃털), 비용 표시 spellCost(펫은 쿨타임), 결과에 펫 레벨업. 서버: PetResponse.secondsToHatch(서버 시계 기준), Npc.PIPPIN. Vitest 10건 추가(총 172), 서버 테스트 보강(312). 실서버 확인: 피핀 → 돌봄소 → 알 받기 → 카운트다운 → 부화 이펙트 → 훈련 3회·쓰다듬기·동행 → 들판 전투에 피코 동행, 펫 차례 불꽃 할퀴기, 쿨타임 1 동안 꺼짐, 승리 후 "피코 레벨 업", 콘솔 오류 없음 (확인용으로만 BALANCE_PET_HATCHDELAY 환경 변수로 부화 대기 단축). 리뷰 반영: 피핀 대화가 서버에서 404(서버 NPC 목록 누락), 1초마다 패널 전체를 다시 그려 클릭 유실 → 부화 버튼만 갱신, 기기 시계 차이 → 서버가 준 남은 초를 받은 순간부터 셈, 에러는 에러 스타일. 남은 한계: 전투 응답에 펫 단계가 없어 전투에서는 성체도 아기 그림(상태 저장 형식 변경 필요, 후속). /security-scan(마일스톤 끝): B(78), 시크릿 100, 지적은 에이전트 설정 항목(이전과 동일). **M6 완료.** 다음: M7-1

- 2026-11-24 — [M6-2] 펫 전투 동행: PUT /pets/party(보낸 목록으로 교체, 최대 2·중복 없음·부화한 내 펫만), battle/service/PetCompanions(파티 펫 → 아군 유닛: §6.2 변환, 종별 스킬 불꽃 할퀴기 15·서리 깃털 14·쿨타임 2·성체 ×1.5, 배고픔 20 미만은 그 전투만 빠짐 / 끝난 전투 → 펫 HP 저장·쓰러지면 1, 이기면 살아 있던 펫에 학생과 같은 경험치(보상 뒤 학생 레벨 상한)·애정 +1·성체 확인), 들판·시험 모두 동행(사용자 결정), 전투 응답 petLevelsGained, balance.pet에 max-party·skills·skill-cooldown·adult-skill-pct·battle-win-affection. 테스트 8건 추가(총 312): 편성 규칙 4종 거절, 동행 유닛·스킬, 배고픈 펫 제외, 시험 동행, 승리 → 펫 Lv2·애정·HP·petLevelsGained·실전 훈련 집계, 도메인(쓰러짐 → HP 1·보상 없음, 성체 스킬 위력, 먹이로 HP 회복). 파티 동행 제거 뮤테이션으로 2건 실패 확인. 리뷰 반영: 펫 HP 회복 길이 없음 → 먹이로 HP 가득(사용자 결정, 배·HP 모두 가득일 때만 PET_FULL), "펫과 함께 이김"은 살아 있는 펫만, 펫 동시 변경 409 재시도 문서화. 다음: M6-3

- 2026-11-24 — [M6-1] 펫 API: GET /pets, POST /pets(돌봄소 무료 입양, 종마다 1마리), /pets/{id}/hatch·feed·pet·train. Flyway V8(pet: UNIQUE(student_id, species)·CHECK·version, pat_count/pat_date), pet 패키지(Species 피코·모찌 + 원소 특기, Pet 엔티티 규칙: 시간 기반 배고픔(1h -5, 알은 안 줄어듦, 이월), 부화 10분, 먹이 +30/+2, 쓰다듬기 하루 10회(04:00 KST), 훈련 +2~5·특기 +1·실패 10%/5%(RandomProvider), 성체 자동, 경험치는 학생 레벨 상한, 전투 능력치 변환), balance.pet yml(PetBalance → PetRule 검증), InventoryService.remove(조건부 UPDATE로 원자적 차감). 부화 → PetHatched → M_PET. 테스트 33건 추가(총 304): 도메인 15(경계값·04시 경계·확률·성장·변환), API 7(입양 규칙, 부화 시각·미션 연결, 먹이 없음 → 펫까지 롤백, 배부름 거절, 쓰다듬기 한도, 훈련 기력·배고픔 거절 시 기력 그대로, 남의 펫 404·401). PetHatched 발행 제거 뮤테이션으로 실패 확인. 시계를 크게 돌리면 JWT도 만료(같은 Clock) → 테스트에서 다시 로그인. 리뷰 반영: 먹이 이중 사용(읽고-쓰기 → 조건부 UPDATE), max-pets가 종 수보다 작으면 시작 실패, 배부를 때 먹이 거절(PET_FULL), import 정리. 다음: M6-2

- 2026-11-24 — [M5-5] 미션 UI & 연습장: api(missions·npcs·exams, 미션 타입), data/missions.ts(7개 제목·목표·오리지널 대사), mission/offer.ts(대화 뒤 제안 우선순위 보고 → 수락 → 시험 → 진행, 대화형 미션 판정, 보상 문구, 시험 거절 안내), ui/missionTalk.ts(대화 기록 → 미션 패널: 수락·보고 결과(레벨업·진급)·진급 시험 시작·진행 상황, 보고 후 다음 미션 이어서), WorldScene 모든 NPC 대화 끝에 연결(미션 없으면 수호관은 강의실 안내), HUD "미션" 목록(잠긴 것 ???), 연습장은 magic.spells()의 배운 마법만(안 배운 것 흐리게·무시). Vitest 9건 추가(총 150). 실서버 확인: 새 서리 학생 → 미션 목록 → 학교장 대화 → 입학 인사 수락 즉시 보고 → 학점·물약 → 첫 수업 제안·수락 → 수업 1회 → 보고 → Lv2·HUD 갱신 → 들판 정찰 제안, 연습장 FROST_1만 시전·FIRE_1 무시·재입장 정상, 시험 패널 Lv1 거절 안내, 도르칸은 강의실 안내, 콘솔 오류는 의도한 400뿐. 발견·수정: 보고 → 결과 때 이전 패널이 남던 버그, 연습장 안내 한글을 캔버스에 그려 뭉개짐(→ HTML 오버레이, 제목도 영어로). 리뷰 반영: 연습장 재입장 시 버튼 배열, 보고·결과 패널 닫기 버튼(실패 시 갇힘), HUD 동시 조회 중 갱신 누락(끝난 뒤 다시 읽기), 대화 뒤 응답 대기 "…" + 8초 타임아웃, 대화형 미션 재시도 시 수락 건너뜀, 시험 시작 시 학생 없음 처리, NPC 대화 시작 시 미션 목록 닫기. /security-scan(마일스톤 끝): B(78), 시크릿 100, 지적은 모두 에이전트 설정 프롬프트 방어 항목(이전과 동일, 조치 안 함). **M5 완료.** 다음: M6-1

- 2026-11-24 — [M5-4] 진급 시험: POST /exams(본문 없음, 201 새 시험 / 200 진행 중 시험). exam 패키지(ExamEligibility 순수 규칙 YEAR·LEVEL·MISSION·PASSED → 400 EXAM_NOT_AVAILABLE, ExamService가 조건 확인 → BattleService.startExam을 한 트랜잭션으로). 출신 마을 들판의 시험 몬스터(CINDER_GOLEM·GLACIER_BEAR) 단독·도망 불가, kind=EXAM. 이기면 ExamPassed 발행 → M_EXAM 보고 가능 → 보고 때 2학년·학점 5·상한 해제(쌓인 경험치 즉시 레벨업). BattleService 시작 로직을 open()으로 공통화, MonsterRepository.findByFieldAndExamTrue, MissionService.status. 테스트 14건 추가(총 283): 조건별 거절, 불·서리 시험 몬스터, 이어하기 200, 도망 400, 들판 전투 중 409, 승리 → PASSED → 보고 → 2학년 Lv11 → YEAR, 패배 후 재도전, 시험 처치는 들판 정찰 미집계, 진행 중 시험은 조건 무관하게 이어감. ExamPassed 발행을 지우는 뮤테이션으로 실패 확인. 리뷰 반영: 시험 처치는 field=null로 발행(이벤트 계약 일치), 진행 중 시험을 조건 확인보다 먼저, 동시 시작 409 문서화, 낡은 주석. 남은 것: 시험 진입 화면은 M5-5(학교장 대화). 다음: M5-5

- 2026-11-24 — [M5-3] 미션 API: GET /missions(체인 상태 잠김·수락 가능·진행·보고 가능·완료 + 진행도·보상), POST /missions/{code}/accept·report, POST /npcs/{code}/talk(204). Flyway V7(mission 시드 7 + mission_reward_item + student_mission, version·CHECK), 도메인 이벤트 sealed GameEvent(NpcTalked·LessonFinished·SpellLearned·MonsterDefeated·BattleWon·PetHatched·ExamPassed) — 전투(이긴 전투)·수업·대화가 발행, MissionService.on이 같은 트랜잭션(@EventListener + MANDATORY)에서 진행도 집계. 보고 = 완료 행 먼저 flush(@Version) → 별가루·학점·아이템·진급·경험치(레벨업) 한 트랜잭션. Student.gainCredits, Field.homeOf, SpellBook.learnedDefinitions. 테스트 37건 추가(총 269): 체인 상태·진행도 상한·완료 규칙, 이벤트 판정(출신 들판·다른 원소 1단계·펫 동행), 시드 ↔ 문서 표 대조, API 흐름(수락 전 대화 미집계, 보상 한 번, 409/400/404, 수업 1회 → 레벨업, 이긴 전투 처치 집계·다른 들판 미집계, 수업으로 다른 원소 습득, 먼저 배운 경우 즉시 보고 가능, 진급 보고 2학년), 트랜잭션 밖 리스너 거부. 리스너 조건을 지우는 뮤테이션으로 3건 실패 확인. 기존 LessonControllerTest 60초 경계가 간헐 실패하던 원인(테스트 시계 나노초가 TIMESTAMP(6) 저장 때 반올림) → MutableClock을 마이크로초로 자름. 리뷰 반영: 들판 없는 전투 처치 NPE, 수락 시 미리 채우기를 target까지 확인, 학점 상한 상수 하나로. 남은 것: PetHatched(M6)·ExamPassed(M5-4) 발행 전까지 체인은 M_PET에서 멈춤, 동시 대화 요청은 409 가능(클라이언트가 무시). 다음: M5-4

- 2026-11-23 — [M5-2] 룬 따라 그리기 + 강의실: lesson/rune.ts(리샘플·채점) + data/runes.ts(6종, 단계가 높을수록 김), LessonScene(마을 원소 마법 목록·조건·진행도, 칠판에 흐린 룬 + 한 획 그리기, 남은 시간·3초 뒤 제출, 결과 등급·진행도·습득 이펙트), 수호관(도르칸·세이라) 대화 끝 "수업 듣기" 선택, magic API 클라이언트, 409 진행 중 수업 이어하기. Vitest 12건 추가(총 141). 실서버 확인: 서리 학생이 도르칸 강의실에서 실제 마우스로 불씨 튕기기를 그려 S(98%) 3/4 → 비껴 그려 B(61%) 4/4 습득, 목록 "익힘"·학점·기력 반영, 돌아가기, 이어하기(이중 차감 없음), 콘솔 오류 없음. 리뷰 반영: 캔버스 밖에서 손 떼면 그리기 멈춤 버그, 기기 시계 차이로 수업이 바로 끝나는 문제, 너무 빠름 안내, 이어하기 안내·색, 대기 중에도 돌아가기, 학년 조건 표시, 패널 재사용(재시작 시 새로), 수업 듣기 연타. 정확도 클라이언트 계산은 CLAUDE.md에 알려진 예외로 명시, 서버 채점은 로드맵 M5-2b. 다음: M5-3
- 2026-11-23 — [M5-1] 강의실 수업 API: GET /magic/spells(조건·진행도·비용), POST /lessons(학점·기력 차감, 진행 중 1개), POST /lessons/{id}/result(서버가 잰 시간 + 정확도 → 등급 S/A/B/C, 주 원소 +1, 필요량 도달 시 습득). Flyway V6(spell_progress·lesson_session, version·CHECK), magic 패키지(LessonRule·SpellEligibility·SpellProgress·LessonSession·SpellBook·MagicService), balance.lesson yml, Student.spendEnergy/spendCredits, 전투 마법을 SpellBook으로. 테스트 45건 추가(총 232): 등급 경계값, 주 원소 보너스, 3초 미만·60초 초과·중복 제출 거부, 정확히 60초 경계, 진행도 도달 시 습득 → 전투에서 사용, 남의 수업 404, 학점 부족. 통합 테스트는 MutableClock(테스트 전용 시계)로 시간을 앞으로. 중복 제출 검사를 일부러 빼 테스트 실패 확인. 리뷰 반영: 409에 진행 중 수업 정보, 60초 경계 일치, spell_progress @Version, 실제 증가량 반환, 비용 1 이상, 중복 쿼리 제거, 정확도 위험 문서화. 다음: M5-2
- 2026-11-23 — [M4-6] 전투 화면: battle/view.ts(이벤트 rewind·apply, 행동 메뉴, 명령 본문, 끝난 뒤 목적지) + fx/battle.ts(마법 6종·피격·쓰러짐·승리·레벨업·도망 이펙트), BattleScene 정식판(학생·몬스터·HP/게이지 바·피해 숫자·차례 표시, HTML 행동 메뉴·대상 선택, 409 시 상태 재동기화, 결과 패널), battles.command, 서버 BattleResponse에 field·fleeable. Vitest 42건 추가(총 130), 서버 187건. 실서버 확인: 얼음안개 물가에서 고드름 박쥐에 이김(경험치 +9·별가루 +5 저장, 들판 복귀), 눈뭉치 토끼 3마리에 짐(HP 1 저장), 재바람 들판에서 불씨 튕기기 후 도망(54%) 성공, 콘솔 오류 없음. 시연 GIF docs/media/m4-battle.gif(640×360, HTML 패널 합성). 리뷰 반영: 결과 응답 유실 시 안내 후 HP로 패배 여부 판단해 이동, 도망 후 캐릭터·바 숨김, 도망 불가 전투에서 도망 버튼 숨김, 이어진 전투는 서버 들판 기준, 연출 중 게이지 숨김, 늦은 응답 세대 번호로 무시, 결과 화면에서 하단 패널 숨김. /security-scan(마일스톤 끝): B(78), 시크릿 100, 지적은 모두 에이전트 설정 프롬프트 방어 항목(이전과 동일, 조치 안 함). 남은 것: 레벨업 연출은 코드만(실전투로 Lv2 도달은 미확인), 펫 그림은 M6. **M4 완료.** 다음: M5-1
- 2026-11-23 — [M4-5] 들판 맵 & 심볼 조우: 재바람 들판·얼음안개 물가(28×12, 심볼 자리 8곳씩), 마을 동쪽 표지판 길 ↔ 들판 서쪽, 표지판 타일 4종, 심볼 배회(집 반경 2칸, 막힌 칸 회피)·닿음 판정·30초 재등장(world/symbols.ts) + 원소색 심볼 그림, 닿으면 battles.start(들판) → iris → 임시 BattleScene(서버가 정한 적 이름, 들판으로) → 닿은 자리 복귀(1.5초 무시). Vitest 19건 추가(총 88). 실서버 확인: 서리호수→얼음안개 물가 걸어서 이동, 접촉 → 전투 id 1(눈뭉치 토끼), 복귀 위치·숨김, 다음 접촉은 진행 중 전투 이어짐(200), 재바람 들판 61fps, 콘솔 오류 없음. 리뷰 반영: 늦은 응답 세대 번호로 무시, 실패 시 심볼 숨기지 않음, tileset 주석 위치. 남은 한계: M4-6 전까지 전투를 끝낼 수 없어 이후 접촉은 같은 전투(서버는 들판 무관하게 진행 중 전투를 반환). 다음: M4-6
- 2026-11-23 — [M4-4] 전투 세션 API: POST /battles(조우 서버 결정, 진행 중이면 그것 200), GET /battles/current, POST /battles/{id}/commands. Flyway V5(battle: state_json·rng_state·turn·version·ongoing_student_id UNIQUE + CHECK, inventory 최소판), BattleSnapshot 저장/복원(BattleStateCodec, Jackson 3), balance.battle yml 바인딩(BattleBalance → BattleEngine 빈), ThreadLocalRandomProvider(시드), 보상 반영(HP·MP·별가루·드랍·경험치/레벨업, 패배 HP 1) 한 트랜잭션, InventoryService(MANDATORY 전파). 테스트 18건 추가(총 187): 남의 전투 404, 차례 아님 400, turn 불일치 409(중복 1회만), 끝난 전투 409, 이어하기, 끝까지 싸워 결과 반영(5회 반복 안정), 보상 실패 시 전부 롤백(@MockitoBean), JSON 저장·복원 = 같은 결과. 리뷰 반영: 전투 행 먼저 flush(동시 명령 500→409), 숫자 아닌 id 400, 저장 HP/MP 상한 보정, 동시 시작 409 문서화. 다음: M4-5
- 2026-11-23 — [M4-3] 몬스터·조우 데이터: Flyway V4(spell 6·monster 8·encounter 6·monster_drop 4, CHECK·FK·복합 FK), 엔티티 SpellDefinition·Monster(드랍 @ElementCollection)·Encounter(@IdClass) + 리포지토리, Field enum, EncounterTable(가중치 구간 → 마릿수), Monster.toBattleUnit·SpellDefinition.toSpell. 테스트 31건 추가(총 169): 시드가 docs/03 표와 일치, 가중치 경계, 조우 → 전투 유닛, DB 제약. 리뷰 반영: 조우표 복합 FK(다른 들판·시험 몬스터 차단), 기준 데이터 @Immutable·드랍 읽기 전용, 제약 테스트 @Transactional 롤백, 시드 예외 CLAUDE.md 명시. docs/03 조우표·몬스터 마법, docs/04 ERD 갱신. 다음: M4-4
- 2026-11-23 — [M4-2] 전투 엔진(순수 도메인): RandomProvider·SeededRandom(SplitMix64), BattleRule(docs/03 수치·상성표·도망 확률), BattleUnit/BattleState(편성 검증, id=편성 순서), BattleAction 5종·BattleEvent(sealed), BattleEngine(CTB 게이지 한 번에 계산, 게이지→spd→아군→편성 순, 피해 공식·주 원소 +20%·대기 -50%·최소 1, 펫 스킬 쿨타임, 몬스터 AI 33% 마법, 승패·보상·드랍), 전투 ErrorCode 7종. 테스트 69건 추가(총 138): 행동 순서, 상성, 대기, 도망 경계, 같은 시드 = 같은 결과, 명령마다 난수 상태 저장·복원 = 같은 결과. 규칙을 일부러 틀려 테스트 4건 실패 확인. 리뷰 반영: 도망 확률 정수 계산, 편성 실패 시 id 남지 않게. 남은 것: 전투 수치 yml 바인딩·state_json 스냅샷은 M4-4. 다음: M4-3
- 2026-11-20 — [M4-1] 학생 성장 도메인: StatBlock·GrowthRule(경험치 곡선 floor(20×L^1.5), 레벨·주 원소 능력치), Student.gainExp(다중 레벨업·이월·레벨업 회복·학년 상한)·promote·changeHpMp, Flyway V3(level·exp·school_year·credits·hp·mp + CHECK), game-balance.yml balance.growth, /students/me에 성장 정보, HUD에 Lv·HP. 리뷰 반영: 저장 경험치 상한(오버플로 방지), 성장 설정 시작 시 검증(DB 상한 연동)·규칙 1회 생성, Student.create가 항상 성장 값까지 채움, 상한에서 expToNext=null. 서버 테스트 69건 통과. 다음: M4-2
- 2026-11-20 — [M3-3] NPC 대화: 학교장 엘로윈 마르(본관)·도르칸(잿불 언덕)·세이라(서리호수) 배치(맵 마커, 지나갈 수 없는 칸), 근처 말풍선, Space·Enter·E로 대화창(HTML 오버레이) 넘기기, 대화 중 이동 잠금. Vitest 13건 추가(총 69). 실행: 학교장 4줄 대화 후 닫힘, 잿불 언덕 도르칸 대화 확인. M3 완료. 다음: M4-1
- 2026-11-20 — [재설계] 원작이 턴제 RPG임을 확인하고 기획서·세계관·시스템설계·기술설계·로드맵·이펙트매핑을 전투·레벨·진급·반복 수업·펫 동행 중심으로 개정 (사용자 승인). 다음: M3-3
- 2026-11-20 — [M3-2] 이동문 & 씬 전환: HubScene → WorldScene(맵 id), 잿불 언덕·서리호수 맵과 타일 16종, TransitionScene(iris, 플레이어 위치로 닫힘), 마을 분위기(횃불·화로·오로라·눈보라), 장소 이름 표시. Vitest 19건 추가(총 56). 실행: 본관→잿불 언덕→본관(불의 문 앞 도착)→서리호수 왕복, 60fps, 콘솔 오류 없음. 실행 중 발견·수정: scene.events 리스너가 씬 재시작 후 남아 파괴된 레이어를 갱신하던 버그. 다음: M3-3
- 2026-11-20 — [M3-1] 타일맵 & 이동: 본관 30×17 맵(원소 문양·이동문 4개·단상·게시판), 코드로 그린 타일셋, Arcade 물리 이동(방향키·WASD, 대각선 정규화)·충돌·카메라 추적, 상단 HUD. Vitest 11건 추가(총 37). 실행 확인: 단상·벽 충돌, 카메라 추적, 60fps, 콘솔 오류 없음. 리뷰 반영: 걷기 흔들림이 충돌 박스를 움직이지 않게 오프셋 보정, 첫 학생 조회 실패 시 3초마다 재시도. 다음: M3-2
- 2026-11-20 — [M2-3] 클라이언트 로그인·아바타 생성: src/api(토큰 저장·401 시 리프레시 1회 후 재시도·ApiError) + Vitest 13건, Title→Login→Avatar→Hub(임시) 씬, HTML 오버레이 UI. 실서버로 로그인 실패/가입 검증 메시지, 아바타 생성, 새로고침 후 로그인 유지, 망가진 토큰 → 타이틀 안내, 로그아웃 확인. 리뷰 반영: 탭 간 토큰 공유(매번 저장소 재조회, 다른 탭이 회전했으면 리프레시 생략), 일시 장애로는 로그아웃 안 함, 로그아웃 후 늦은 리프레시 무시, Enter 중복 제출 방지, 떠난 씬의 늦은 응답 무시, 기력 카운트다운 0이면 재조회. M2 완료. 다음: M3-1
- 2026-11-20 — [M2-2] 학생 생성/조회: POST /students, GET /students/me, Flyway V2(student, CHECK 제약), game-balance.yml, @CurrentAccountId. 기력 회복 도메인 테스트(고정 Clock) 포함 서버 테스트 56건 통과. 리뷰 반영: 유니크 제약만 409로 매핑(FK·CHECK 위반은 500, 가입도 동일), game-balance 값 시작 시 검증(DB CHECK 상한과 연동), 회복 간격 1ms 미만 거부, 시계 역행 시 nextEnergyAt 상한, 이름 NFC 정규화. 다음: M2-3
- 2026-11-20 — [M2-1] 계정/인증: signup·login·refresh API, Flyway V1(account, refresh_token), 공통 에러 응답(BusinessException·ErrorCode·GlobalExceptionHandler), Clock 빈. 테스트 28건 통과(서비스 15, API 9, 기타 4). 실제 서버로 201/409/401/토큰 인증 확인. 코드 리뷰 지적 4건 반영(만료 Bearer로도 재발급, 한글 비번 72바이트 검사, /error 공개+예외 기본 처리, 동시 재발급 유예). 다음: M2-2
- 2026-11-20 — [M1-3] 연습장 씬: PracticeScene(허수아비 + 마법 6종 버튼, 키 1~6), FxLayer에 act 재생·타격 정지 동기화·카메라 흔들림 추가. 6종 모두 재생 확인, 화염구·서리 폭발 재생 중 60fps(최악 17ms), 콘솔 오류 없음. 시연 GIF docs/media/m1-practice-room.gif(640×360, 10fps). M1 완료. 다음: M2-1
- 2026-11-20 — [M1-2] 이펙트 프리셋: src/fx/presets.ts에 마법 6종(id·모듈·기준점·오프셋·act·루프 재생 시간), presets.test.ts 13건 통과(일부러 틀린 id로 실패 확인). 06-이펙트매핑.md의 id 37개 실제 파일 대조 — healing-ring → heal-aoe, spawn 폴더명 수정. effects.ts는 presets.ts로 대체. 다음: M1-3
- 2026-11-20 — [M1-1] FxLayer 구현(스파이크 성공): pixelfx 프레임 → ImageData → Phaser CanvasTexture(back/front). 클릭 위치에 ice/frost-nova 재생, 3.4초 후 자동 제거 확인. 측정: 대기 60.7fps, 5개 동시 60.1fps(최악 프레임 17ms), 콘솔 오류 없음. pixelfx 타입은 src/fx/pixelfx.d.ts에 직접 선언. 다음: M1-2
- 2026-11-20 — [M0-4] 공통 설정: .env.example, Spotless(서버, 기존 코드 2칸 들여쓰기로 정렬), ESLint+Prettier(클라이언트), 실행·검사 방법 정리. spotlessCheck test / lint·format:check·build 모두 통과. M0 완료. 다음: M1-1
- 2026-11-20 — [M0-3] 클라이언트 프로젝트 생성: Vite + TS(strict) + Phaser 4.2.1 + pixelfx. 빈 BootScene(격자) 320×180, 1100×700 창에서 3배·800×500에서 2배 확대 확인, 콘솔 오류 없음. 다음: M0-4
- 2026-11-20 — [M0-2] 서버 프로젝트 생성: Spring Boot 4.1.2 + Java 21(toolchain), H2(MySQL 모드)·Flyway·JPA(ddl-auto=validate)·Security(무상태)·Actuator·springdoc. SecurityConfigTest 3건 통과, bootRun 후 /actuator/health 200 확인. 다음: M0-3
- 2026-11-20 — [M0-1] 플러그인 설치 확인: pixelfx 0.3.1, ECC 2.2.3 모두 활성(프로젝트 범위, `.claude/settings.json`의 enabledPlugins로 공유). 다음: M0-2 서버 프로젝트 생성
- 2026-11-20 — 기획서·설계 문서·CLAUDE.md 작성 (claude.ai에서)
