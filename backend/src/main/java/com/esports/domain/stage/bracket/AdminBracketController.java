package com.esports.domain.stage.bracket;

import com.esports.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 어드민 대진표 관리 — /api/admin/** 는 SecurityConfig 에서 ROLE_ADMIN 필수 (Hard Rule #7)
// 변경 요청은 모두 관리자 ID 를 감사 로그에 남긴다 (설계 §14.5.1)
@RestController
@RequestMapping("/api/admin")
public class AdminBracketController {

    private final BracketSyncService syncService;
    private final BracketQueryService queryService;
    private final BracketAdminService adminService;

    public AdminBracketController(BracketSyncService syncService,
                                  BracketQueryService queryService,
                                  BracketAdminService adminService) {
        this.syncService = syncService;
        this.queryService = queryService;
        this.adminService = adminService;
    }

    // 어드민 미리보기 — 표시 방식과 무관하게 조회
    @GetMapping("/stages/{id}/bracket")
    public ApiResponse<BracketResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(queryService.getAdminBracket(id));
    }

    @PostMapping("/stages/{id}/bracket/sync")
    public ApiResponse<BracketSyncResponse> sync(@PathVariable Long id) {
        return ApiResponse.ok(syncService.sync(id));
    }

    // 노드 초기화 — 어드민 보정까지 모두 삭제
    @DeleteMapping("/stages/{id}/bracket")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@PathVariable Long id, Authentication authentication) {
        syncService.reset(id, resolveAdminId(authentication));
    }

    // 수동 연결 후보 — 같은 tournament 경기
    @GetMapping("/stages/{id}/link-candidates")
    public ApiResponse<List<BracketMatchCandidateResponse>> linkCandidates(@PathVariable Long id) {
        return ApiResponse.ok(adminService.linkCandidates(id));
    }

    @PatchMapping("/bracket-nodes/{nodeId}")
    public ApiResponse<Void> updateLayout(@PathVariable Long nodeId,
                                          @Valid @RequestBody BracketNodeLayoutRequest request,
                                          Authentication authentication) {
        adminService.updateLayout(nodeId, request, resolveAdminId(authentication));
        return ApiResponse.ok(null);
    }

    // 팀 줄 표시 문구 — 비우면 삭제
    @PutMapping("/bracket-nodes/{nodeId}/slots/{slotIndex}")
    public ApiResponse<Void> updateSlot(@PathVariable Long nodeId,
                                        @PathVariable int slotIndex,
                                        @Valid @RequestBody BracketSlotRequest request,
                                        Authentication authentication) {
        adminService.updateSlotLabel(nodeId, slotIndex, request, resolveAdminId(authentication));
        return ApiResponse.ok(null);
    }

    // 수동 경기 연결 — 같은 tournament 경기만, tournament 없는 경기는 확인 플래그 필요
    @PutMapping("/bracket-nodes/{nodeId}/match")
    public ApiResponse<Void> linkMatch(@PathVariable Long nodeId,
                                       @Valid @RequestBody BracketMatchLinkRequest request,
                                       Authentication authentication) {
        adminService.linkMatch(nodeId, request, resolveAdminId(authentication));
        return ApiResponse.ok(null);
    }

    // 수동 연결 해제 — 다음 동기화가 자동 연결로 복구
    @DeleteMapping("/bracket-nodes/{nodeId}/match")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlinkMatch(@PathVariable Long nodeId, Authentication authentication) {
        adminService.unlinkMatch(nodeId, resolveAdminId(authentication));
    }

    // 진출 간선 생성·수정 — 팀 줄 확정 포함
    @PutMapping("/bracket-edges")
    public ApiResponse<Void> upsertEdge(@Valid @RequestBody BracketEdgeRequest request,
                                        Authentication authentication) {
        adminService.upsertEdge(request, resolveAdminId(authentication));
        return ApiResponse.ok(null);
    }

    // 어드민 보정 간선 해제
    @DeleteMapping("/bracket-edges/{edgeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEdge(@PathVariable Long edgeId, Authentication authentication) {
        adminService.deleteEdge(edgeId, resolveAdminId(authentication));
    }

    // JWT subject(username) 추출. 인증 컨텍스트는 SecurityConfig 가 보장하지만 방어적 처리
    private static String resolveAdminId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new IllegalStateException("어드민 인증 정보를 확인할 수 없습니다.");
        }
        return authentication.getName();
    }
}
