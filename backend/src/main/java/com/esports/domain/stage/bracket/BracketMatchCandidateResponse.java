package com.esports.domain.stage.bracket;

import com.esports.domain.match.MatchStatus;

import java.time.OffsetDateTime;

// 수동 연결 후보 경기 (같은 tournament) — linkedNodeId 가 있으면 이미 그 노드에 연결됨
public record BracketMatchCandidateResponse(
        Long id,
        OffsetDateTime scheduledAt,
        String teamAName,
        String teamBName,
        MatchStatus status,
        Long linkedNodeId
) {}
