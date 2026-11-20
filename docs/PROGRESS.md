# 진행 기록

> Claude Code는 작업을 마칠 때마다 맨 위 "현재 상태"를 고치고, "작업 로그" 맨 위에 한 줄 이상 추가한다.

## 현재 상태

- **현재 마일스톤**: M0 환경 준비
- **다음 작업**: M0-4 공통 설정
- **막힌 것**: 없음

## 실행 방법

(M0에서 채운다)

```
# 서버
cd server && ./gradlew bootRun

# 클라이언트
cd client && npm install && npm run dev
```

## 버전 기록

| 항목 | 버전 | 확인일 |
|---|---|---|
| pixelfx | 0.3.1 (project scope, commit 5294518) | 2026-11-20 |
| ECC | 2.2.3 (project scope, commit 4adeee6) | 2026-11-20 |
| Java | 21 (Gradle toolchain 자동 설치, 로컬 JDK는 24) | 2026-11-20 |
| Spring Boot | 4.1.2 (Gradle 9.9.1, springdoc 3.2.0) | 2026-11-20 |
| Phaser | 4.2.1 (Vite 8.3.8, TypeScript 7.0.2, pixelfx는 커밋 5294518 고정) | 2026-11-20 |

## 주요 결정 (ADR 요약)

| 날짜 | 결정 | 이유 |
|---|---|---|
| 2026-11-20 | 모노레포(client/server/docs) | 문서·코드를 한곳에서 관리, Claude Code가 전체 맥락을 읽기 쉬움 |
| 2026-11-20 | 시간 의존 값은 접속 시 계산 | 스케줄러 없이 단순, 테스트 쉬움 |
| 2026-11-20 | Java 21은 Gradle toolchain(foojay)으로 자동 설치 | 개발 PC JDK 버전과 무관하게 같은 JDK로 빌드 |
| 2026-11-20 | 보안 기본값: health·Swagger만 공개, 나머지 401 | JWT(M2-1) 전에도 API가 실수로 열리지 않게 |
| 2026-11-20 | 화면 확대는 Scale.NONE + 정수 zoom(창 크기에 맞춰 재계산) | Scale.FIT은 소수 배율이 나와 픽셀이 뭉개짐 |

## 작업 로그

- 2026-11-20 — [M0-3] 클라이언트 프로젝트 생성: Vite + TS(strict) + Phaser 4.2.1 + pixelfx. 빈 BootScene(격자) 320×180, 1100×700 창에서 3배·800×500에서 2배 확대 확인, 콘솔 오류 없음. 다음: M0-4
- 2026-11-20 — [M0-2] 서버 프로젝트 생성: Spring Boot 4.1.2 + Java 21(toolchain), H2(MySQL 모드)·Flyway·JPA(ddl-auto=validate)·Security(무상태)·Actuator·springdoc. SecurityConfigTest 3건 통과, bootRun 후 /actuator/health 200 확인. 다음: M0-3
- 2026-11-20 — [M0-1] 플러그인 설치 확인: pixelfx 0.3.1, ECC 2.2.3 모두 활성(프로젝트 범위, `.claude/settings.json`의 enabledPlugins로 공유). 다음: M0-2 서버 프로젝트 생성
- 2026-11-20 — 기획서·설계 문서·CLAUDE.md 작성 (claude.ai에서)
