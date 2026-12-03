-- 대진표 운영 기능 (설계 §14.5.1)
-- 1) 노드-경기 연결 출처: AUTO(동기화) / ADMIN(어드민 수동 연결 — 재동기화로 덮어쓰지 않음)
ALTER TABLE bracket_nodes ADD COLUMN match_origin VARCHAR(10) NOT NULL DEFAULT 'AUTO'
    CHECK (match_origin IN ('AUTO', 'ADMIN'));

-- 2) 한 경기는 한 노드에만 연결 — V27 의 일반 부분 인덱스를 UNIQUE 로 대체
--    기존 자동 연결은 external_match_id(UNIQUE) = matches.external_id 1:1 이라 중복이 없다
DROP INDEX IF EXISTS idx_bracket_nodes_match_id;
CREATE UNIQUE INDEX uq_bracket_nodes_match_id ON bracket_nodes (match_id) WHERE match_id IS NOT NULL;

-- 3) 대진표 어드민 변경 감사 로그 — append-only (수정·삭제 없음)
--    FK 없음: 초기화로 단계 노드가 삭제돼도 이력은 보존한다
CREATE TABLE bracket_admin_audits (
    id BIGSERIAL PRIMARY KEY,
    stage_id BIGINT NOT NULL,
    -- 노드 단위 변경이 아니면(초기화 등) NULL
    node_id BIGINT,
    action VARCHAR(30) NOT NULL
        CHECK (action IN ('MATCH_LINK', 'MATCH_UNLINK', 'SLOT_LABEL', 'EDGE_UPSERT', 'EDGE_DELETE', 'LAYOUT', 'RESET')),
    before_value TEXT,
    after_value TEXT,
    note VARCHAR(500),
    -- JWT subject (어드민 username)
    admin_id VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_bracket_admin_audits_stage_created ON bracket_admin_audits (stage_id, created_at);
