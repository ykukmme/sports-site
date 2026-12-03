package com.esports.domain.stage.bracket;

import com.esports.common.exception.BusinessException;
import com.esports.domain.match.Match;
import com.esports.domain.match.MatchRepository;
import com.esports.domain.stage.CompetitionStage;
import com.esports.domain.stage.CompetitionStageService;
import com.esports.domain.stage.bracket.audit.BracketAdminAction;
import com.esports.domain.stage.bracket.audit.BracketAdminAuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

// 어드민 대진표 보정 — 노드 배치, 팀 줄 문구, 진출 간선, 수동 경기 연결 (설계 §14.3, §14.5.1)
// 모든 변경은 관리자 ID 와 변경 전후 값을 감사 로그에 남긴다
@Service
@Transactional
public class BracketAdminService {

    private static final Logger log = LoggerFactory.getLogger(BracketAdminService.class);
    private static final String INVALID_SLOT = "INVALID_BRACKET_SLOT";
    private static final String INVALID_EDGE = "INVALID_BRACKET_EDGE";
    private static final String INVALID_MATCH_LINK = "INVALID_BRACKET_MATCH_LINK";
    // 단계는 LoL 대회만 등록된다 (StageRegistrationService) — 경기 종목도 같은 기준으로 판정
    private static final String LOL_GAME_NAME = "League of Legends";
    private static final String NO_TOURNAMENT_NOTE = "tournament id 없음 — 관리자 확인";

    private final BracketNodeRepository nodeRepository;
    private final BracketSlotRepository slotRepository;
    private final BracketEdgeRepository edgeRepository;
    private final CompetitionStageService stageService;
    private final MatchRepository matchRepository;
    private final BracketAdminAuditService auditService;

    public BracketAdminService(BracketNodeRepository nodeRepository, BracketSlotRepository slotRepository,
                               BracketEdgeRepository edgeRepository, CompetitionStageService stageService,
                               MatchRepository matchRepository, BracketAdminAuditService auditService) {
        this.nodeRepository = nodeRepository;
        this.slotRepository = slotRepository;
        this.edgeRepository = edgeRepository;
        this.stageService = stageService;
        this.matchRepository = matchRepository;
        this.auditService = auditService;
    }

    public void updateLayout(Long nodeId, BracketNodeLayoutRequest request, String adminId) {
        BracketNode node = lockStageAndGetNode(nodeId);
        String before = describeLayout(node);
        try {
            if (request.reset()) {
                node.changeLayoutOverride(null, null);
            } else {
                node.changeLayoutOverride(request.columnOverride(), request.rowOverride());
            }
        } catch (IllegalArgumentException e) {
            throw new BusinessException("INVALID_BRACKET_LAYOUT", e.getMessage(), HttpStatus.BAD_REQUEST);
        }
        String after = describeLayout(node);
        auditService.record(node.getStage().getId(), nodeId, BracketAdminAction.LAYOUT, before, after, null, adminId);
        log.info("[Bracket admin] layout changed: nodeId={}, before={}, after={}", nodeId, before, after);
    }

    // 팀 줄 표시 문구 — 비우면 삭제
    public void updateSlotLabel(Long nodeId, int slotIndex, BracketSlotRequest request, String adminId) {
        if (slotIndex != 0 && slotIndex != 1) {
            throw new BusinessException(INVALID_SLOT, "슬롯 번호는 0 또는 1 이어야 합니다.", HttpStatus.BAD_REQUEST);
        }
        BracketNode node = lockStageAndGetNode(nodeId);
        String label = request.label() == null ? "" : request.label().trim();
        Optional<BracketSlot> current = slotRepository.findByNode_IdAndSlotIndex(nodeId, slotIndex);
        String before = current.map(BracketSlot::getLabel).orElse(null);

        if (label.isEmpty()) {
            current.ifPresent(slotRepository::delete);
        } else {
            try {
                if (current.isPresent()) {
                    current.get().changeLabel(label);
                } else {
                    slotRepository.save(new BracketSlot(node, slotIndex, label));
                }
            } catch (IllegalArgumentException e) {
                throw new BusinessException(INVALID_SLOT, e.getMessage(), HttpStatus.BAD_REQUEST);
            }
        }
        String after = label.isEmpty() ? null : label;
        auditService.record(node.getStage().getId(), nodeId, BracketAdminAction.SLOT_LABEL,
                slotValue(slotIndex, before), slotValue(slotIndex, after), null, adminId);
        log.info("[Bracket admin] slot label changed: nodeId={}, slot={}, before={}, after={}",
                nodeId, slotIndex, before, after);
    }

    // 진출 간선 생성·수정 — (출처, 진출 유형) 기준. 기존 AUTO 간선은 ADMIN 으로 바뀌어 재동기화에서 보존
    public void upsertEdge(BracketEdgeRequest request, String adminId) {
        BracketNode target = lockStageAndGetNode(request.targetNodeId());
        BracketNode source = getNode(request.sourceNodeId());
        if (!source.getStage().getId().equals(target.getStage().getId())) {
            throw new BusinessException(INVALID_EDGE, "같은 단계의 경기만 연결할 수 있습니다.", HttpStatus.BAD_REQUEST);
        }
        if (source.getId().equals(target.getId())) {
            throw new BusinessException(INVALID_EDGE, "자기 자신으로 진출할 수 없습니다.", HttpStatus.BAD_REQUEST);
        }

        BracketEdge current = edgeRepository.findBySourceNode_IdAndOutcome(source.getId(), request.outcome()).orElse(null);
        String before = current == null ? null : describe(current);
        validateFinalGraph(target.getStage().getId(), current, new BracketGraphValidator.Edge(
                source.getExternalMatchId(), target.getExternalMatchId(), request.outcome(), EdgeOrigin.ADMIN,
                request.targetSlotIndex(), false));

        try {
            if (current == null) {
                current = edgeRepository.save(BracketEdge.admin(target.getStage(), source, request.outcome(),
                        target, request.targetSlotIndex()));
            } else {
                current.applyAdmin(target, request.targetSlotIndex());
            }
        } catch (IllegalArgumentException e) {
            throw new BusinessException(INVALID_EDGE, e.getMessage(), HttpStatus.BAD_REQUEST);
        }
        String after = describe(current);
        auditService.record(target.getStage().getId(), target.getId(), BracketAdminAction.EDGE_UPSERT,
                before, after, null, adminId);
        log.info("[Bracket admin] edge upserted: edgeId={}, before={}, after={}", current.getId(), before, after);
    }

    // 어드민 보정 해제 — ADMIN 간선만 삭제. 다음 동기화가 AUTO 간선으로 복구한다
    public void deleteEdge(Long edgeId, String adminId) {
        Long stageId = edgeRepository.findStageIdById(edgeId).orElseThrow(() -> edgeNotFound(edgeId));
        stageService.lockStage(stageId);
        BracketEdge edge = edgeRepository.findById(edgeId).orElseThrow(() -> edgeNotFound(edgeId));
        if (edge.getOrigin() != EdgeOrigin.ADMIN) {
            throw new BusinessException(INVALID_EDGE,
                    "자동 연결은 삭제할 수 없습니다. 다른 경기로 연결을 바꾸면 어드민 보정으로 저장됩니다.", HttpStatus.BAD_REQUEST);
        }
        String before = describe(edge);
        Long targetNodeId = edge.getTargetNode().getId();
        edgeRepository.delete(edge);
        auditService.record(stageId, targetNodeId, BracketAdminAction.EDGE_DELETE, before, null, null, adminId);
        log.info("[Bracket admin] edge override removed: edgeId={}, before={}", edgeId, before);
    }

    // 수동 경기 연결 (설계 §14.5.1) — 같은 tournament 경기만. tournament id 없는 경기는 확인 플래그 필요
    public void linkMatch(Long nodeId, BracketMatchLinkRequest request, String adminId) {
        BracketNode node = lockStageAndGetNode(nodeId);
        CompetitionStage stage = node.getStage();
        Match match = matchRepository.findById(request.matchId())
                .orElseThrow(() -> new BusinessException("MATCH_NOT_FOUND",
                        "경기를 찾을 수 없습니다. id=" + request.matchId(), HttpStatus.NOT_FOUND));

        if (match.getGame() == null || !LOL_GAME_NAME.equals(match.getGame().getName())) {
            throw invalidLink("LoL 경기만 대진표에 연결할 수 있습니다.");
        }
        Long matchTournamentId = match.getExternalTournamentId();
        String note = null;
        if (matchTournamentId == null) {
            if (!request.confirmNoTournament()) {
                throw invalidLink("tournament 정보가 없는 경기입니다. 같은 대회 경기인지 확인한 뒤 확인 항목을 선택해주세요.");
            }
            note = NO_TOURNAMENT_NOTE;
        } else if (!matchTournamentId.equals(stage.getExternalTournamentId())) {
            throw invalidLink("다른 대회(tournament)의 경기는 연결할 수 없습니다.");
        }
        // 경기 external id 가 같은 단계의 다른 노드와 일치하면 그 노드의 자연 연결 — 다른 노드에 붙이지 않는다
        Long externalMatchId = parseExternalId(match.getExternalId());
        if (externalMatchId != null) {
            nodeRepository.findByStage_IdAndExternalMatchId(stage.getId(), externalMatchId)
                    .filter(natural -> !natural.getId().equals(node.getId()))
                    .ifPresent(natural -> {
                        throw invalidLink("이 경기는 대진표의 다른 경기(" + BracketGraphValidator.nodeLabel(
                                natural.getRoundLabel(), natural.getSequenceInRound()) + ")에 해당합니다.");
                    });
        }
        // 한 경기는 한 노드에만 연결 (DB 부분 UNIQUE 와 별개로 서비스에서 강제)
        nodeRepository.findByMatch_Id(match.getId())
                .filter(linked -> !linked.getId().equals(node.getId()))
                .ifPresent(linked -> {
                    throw new BusinessException("BRACKET_MATCH_ALREADY_LINKED",
                            "이미 다른 대진표 경기에 연결된 경기입니다.", HttpStatus.CONFLICT);
                });

        String before = describeLink(node);
        node.linkMatchByAdmin(match);
        String after = describeLink(node);
        auditService.record(stage.getId(), nodeId, BracketAdminAction.MATCH_LINK, before, after, note, adminId);
        log.info("[Bracket admin] match linked: nodeId={}, before={}, after={}, note={}", nodeId, before, after, note);
    }

    // 수동 연결 해제 — 다음 동기화가 자동 연결로 복구한다
    public void unlinkMatch(Long nodeId, String adminId) {
        BracketNode node = lockStageAndGetNode(nodeId);
        if (node.getMatchOrigin() != MatchLinkOrigin.ADMIN) {
            throw invalidLink("자동 연결은 해제할 수 없습니다. 다른 경기를 연결하면 어드민 연결로 저장됩니다.");
        }
        String before = describeLink(node);
        node.unlinkByAdmin();
        auditService.record(node.getStage().getId(), nodeId, BracketAdminAction.MATCH_UNLINK,
                before, describeLink(node), null, adminId);
        log.info("[Bracket admin] match unlinked: nodeId={}, before={}", nodeId, before);
    }

    // 수동 연결 후보 — 같은 tournament 경기와 현재 연결 노드
    @Transactional(readOnly = true)
    public List<BracketMatchCandidateResponse> linkCandidates(Long stageId) {
        CompetitionStage stage = stageService.getStage(stageId);
        List<Match> matches = matchRepository.findWithTeamsByExternalTournamentId(stage.getExternalTournamentId());
        if (matches.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> linkedNodeByMatchId = nodeRepository.findByMatch_IdIn(matches.stream().map(Match::getId).toList())
                .stream()
                .collect(Collectors.toMap(n -> n.getMatch().getId(), BracketNode::getId, (a, b) -> a));
        return matches.stream()
                .map(m -> new BracketMatchCandidateResponse(m.getId(), m.getScheduledAt(),
                        m.getTeamA().getName(), m.getTeamB().getName(), m.getStatus(), linkedNodeByMatchId.get(m.getId())))
                .toList();
    }

    // 단계 잠금 후 노드 조회 — 잠금 이후에 읽어야 동시 동기화·보정의 최신 상태를 본다
    // 단계 id 조회와 잠금 사이에 노드가 초기화(삭제)되면 잠금 후 조회에서 404 로 끝난다 (변경 없이 롤백)
    private BracketNode lockStageAndGetNode(Long nodeId) {
        Long stageId = nodeRepository.findStageIdById(nodeId).orElseThrow(() -> nodeNotFound(nodeId));
        stageService.lockStage(stageId);
        return getNode(nodeId);
    }

    // 이번 간선 변경을 반영한 단계 전체 그래프 검증 — 순환·중복 진출·팀 줄 충돌 (설계 §14.2)
    private void validateFinalGraph(Long stageId, BracketEdge replacing, BracketGraphValidator.Edge proposed) {
        Map<Long, String> labels = new LinkedHashMap<>();
        for (BracketNode stageNode : nodeRepository.findByStage_IdOrderByIdAsc(stageId)) {
            labels.put(stageNode.getExternalMatchId(),
                    BracketGraphValidator.nodeLabel(stageNode.getRoundLabel(), stageNode.getSequenceInRound()));
        }
        List<BracketGraphValidator.Edge> edges = new ArrayList<>();
        for (BracketEdge edge : edgeRepository.findByStageId(stageId)) {
            if (edge != replacing) {
                edges.add(BracketGraphValidator.fromEdge(edge, stageId));
            }
        }
        edges.add(proposed);
        List<String> reasons = BracketGraphValidator.validate(labels, edges);
        if (!reasons.isEmpty()) {
            throw new BusinessException(INVALID_EDGE, String.join(" ", reasons), HttpStatus.BAD_REQUEST);
        }
    }

    // PandaScore 경기 external id — 숫자가 아니거나 없으면(수동 경기) null
    private static Long parseExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(externalId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // 감사 로그용 요약 값
    private static String describe(BracketEdge edge) {
        return edge.getSourceNode().getId() + ":" + edge.getOutcome() + "->" + edge.getTargetNode().getId()
                + "[slot=" + edge.getTargetSlotIndex() + "," + edge.getOrigin() + "]";
    }

    private static String describeLayout(BracketNode node) {
        return "column=" + node.getColumnOverride() + ",row=" + node.getRowOverride();
    }

    private static String describeLink(BracketNode node) {
        return node.getMatch() == null ? null : node.getMatch().getId() + "[" + node.getMatchOrigin() + "]";
    }

    private static String slotValue(int slotIndex, String label) {
        return label == null ? null : "slot" + slotIndex + "=" + label;
    }

    private BracketNode getNode(Long id) {
        return nodeRepository.findById(id).orElseThrow(() -> nodeNotFound(id));
    }

    private static BusinessException invalidLink(String message) {
        return new BusinessException(INVALID_MATCH_LINK, message, HttpStatus.BAD_REQUEST);
    }

    private static BusinessException nodeNotFound(Long id) {
        return new BusinessException("BRACKET_NODE_NOT_FOUND", "대진표 노드를 찾을 수 없습니다. id=" + id, HttpStatus.NOT_FOUND);
    }

    private static BusinessException edgeNotFound(Long id) {
        return new BusinessException("BRACKET_EDGE_NOT_FOUND", "진출 연결을 찾을 수 없습니다. id=" + id, HttpStatus.NOT_FOUND);
    }
}
