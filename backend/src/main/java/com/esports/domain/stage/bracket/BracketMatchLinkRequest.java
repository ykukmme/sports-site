package com.esports.domain.stage.bracket;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 어드민 수동 경기 연결 — tournament id 없는 경기는 confirmNoTournament=true 일 때만 허용 (설계 §14.5.1)
public record BracketMatchLinkRequest(
        @NotNull(message = "연결할 경기를 선택해주세요.")
        @Positive(message = "경기 ID가 올바르지 않습니다.")
        Long matchId,

        boolean confirmNoTournament
) {}
