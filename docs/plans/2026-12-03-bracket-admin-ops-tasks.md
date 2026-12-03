# B5 대진표 운영 기능 (수동 경기 연결 · 감사 로그 · 시리즈 필터) — 구현 태스크

작성일: 2026-12-03
설계: `docs/plans/2026-10-15-bracket-design.md` §14.5, §14.5.1 (2026-12-03 승인)
상위 게이트: `docs/plans/2026-10-15-bracket-tasks.md` B5
구현 게이트: 위 설계 승인으로 Hard Rule #6 충족.

## 검증된 현재 코드 사실

| 항목 | 실제 |
|---|---|
| 최신 마이그레이션 | `V28__add_stage_source_matches.sql` → 신규는 V29 |
| 테스트 DB | H2 `MODE=PostgreSQL`, `ddl-auto: create-drop`, Flyway 비활성 → **V29 CHECK·부분 UNIQUE는 테스트에서 검증 안 됨**. 같은 규칙을 엔티티·서비스 레벨에도 둔다. SQL 검증은 B6(PostgreSQL) |
| 자동 경기 연결 | `BracketSyncService` 노드 upsert 루프 — `matchRepository.findByExternalIdIn` 결과가 있으면 `node.linkMatch(match)` (해제는 하지 않음) |
| 노드 ↔ 경기 | `BracketNode.match` (`match_id`, FK `ON DELETE SET NULL`), `linkMatch(Match)` |
| 초기화 | `BracketSyncService.reset(stageId)` — 간선·문구·노드 삭제 + `SyncLog("BRACKET_RESET")` |
| 어드민 보정 | `BracketAdminService` `updateLayout` / `updateSlotLabel` / `upsertEdge` / `deleteEdge` — 모두 단계 잠금 사용, 감사는 `log.info`만 (관리자 ID 없음) |
| 관리자 ID 패턴 | `AdminGameOverrideController.resolveUpdatedBy(Authentication)` → `authentication.getName()` |
| 감사 테이블 패턴 | `GameOverrideAudit` — append-only, FK 없음, `@PrePersist`로 시각 |
| 단계 목록 | `CompetitionStageService.listStages(league, page, size)` — `findByLeagueNameContainingIgnoreCase`, 시리즈 필터 없음 |
| LIKE 이스케이프 | `CompetitionStageService.publicStageSpec(leagueNames, series)` 내부 (공개 전용) |
| 같은 tournament 경기 | `MatchRepository.findByExternalTournamentIdOrderByScheduledAtAscIdAsc(Long)` |
| LoL 판정 | `gameRepository.findByName("League of Legends")` (PandaScore import 서비스들과 동일 기준) |
| 어드민 브래킷 응답 | `BracketQueryService.getAdminBracket` → `BracketResponse.Node`(match 포함), `Edge.origin`은 어드민 응답에만 |
| 프런트 어드민 | `pages/admin/stages/AdminStageListPage.tsx`, `AdminStageBracketPage.tsx`, `api/admin/adminStages.ts` (`fetchAdminStages(league, page)`) |
| 어드민 보호 | `SecurityConfig` `/api/admin/**` → `hasRole("ADMIN")` |

## 태스크

### 백엔드

- **T1 V29 마이그레이션** `backend/src/main/resources/db/migration/V29__add_bracket_match_origin_and_admin_audits.sql`
  - `bracket_nodes.match_origin VARCHAR(10) NOT NULL DEFAULT 'AUTO' CHECK (match_origin IN ('AUTO','ADMIN'))`
  - `CREATE UNIQUE INDEX uq_bracket_nodes_match_id ON bracket_nodes (match_id) WHERE match_id IS NOT NULL` (기존 `idx` 가 있으면 대체 여부 확인)
  - `bracket_admin_audits(id BIGSERIAL, stage_id BIGINT NOT NULL, node_id BIGINT, action VARCHAR(30) NOT NULL CHECK, before_value TEXT, after_value TEXT, note VARCHAR(500), admin_id VARCHAR(100) NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now())` — FK 없음, `idx_bracket_admin_audits_stage_created (stage_id, created_at)`
  - `action` 값: `MATCH_LINK`, `MATCH_UNLINK`, `SLOT_LABEL`, `EDGE_UPSERT`, `EDGE_DELETE`, `LAYOUT`, `RESET`
- **T2 감사 엔티티·서비스** `domain/stage/bracket/audit/`
  - `BracketAdminAction` enum, `BracketAdminAudit` 엔티티 (setter 없음, `@PrePersist`, `@Enumerated(STRING)`, 길이 제한을 `@Column`에 반영), `BracketAdminAuditRepository` (save·조회만 사용)
  - `BracketAdminAuditService.record(stageId, nodeId, action, before, after, note, adminId)` — `adminId` 공백이면 `IllegalStateException`, 호출자 트랜잭션 필수 (`Propagation.MANDATORY`)
- **T3 노드 연결 출처** `MatchLinkOrigin` enum (`AUTO`, `ADMIN`); `BracketNode.matchOrigin` 필드(`@Enumerated(STRING)`, 기본 AUTO) + `linkMatchByAdmin(Match)`, `unlinkByAdmin()`, `isAdminLinked()` (ADMIN 이면서 match 가 null 이면 false); 기존 `linkMatch` → `linkMatchAuto`로 이름 변경 (origin AUTO 설정)
- **T4 동기화 보존** `BracketSyncService` 노드 upsert
  - `isAdminLinked()`면 자동 연결 건너뜀 + `log.info`
  - ADMIN 인데 match null 이면 AUTO 로 되돌린 뒤 자동 연결
  - 자동 연결 대상 경기가 다른 노드에 ADMIN 연결돼 있으면 건너뜀 (UNIQUE 위반 방지) + `log.warn`
- **T5 수동 연결 서비스** `BracketAdminService.linkMatch(nodeId, BracketMatchLinkRequest, adminId)`, `unlinkMatch(nodeId, adminId)`
  - 단계 잠금 후 검증 순서: 경기 없음 404 → LoL 아님 400 → 다른 tournament 400 → tournament 없음 + 미확인 400 → 같은 단계 다른 노드의 `external_match_id`와 경기 `external_id` 일치 400 → 다른 노드 연결 409 (DB 부분 UNIQUE와 별개로 서비스에서 강제)
  - 에러 코드: `INVALID_BRACKET_MATCH_LINK`(400), `BRACKET_MATCH_ALREADY_LINKED`(409), `MATCH_NOT_FOUND`(404)
  - 감사: before/after = `matchId[origin]`, tournament 없는 경기는 note `"tournament id 없음 — 관리자 확인"`
  - `BracketNodeRepository.findByMatch_Id(Long)` 추가
  - 해제: ADMIN 연결이 아니면 400 (자동 연결은 해제 대상 아님)
- **T6 기존 보정 감사 연동** `BracketAdminService` `updateLayout` / `updateSlotLabel` / `upsertEdge` / `deleteEdge`에 `adminId` 인자 추가, 기존 before/after 문자열을 `BracketAdminAuditService.record`로 저장 (`log.info` 유지). `updateLayout`은 before 값을 변경 전에 캡처
- **T7 초기화 감사** `BracketSyncService.reset(stageId, adminId)` — 삭제 전 집계(노드 수, ADMIN 간선 수, 문구 수, ADMIN 연결 수)를 before 로 기록, `SyncLog` 유지
  - 리포지토리 집계: `BracketEdgeRepository.countByStageIdAndOrigin`, `BracketSlotRepository.countByStageId`, `BracketNodeRepository.countByStage_IdAndMatchOrigin`
- **T8 후보 목록** `BracketAdminService.linkCandidates(stageId)` → `List<BracketMatchCandidateResponse(id, scheduledAt, teamAName, teamBName, status, linkedNodeId)>` — `findByExternalTournamentIdOrderByScheduledAtAscIdAsc`, `linkedNodeId`는 연결된 노드 id (없으면 null)
- **T9 컨트롤러** `AdminBracketController`
  - `PUT /bracket-nodes/{nodeId}/match` — `@Valid BracketMatchLinkRequest(@NotNull @Positive Long matchId, boolean confirmNoTournament)`
  - `DELETE /bracket-nodes/{nodeId}/match` (204)
  - `GET /stages/{id}/link-candidates`
  - 기존 변경 엔드포인트(`reset`, `updateLayout`, `updateSlot`, `upsertEdge`, `deleteEdge`) 전부 `Authentication` 받아 `resolveAdminId` 로 전달
- **T10 어드민 응답** `BracketResponse.Node`에 `MatchLinkOrigin matchOrigin` 추가 — 어드민 응답만 채우고 공개 응답은 null (`Edge.origin`과 동일 방식)
- **T11 시리즈 필터** `CompetitionStageService.listStages(league, series, page, size)`
  - `adminStageSpec(league, series)` Specification — 리그 부분 일치(기존 동작 유지) + 시리즈 부분 일치
  - LIKE 이스케이프를 `likePattern(String)` 정적 메서드로 추출해 `publicStageSpec`과 공유
  - `AdminStageController.list`에 `series` 파라미터 (`@Size(max = 200)`)
- **T12 백엔드 테스트**
  - `BracketAdminServiceTest`: 연결 허용(같은 tournament), 거절(다른 tournament / 미확인 tournament 없음 / 비 LoL / 다른 노드의 자연 연결 / 중복 409), 확인 플래그로 허용 + note, 해제(ADMIN만), 각 보정의 감사 행(adminId, before/after), 검증 실패 시 감사 행 없음
  - `BracketSyncServiceTest`: ADMIN 연결 보존, ADMIN + match null → 자동 복귀, 자동 대상이 다른 노드에 ADMIN 연결 → 건너뜀, 초기화 감사 집계값
  - `AdminBracketControllerTest`: 신규 엔드포인트 401/403, 검증 실패 400, 인증 이름이 서비스로 전달
  - `CompetitionStageServiceTest` / `AdminStageControllerTest`: 시리즈 필터, 리그+시리즈 조합, LIKE 특수문자

### 프런트엔드

- **T13 타입·API** `types/domain.ts` (`BracketNode.matchOrigin`, `BracketMatchCandidate`), `api/admin/adminStages.ts` (`fetchAdminStages(league, series, page)`, `linkBracketMatch(nodeId, matchId, confirmNoTournament)`, `unlinkBracketMatch(nodeId)`, `fetchBracketLinkCandidates(stageId)`)
- **T14 단계 목록** `pages/admin/stages/AdminStageListPage.tsx` — 시리즈 입력 (리그 입력과 같은 방식)
- **T15 경기 연결 UI** `pages/admin/stages/BracketMatchLinkPanel.tsx` (신규) + `AdminStageBracketPage.tsx` 노드 패널에 배치
  - 현재 연결 경기 + AUTO/ADMIN 배지
  - 후보 선택 (다른 노드에 연결된 경기는 비활성 + 표시)
  - "tournament 없는 경기 ID 직접 입력" + 확인 체크박스
  - 해제 버튼 (ADMIN 일 때만)
  - 서버 오류 메시지 한국어 노출, 색상은 CSS 변수만 (DESIGN.md)
- **T16 프런트 검증** 순수 로직(후보 비활성 판정 등)을 `lib/`로 분리했다면 단위 테스트, 타입 검사·빌드

## 완료 조건

- `./gradlew test`, `cd frontend && npm test`, 타입 검사·빌드 통과
- code-reviewer → security-reviewer(어드민 엔드포인트·감사) → database-reviewer(V29) Critical/High 없음
- §14.5: 단계 목록 리그·시리즈 필터, 같은 tournament 만 연결(없는 경우 확인 플래그 + 감사), 모든 브래킷 어드민 변경에 관리자 ID와 변경 전후 값 기록
- B6에 추가: PostgreSQL 에서 V29 적용·부분 UNIQUE·CHECK 확인
  - 배포 전 운영 DB 사전 확인 (중복 있으면 V29 UNIQUE 생성 실패 → Flyway 롤백): `SELECT match_id, count(*) FROM bracket_nodes WHERE match_id IS NOT NULL GROUP BY 1 HAVING count(*) > 1;`

## 리뷰 결과 (2026-12-03)

- code-reviewer SHIP IT, security-reviewer · database-reviewer Critical/High 없음
- 반영: 프런트 확인 플래그를 체크박스 상태로 전송, 어드민 league 검색어 100자 제한, 미사용 `findByLeagueNameContainingIgnoreCase` 삭제
- 미반영 (근거): `linkCandidates` tournament id null 처리 — `competition_stages.external_tournament_id` 는 NOT NULL (V26). 동시 수동 연결 UNIQUE 위반 — `GlobalExceptionHandler` 가 409 `DATA_CONFLICT` 로 변환, 트랜잭션 롤백으로 감사도 남지 않음
- 보류 LOW: 감사 테이블 DB 레벨 UPDATE/DELETE 차단(트리거·REVOKE), 감사 before/after 길이 상한, 보존 정책

## 커밋 단위 (요청 시)

1. `feat: add bracket admin audit log and match link origin` (T1–T4, T6–T7 + 테스트)
2. `feat: add manual bracket match link api` (T5, T8–T10 + 테스트)
3. `feat: add series filter to admin stage list` (T11 + 테스트)
4. `feat: add bracket match link panel and series filter ui` (T13–T16)
5. `docs: add B5 bracket admin ops design detail and tasks`
