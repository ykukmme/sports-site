package com.esports.domain.stage.bracket;

import com.esports.common.exception.BusinessException;
import com.esports.domain.game.Game;
import com.esports.domain.match.Match;
import com.esports.domain.match.MatchRepository;
import com.esports.domain.stage.CompetitionStage;
import com.esports.domain.stage.CompetitionStageService;
import com.esports.domain.stage.bracket.audit.BracketAdminAction;
import com.esports.domain.stage.bracket.audit.BracketAdminAuditService;
import com.esports.domain.team.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BracketAdminServiceTest {

    @Mock BracketNodeRepository nodeRepository;
    @Mock BracketSlotRepository slotRepository;
    @Mock BracketEdgeRepository edgeRepository;
    @Mock CompetitionStageService stageService;
    @Mock MatchRepository matchRepository;
    @Mock BracketAdminAuditService auditService;

    private static final String ADMIN = "admin";

    private BracketAdminService service;
    private CompetitionStage stage;
    private BracketNode semifinal1;
    private BracketNode semifinal2;
    private BracketNode finalNode;
    private BracketEdge semifinal1Winner;
    private final List<BracketEdge> edges = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new BracketAdminService(nodeRepository, slotRepository, edgeRepository, stageService,
                matchRepository, auditService);
        stage = stage(100L);
        semifinal1 = node(1L, stage, "Semifinal", 1);
        semifinal2 = node(4L, stage, "Semifinal", 2);
        finalNode = node(2L, stage, "Grand final", null);
        // 결승 ← 4강 1경기 승자 (자동, 팀 줄 미확정)
        semifinal1Winner = BracketEdge.auto(stage, semifinal1, BracketOutcome.WINNER, finalNode);
        ReflectionTestUtils.setField(semifinal1Winner, "id", 10L);
        edges.add(semifinal1Winner);

        for (BracketNode node : List.of(semifinal1, semifinal2, finalNode)) {
            when(nodeRepository.findById(node.getId())).thenReturn(Optional.of(node));
            when(nodeRepository.findStageIdById(node.getId())).thenReturn(Optional.of(100L));
        }
        when(nodeRepository.findByStage_IdOrderByIdAsc(100L)).thenReturn(List.of(semifinal1, semifinal2, finalNode));
        when(edgeRepository.findByStageId(100L)).thenAnswer(inv -> List.copyOf(edges));
        when(edgeRepository.findBySourceNode_IdAndOutcome(anyLong(), any())).thenAnswer(inv -> edges.stream()
                .filter(edge -> edge.getSourceNode().getId().equals(inv.getArgument(0))
                        && edge.getOutcome() == inv.getArgument(1))
                .findFirst());
        when(edgeRepository.save(any(BracketEdge.class))).thenAnswer(inv -> {
            BracketEdge edge = inv.getArgument(0);
            ReflectionTestUtils.setField(edge, "id", 99L);
            edges.add(edge);
            return edge;
        });
        when(slotRepository.save(any(BracketSlot.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void confirmingTeamSlotTurnsAutoEdgeIntoAdmin() {
        service.upsertEdge(new BracketEdgeRequest(1L, BracketOutcome.WINNER, 2L, 0), ADMIN);

        assertThat(semifinal1Winner.getOrigin()).isEqualTo(EdgeOrigin.ADMIN);
        assertThat(semifinal1Winner.getTargetSlotIndex()).isZero();
        verify(edgeRepository, never()).save(any());
    }

    @Test
    void createsNewAdminEdge() {
        service.upsertEdge(new BracketEdgeRequest(4L, BracketOutcome.WINNER, 2L, 1), ADMIN);

        assertThat(edges).hasSize(2);
        assertThat(edges.get(1).getOrigin()).isEqualTo(EdgeOrigin.ADMIN);
        assertThat(edges.get(1).getTargetSlotIndex()).isEqualTo(1);
    }

    @Test
    void rejectsCycle() {
        // 결승 승자 → 4강 1경기 이면 4강1 → 결승 → 4강1 순환
        assertThatThrownBy(() -> service.upsertEdge(new BracketEdgeRequest(2L, BracketOutcome.WINNER, 1L, null), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("순환");
    }

    @Test
    void rejectsOccupiedTeamSlot() {
        semifinal1Winner.applyAdmin(finalNode, 0);

        assertThatThrownBy(() -> service.upsertEdge(new BracketEdgeRequest(4L, BracketOutcome.WINNER, 2L, 0), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("팀 줄");
    }

    @Test
    void rejectsSourceFromAnotherStage() {
        BracketNode foreign = node(3L, stage(200L), "Final", null);
        when(nodeRepository.findById(3L)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.upsertEdge(new BracketEdgeRequest(3L, BracketOutcome.WINNER, 2L, null), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("같은 단계");
    }

    @Test
    void rejectsSelfReference() {
        assertThatThrownBy(() -> service.upsertEdge(new BracketEdgeRequest(2L, BracketOutcome.LOSER, 2L, null), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("자기 자신");
    }

    @Test
    void deleteRemovesOnlyAdminEdges() {
        when(edgeRepository.findStageIdById(10L)).thenReturn(Optional.of(100L));
        when(edgeRepository.findById(10L)).thenReturn(Optional.of(semifinal1Winner));

        // 자동 간선은 삭제 불가
        assertThatThrownBy(() -> service.deleteEdge(10L, ADMIN)).isInstanceOf(BusinessException.class);
        verify(edgeRepository, never()).delete(any());

        semifinal1Winner.applyAdmin(finalNode, 1);
        service.deleteEdge(10L, ADMIN);
        verify(edgeRepository).delete(semifinal1Winner);
    }

    @Test
    void slotLabelIsCreatedTrimmedAndClearedWhenBlank() {
        when(slotRepository.findByNode_IdAndSlotIndex(1L, 0)).thenReturn(Optional.empty());
        service.updateSlotLabel(1L, 0, new BracketSlotRequest("  레전드 1위 "), ADMIN);
        verify(slotRepository).save(argThatLabel("레전드 1위"));

        BracketSlot existing = new BracketSlot(semifinal1, 0, "레전드 1위");
        when(slotRepository.findByNode_IdAndSlotIndex(1L, 0)).thenReturn(Optional.of(existing));
        service.updateSlotLabel(1L, 0, new BracketSlotRequest("   "), ADMIN);
        verify(slotRepository).delete(existing);
    }

    @Test
    void rejectsInvalidSlotIndex() {
        assertThatThrownBy(() -> service.updateSlotLabel(1L, 2, new BracketSlotRequest("x"), ADMIN))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void layoutOverrideAndReset() {
        service.updateLayout(1L, new BracketNodeLayoutRequest(3, 1, false), ADMIN);
        assertThat(semifinal1.effectiveColumn()).isEqualTo(3);

        service.updateLayout(1L, new BracketNodeLayoutRequest(null, null, true), ADMIN);
        assertThat(semifinal1.getColumnOverride()).isNull();
    }

    @Test
    void everyEditLocksStageFirst() {
        service.updateLayout(1L, new BracketNodeLayoutRequest(3, 1, false), ADMIN);
        service.upsertEdge(new BracketEdgeRequest(1L, BracketOutcome.WINNER, 2L, 0), ADMIN);

        verify(stageService, times(2)).lockStage(100L);
    }

    @Test
    void unknownNodeReturns404BeforeLocking() {
        when(nodeRepository.findStageIdById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateLayout(99L, new BracketNodeLayoutRequest(1, 1, false), ADMIN))
                .isInstanceOf(BusinessException.class);
        verify(stageService, never()).lockStage(anyLong());
    }

    // ── 감사 로그 (설계 §14.5.1) ──

    @Test
    void everyEditRecordsAuditWithAdminIdAndBeforeAfter() {
        service.updateLayout(1L, new BracketNodeLayoutRequest(3, 1, false), ADMIN);
        verify(auditService).record(100L, 1L, BracketAdminAction.LAYOUT,
                "column=null,row=null", "column=3,row=1", null, ADMIN);

        when(slotRepository.findByNode_IdAndSlotIndex(1L, 0)).thenReturn(Optional.empty());
        service.updateSlotLabel(1L, 0, new BracketSlotRequest("레전드 1위"), ADMIN);
        verify(auditService).record(100L, 1L, BracketAdminAction.SLOT_LABEL, null, "slot0=레전드 1위", null, ADMIN);

        service.upsertEdge(new BracketEdgeRequest(1L, BracketOutcome.WINNER, 2L, 0), ADMIN);
        verify(auditService).record(100L, 2L, BracketAdminAction.EDGE_UPSERT,
                "1:WINNER->2[slot=null,AUTO]", "1:WINNER->2[slot=0,ADMIN]", null, ADMIN);

        when(edgeRepository.findStageIdById(10L)).thenReturn(Optional.of(100L));
        when(edgeRepository.findById(10L)).thenReturn(Optional.of(semifinal1Winner));
        service.deleteEdge(10L, ADMIN);
        verify(auditService).record(100L, 2L, BracketAdminAction.EDGE_DELETE,
                "1:WINNER->2[slot=0,ADMIN]", null, null, ADMIN);
    }

    @Test
    void rejectedEditRecordsNoAudit() {
        assertThatThrownBy(() -> service.upsertEdge(new BracketEdgeRequest(2L, BracketOutcome.WINNER, 1L, null), ADMIN))
                .isInstanceOf(BusinessException.class);
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    // ── 수동 경기 연결 (설계 §14.5.1) ──

    @Test
    void linksMatchFromSameTournamentAsAdmin() {
        Match match = match(500L, LOL, 100L, null);

        service.linkMatch(2L, new BracketMatchLinkRequest(500L, false), ADMIN);

        assertThat(finalNode.getMatch()).isSameAs(match);
        assertThat(finalNode.getMatchOrigin()).isEqualTo(MatchLinkOrigin.ADMIN);
        verify(auditService).record(100L, 2L, BracketAdminAction.MATCH_LINK, null, "500[ADMIN]", null, ADMIN);
    }

    @Test
    void rejectsMatchFromAnotherTournament() {
        match(500L, LOL, 999L, null);

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(500L, true), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("다른 대회");
        assertThat(finalNode.getMatch()).isNull();
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void matchWithoutTournamentNeedsConfirmationAndIsNoted() {
        Match match = match(500L, LOL, null, null);

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(500L, false), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tournament");
        assertThat(finalNode.getMatch()).isNull();

        service.linkMatch(2L, new BracketMatchLinkRequest(500L, true), ADMIN);
        assertThat(finalNode.getMatch()).isSameAs(match);
        verify(auditService).record(eq(100L), eq(2L), eq(BracketAdminAction.MATCH_LINK), any(), eq("500[ADMIN]"),
                argThat(note -> note != null && note.contains("tournament id 없음")), eq(ADMIN));
    }

    @Test
    void rejectsNonLolMatch() {
        match(500L, new Game("Valorant", "VAL"), 100L, null);

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(500L, false), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("LoL");
    }

    @Test
    void rejectsMatchThatNaturallyBelongsToAnotherNode() {
        // 경기 external id 가 4강 1경기(externalMatchId 1000)와 같다 → 결승에 붙일 수 없다
        match(500L, LOL, 100L, "1000");
        when(nodeRepository.findByStage_IdAndExternalMatchId(100L, 1000L)).thenReturn(Optional.of(semifinal1));

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(500L, false), ADMIN))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("다른 경기");
    }

    @Test
    void rejectsMatchAlreadyLinkedToAnotherNodeWith409() {
        Match match = match(500L, LOL, 100L, null);
        semifinal2.linkMatchByAdmin(match);
        when(nodeRepository.findByMatch_Id(500L)).thenReturn(Optional.of(semifinal2));

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(500L, false), ADMIN))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void unknownMatchReturns404() {
        when(matchRepository.findById(777L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.linkMatch(2L, new BracketMatchLinkRequest(777L, false), ADMIN))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void unlinkOnlyAdminLinks() {
        Match match = match(500L, LOL, 100L, null);
        finalNode.linkMatchAuto(match);

        // 자동 연결은 해제 불가
        assertThatThrownBy(() -> service.unlinkMatch(2L, ADMIN)).isInstanceOf(BusinessException.class);
        assertThat(finalNode.getMatch()).isSameAs(match);

        finalNode.linkMatchByAdmin(match);
        service.unlinkMatch(2L, ADMIN);
        assertThat(finalNode.getMatch()).isNull();
        assertThat(finalNode.getMatchOrigin()).isEqualTo(MatchLinkOrigin.AUTO);
        verify(auditService).record(100L, 2L, BracketAdminAction.MATCH_UNLINK, "500[ADMIN]", null, null, ADMIN);
    }

    @Test
    void linkCandidatesMarkLinkedNode() {
        Match free = match(500L, LOL, 100L, null);
        Match linked = match(501L, LOL, 100L, null);
        semifinal2.linkMatchByAdmin(linked);
        when(stageService.getStage(100L)).thenReturn(stage);
        when(matchRepository.findWithTeamsByExternalTournamentId(100L)).thenReturn(List.of(free, linked));
        when(nodeRepository.findByMatch_IdIn(any())).thenReturn(List.of(semifinal2));

        List<BracketMatchCandidateResponse> candidates = service.linkCandidates(100L);

        assertThat(candidates).extracting(BracketMatchCandidateResponse::id).containsExactly(500L, 501L);
        assertThat(candidates).extracting(BracketMatchCandidateResponse::linkedNodeId).containsExactly(null, 4L);
    }

    private static final Game LOL = new Game("League of Legends", "LoL");

    // 경기 픽스처 — findById 로 조회되도록 등록
    private Match match(Long id, Game game, Long tournamentId, String externalId) {
        Match match = new Match(game, new Team("A" + id, "A", game), new Team("B" + id, "B", game),
                "LCK", OffsetDateTime.parse("2026-12-01T10:00:00Z"));
        ReflectionTestUtils.setField(match, "id", id);
        ReflectionTestUtils.setField(match, "externalTournamentId", tournamentId);
        ReflectionTestUtils.setField(match, "externalId", externalId);
        when(matchRepository.findById(id)).thenReturn(Optional.of(match));
        return match;
    }

    private static BracketSlot argThatLabel(String label) {
        return org.mockito.ArgumentMatchers.argThat(slot -> slot != null && label.equals(slot.getLabel()));
    }

    private static CompetitionStage stage(Long id) {
        CompetitionStage stage = new CompetitionStage(id, "LCK", null, "Playoffs");
        ReflectionTestUtils.setField(stage, "id", id);
        return stage;
    }

    private static BracketNode node(Long id, CompetitionStage stage, String label, Integer sequence) {
        BracketNode node = new BracketNode(stage, id * 1000);
        ReflectionTestUtils.setField(node, "id", id);
        node.applySource(label, sequence, BracketSection.UPPER, 5, null);
        return node;
    }
}
