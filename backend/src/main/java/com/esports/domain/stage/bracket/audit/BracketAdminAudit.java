package com.esports.domain.stage.bracket.audit;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

// 대진표 어드민 변경 이력 (설계 §14.5.1). append-only — 저장 후 수정·삭제하지 않는다 (setter 없음)
// stage_id·node_id 는 FK 미설정: 초기화로 노드가 삭제돼도 이력 보존
@Entity
@Table(name = "bracket_admin_audits")
public class BracketAdminAudit {

    public static final int MAX_NOTE_LENGTH = 500;
    public static final int MAX_ADMIN_ID_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stage_id", nullable = false, updatable = false)
    private Long stageId;

    @Column(name = "node_id", updatable = false)
    private Long nodeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private BracketAdminAction action;

    @Column(name = "before_value", columnDefinition = "TEXT", updatable = false)
    private String beforeValue;

    @Column(name = "after_value", columnDefinition = "TEXT", updatable = false)
    private String afterValue;

    @Column(length = MAX_NOTE_LENGTH, updatable = false)
    private String note;

    @Column(name = "admin_id", nullable = false, length = MAX_ADMIN_ID_LENGTH, updatable = false)
    private String adminId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected BracketAdminAudit() {}

    public BracketAdminAudit(Long stageId, Long nodeId, BracketAdminAction action,
                             String beforeValue, String afterValue, String note, String adminId) {
        if (stageId == null || action == null) {
            throw new IllegalArgumentException("stageId and action are required");
        }
        if (adminId == null || adminId.isBlank() || adminId.length() > MAX_ADMIN_ID_LENGTH) {
            throw new IllegalArgumentException("adminId is blank or too long");
        }
        if (note != null && note.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("note is too long");
        }
        this.stageId = stageId;
        this.nodeId = nodeId;
        this.action = action;
        this.beforeValue = beforeValue;
        this.afterValue = afterValue;
        this.note = note;
        this.adminId = adminId;
    }

    @PrePersist
    void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

    public Long getId() { return id; }
    public Long getStageId() { return stageId; }
    public Long getNodeId() { return nodeId; }
    public BracketAdminAction getAction() { return action; }
    public String getBeforeValue() { return beforeValue; }
    public String getAfterValue() { return afterValue; }
    public String getNote() { return note; }
    public String getAdminId() { return adminId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
