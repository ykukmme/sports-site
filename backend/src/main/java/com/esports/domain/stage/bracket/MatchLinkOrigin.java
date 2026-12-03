package com.esports.domain.stage.bracket;

// 노드-경기 연결 출처 — AUTO: 동기화가 external id 로 연결, ADMIN: 어드민 수동 연결 (재동기화로 덮어쓰지 않음)
public enum MatchLinkOrigin {
    AUTO,
    ADMIN
}
