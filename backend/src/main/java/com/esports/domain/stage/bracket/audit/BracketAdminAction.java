package com.esports.domain.stage.bracket.audit;

// 대진표 어드민 변경 종류 — V29 bracket_admin_audits.action CHECK 와 동일하게 유지
public enum BracketAdminAction {
    MATCH_LINK,
    MATCH_UNLINK,
    SLOT_LABEL,
    EDGE_UPSERT,
    EDGE_DELETE,
    LAYOUT,
    RESET
}
