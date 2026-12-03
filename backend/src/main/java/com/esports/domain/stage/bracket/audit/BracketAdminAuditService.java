package com.esports.domain.stage.bracket.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 대진표 어드민 감사 기록 — 변경과 같은 트랜잭션에서만 저장 (변경이 롤백되면 감사도 롤백)
@Service
public class BracketAdminAuditService {

    private final BracketAdminAuditRepository auditRepository;

    public BracketAdminAuditService(BracketAdminAuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long stageId, Long nodeId, BracketAdminAction action,
                       String before, String after, String note, String adminId) {
        // 관리자 ID 없는 변경은 감사 불가 — 변경 자체를 실패시킨다
        if (adminId == null || adminId.isBlank()) {
            throw new IllegalStateException("Admin id is required for bracket audit");
        }
        auditRepository.save(new BracketAdminAudit(stageId, nodeId, action, before, after, note, adminId));
    }
}
