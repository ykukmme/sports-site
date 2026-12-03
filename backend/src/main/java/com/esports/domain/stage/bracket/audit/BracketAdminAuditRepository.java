package com.esports.domain.stage.bracket.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// 대진표 어드민 감사 이력 리포지토리. append-only — 저장·조회만 사용 (삭제 호출 금지)
public interface BracketAdminAuditRepository extends JpaRepository<BracketAdminAudit, Long> {

    // 단계 이력 시간순 조회 (테스트·운영 확인용)
    List<BracketAdminAudit> findByStageIdOrderByIdAsc(Long stageId);
}
