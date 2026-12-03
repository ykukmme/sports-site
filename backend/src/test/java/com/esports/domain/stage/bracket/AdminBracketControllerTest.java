package com.esports.domain.stage.bracket;

import com.esports.config.JwtTokenProvider;
import com.esports.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminBracketController.class)
@Import(SecurityConfig.class)  // 실제 필터 체인으로 401 검증 (Hard Rule #7)
class AdminBracketControllerTest {

    @Autowired MockMvc mockMvc;
    @MockBean BracketSyncService syncService;
    @MockBean BracketQueryService queryService;
    @MockBean BracketAdminService adminService;
    @MockBean JwtTokenProvider jwtTokenProvider;

    @Test
    void syncWithoutAuthReturns401() throws Exception {
        mockMvc.perform(post("/api/admin/stages/1/bracket/sync"))
                .andExpect(status().isUnauthorized());
        verify(syncService, never()).sync(anyLong());
    }

    @Test
    void resetWithoutAuthReturns401() throws Exception {
        mockMvc.perform(delete("/api/admin/stages/1/bracket"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void slotUpdateWithoutAuthReturns401() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-nodes/1/slots/0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"레전드 1위\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void slotUpdateRejectsTooLongLabel() throws Exception {
        String label = "가".repeat(101);
        mockMvc.perform(put("/api/admin/bracket-nodes/1/slots/0")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"label\":\"" + label + "\"}"))
                .andExpect(status().isBadRequest());
        verify(adminService, never()).updateSlotLabel(anyLong(), anyInt(), any(), any());
    }

    @Test
    void edgeEndpointsWithoutAuthReturn401() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-edges")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceNodeId\":1,\"outcome\":\"WINNER\",\"targetNodeId\":2}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/admin/bracket-edges/1"))
                .andExpect(status().isUnauthorized());
        verify(adminService, never()).upsertEdge(any(), any());
        verify(adminService, never()).deleteEdge(anyLong(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void edgeUpsertValidatesBody() throws Exception {
        // 진출 유형 누락
        mockMvc.perform(put("/api/admin/bracket-edges")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceNodeId\":1,\"targetNodeId\":2}"))
                .andExpect(status().isBadRequest());
        // 팀 줄 범위 밖
        mockMvc.perform(put("/api/admin/bracket-edges")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceNodeId\":1,\"outcome\":\"WINNER\",\"targetNodeId\":2,\"targetSlotIndex\":2}"))
                .andExpect(status().isBadRequest());
        verify(adminService, never()).upsertEdge(any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void edgeUpsertReturns200() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-edges")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourceNodeId\":1,\"outcome\":\"LOSER\",\"targetNodeId\":2,\"targetSlotIndex\":null}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void layoutUpdateRejectsOutOfRange() throws Exception {
        mockMvc.perform(patch("/api/admin/bracket-nodes/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"columnOverride\":16}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void syncReturns200ForAdmin() throws Exception {
        mockMvc.perform(post("/api/admin/stages/1/bracket/sync").with(csrf()))
                .andExpect(status().isOk());
    }

    // ── 수동 경기 연결 · 감사 관리자 ID (설계 §14.5.1) ──

    @Test
    void matchLinkEndpointsWithoutAuthReturn401() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-nodes/1/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchId\":5}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/admin/bracket-nodes/1/match"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/stages/1/link-candidates"))
                .andExpect(status().isUnauthorized());
        verify(adminService, never()).linkMatch(anyLong(), any(), any());
        verify(adminService, never()).unlinkMatch(anyLong(), any());
        verify(adminService, never()).linkCandidates(anyLong());
    }

    @Test
    @WithMockUser(roles = "USER")
    void matchLinkForNonAdminReturns403() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-nodes/1/match")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchId\":5}"))
                .andExpect(status().isForbidden());
        verify(adminService, never()).linkMatch(anyLong(), any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void matchLinkValidatesBody() throws Exception {
        // 경기 ID 누락
        mockMvc.perform(put("/api/admin/bracket-nodes/1/match")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmNoTournament\":true}"))
                .andExpect(status().isBadRequest());
        // 음수 경기 ID
        mockMvc.perform(put("/api/admin/bracket-nodes/1/match")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchId\":-1}"))
                .andExpect(status().isBadRequest());
        verify(adminService, never()).linkMatch(anyLong(), any(), any());
    }

    @Test
    @WithMockUser(username = "ops-admin", roles = "ADMIN")
    void adminChangesPassAuthenticatedNameAsAuditId() throws Exception {
        mockMvc.perform(put("/api/admin/bracket-nodes/1/match")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matchId\":5,\"confirmNoTournament\":true}"))
                .andExpect(status().isOk());
        verify(adminService).linkMatch(eq(1L), eq(new BracketMatchLinkRequest(5L, true)), eq("ops-admin"));

        mockMvc.perform(delete("/api/admin/bracket-nodes/1/match").with(csrf()))
                .andExpect(status().isNoContent());
        verify(adminService).unlinkMatch(1L, "ops-admin");

        mockMvc.perform(delete("/api/admin/stages/1/bracket").with(csrf()))
                .andExpect(status().isNoContent());
        verify(syncService).reset(1L, "ops-admin");

        mockMvc.perform(patch("/api/admin/bracket-nodes/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"columnOverride\":2,\"rowOverride\":1}"))
                .andExpect(status().isOk());
        verify(adminService).updateLayout(eq(1L), any(), eq("ops-admin"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void linkCandidatesReturns200() throws Exception {
        mockMvc.perform(get("/api/admin/stages/1/link-candidates"))
                .andExpect(status().isOk());
    }
}
