package com.listeningroom.features.room;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.listeningroom.features.room.enums.MemberRole;
import com.listeningroom.features.room.enums.MembershipStatus;
import com.listeningroom.features.room.enums.RoomStatus;
import com.listeningroom.features.room.enums.RoomVisibility;
import com.listeningroom.features.room.repository.MemberRepository;
import com.listeningroom.features.room.repository.RoomRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoomManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RoomRepository roomRepository;

    @Autowired
    private MemberRepository memberRepository;

    private String createSessionToken(String displayName, String adminKey) throws Exception {
        String body = adminKey == null
                ? """
                  {"displayName": "%s"}
                  """.formatted(displayName)
                : """
                  {"displayName": "%s", "adminKey": "%s"}
                  """.formatted(displayName, adminKey);

        MvcResult result = mockMvc.perform(post("/api/auth/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.path("data").path("token").asText();
    }

    private JsonNode createRoom(String token, String name, RoomVisibility visibility, int maxMembers) throws Exception {
        String body = """
                {
                  "name": "%s",
                  "description": "Integration test room",
                  "visibility": "%s",
                  "maxMembers": %d
                }
                """.formatted(name, visibility.name(), maxMembers);

        MvcResult result = mockMvc.perform(post("/api/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.currentUserRole").value("HOST"))
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    @Test
    void shouldCreateRoomsWithUniqueRoomCodes() throws Exception {
        String hostToken = createSessionToken("Host One", null);
        Set<String> codes = new HashSet<>();

        for (int i = 0; i < 5; i++) {
            JsonNode room = createRoom(hostToken, "Room " + i, RoomVisibility.PUBLIC, 10);
            String code = room.path("roomCode").asText();
            assertThat(code).matches("^[A-Z0-9]{4}-[A-Z0-9]{4}$");
            assertThat(codes.add(code)).isTrue();
        }
    }

    @Test
    void shouldJoinPublicRoomPreventDuplicatesAndEnforceMaxMembers() throws Exception {
        String hostToken = createSessionToken("Host Alpha", null);
        String listener1Token = createSessionToken("Listener One", null);
        String listener2Token = createSessionToken("Listener Two", null);

        JsonNode room = createRoom(hostToken, "Capacity Test", RoomVisibility.PUBLIC, 2);
        String roomCode = room.path("roomCode").asText();
        UUID roomId = UUID.fromString(room.path("id").asText());

        // Listener 1 joins using room code without hyphen (normalized)
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + listener1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode.replace("-", ""))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.member.role").value("LISTENER"))
                .andExpect(jsonPath("$.data.room.activeMemberCount").value(2));

        // Duplicate membership prevented
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + listener1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ALREADY_A_MEMBER"));

        // Room capacity (2) enforced
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + listener2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ROOM_FULL"));

        assertThat(memberRepository.countByRoomIdAndMembershipStatus(roomId, MembershipStatus.ACTIVE)).isEqualTo(2);
    }

    @Test
    void shouldRequireInvitationForPrivateRoomAndSupportRevocation() throws Exception {
        String hostToken = createSessionToken("Private Host", null);
        String guestToken = createSessionToken("Private Guest", null);
        String revokedGuestToken = createSessionToken("Revoked Guest", null);

        JsonNode room = createRoom(hostToken, "Secret Lounge", RoomVisibility.PRIVATE, 10);
        String roomId = room.path("id").asText();
        String roomCode = room.path("roomCode").asText();

        // Private room cannot be joined by raw room code
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PRIVATE_ROOM_INVITE_REQUIRED"));

        // Private room details blocked for non-member
        mockMvc.perform(get("/api/rooms/{roomId}", roomId)
                        .header("Authorization", "Bearer " + guestToken))
                .andExpect(status().isForbidden());

        // Host generates invitation
        MvcResult inviteResult = mockMvc.perform(post("/api/rooms/{roomId}/invitations", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expiresInHours": 12, "maxUses": 5}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode inviteNode = objectMapper.readTree(inviteResult.getResponse().getContentAsString()).path("data");
        String inviteId = inviteNode.path("id").asText();
        String inviteToken = inviteNode.path("token").asText();

        // Preview invitation exposes room name/validity without leaking roomCode
        mockMvc.perform(get("/api/invitations/{token}", inviteToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.roomName").value("Secret Lounge"))
                .andExpect(jsonPath("$.data.roomCode").doesNotExist());

        // Guest joins using invitation token
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"invitationToken": "%s"}
                                """.formatted(inviteToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.room.id").value(roomId));

        // Host revokes invitation
        mockMvc.perform(delete("/api/rooms/{roomId}/invitations/{inviteId}", roomId, inviteId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk());

        // Revoked invitation cannot be used
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + revokedGuestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"invitationToken": "%s"}
                                """.formatted(inviteToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVITATION_REVOKED"));
    }

    @Test
    void shouldEnforceRoleRestrictionsAndPerformTransactionalHostHandover() throws Exception {
        String hostToken = createSessionToken("Original Host", null);
        String djCandidateToken = createSessionToken("DJ Candidate", null);

        JsonNode room = createRoom(hostToken, "Handover Arena", RoomVisibility.PUBLIC, 10);
        UUID roomId = UUID.fromString(room.path("id").asText());
        String roomCode = room.path("roomCode").asText();

        MvcResult joinRes = mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + djCandidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isOk())
                .andReturn();
        String candidateMemberId = objectMapper.readTree(joinRes.getResponse().getContentAsString())
                .path("data").path("member").path("id").asText();

        // Listener cannot promote themselves or close room
        mockMvc.perform(patch("/api/rooms/{roomId}/members/{memberId}/role", roomId, candidateMemberId)
                        .header("Authorization", "Bearer " + djCandidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "DJ"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/rooms/{roomId}/close", roomId)
                        .header("Authorization", "Bearer " + djCandidateToken))
                .andExpect(status().isForbidden());

        // Host promotes member to DJ
        mockMvc.perform(patch("/api/rooms/{roomId}/members/{memberId}/role", roomId, candidateMemberId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "DJ"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("DJ"));

        // DJ still cannot transfer host ownership or close room
        mockMvc.perform(post("/api/rooms/{roomId}/host-handover", roomId)
                        .header("Authorization", "Bearer " + djCandidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetMemberId": "%s"}
                                """.formatted(candidateMemberId)))
                .andExpect(status().isForbidden());

        // Host hands over ownership to DJ candidate
        mockMvc.perform(post("/api/rooms/{roomId}/host-handover", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"targetMemberId": "%s", "previousHostNewRole": "DJ"}
                                """.formatted(candidateMemberId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentUserRole").value("DJ"));

        // Verify single active HOST invariant in database
        long hostCount = memberRepository.findByRoomIdAndMembershipStatusOrderByJoinedAtAsc(roomId, MembershipStatus.ACTIVE)
                .stream()
                .filter(m -> m.getRole() == MemberRole.HOST)
                .count();
        assertThat(hostCount).isEqualTo(1);

        // New host can close the room
        mockMvc.perform(post("/api/rooms/{roomId}/close", roomId)
                        .header("Authorization", "Bearer " + djCandidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        assertThat(roomRepository.findById(roomId).orElseThrow().getStatus()).isEqualTo(RoomStatus.CLOSED);

        // Joining a closed room is rejected
        String lateToken = createSessionToken("Latecomer", null);
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + lateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ROOM_CLOSED"));
    }

    @Test
    void shouldAutoElectNewHostWhenHostLeavesAndAllowAdminOversight() throws Exception {
        String hostToken = createSessionToken("Leaving Host", null);
        String memberToken = createSessionToken("Successor Listener", null);
        String adminToken = createSessionToken("Platform Admin", "test-admin-key");

        JsonNode room = createRoom(hostToken, "Auto Succession", RoomVisibility.PRIVATE, 10);
        UUID roomId = UUID.fromString(room.path("id").asText());

        // Admin can inspect private room without joining
        mockMvc.perform(get("/api/rooms/{roomId}", roomId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentUserRole").value("ADMIN"));

        // Invite successor
        MvcResult inviteRes = mockMvc.perform(post("/api/rooms/{roomId}/invitations", roomId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isCreated())
                .andReturn();
        String inviteToken = objectMapper.readTree(inviteRes.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"invitationToken": "%s"}
                                """.formatted(inviteToken)))
                .andExpect(status().isOk());

        // Host leaves -> successor auto-elected as HOST
        mockMvc.perform(post("/api/rooms/{roomId}/leave", roomId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.newHostUserId").isNotEmpty());

        mockMvc.perform(get("/api/rooms/{roomId}", roomId)
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentUserRole").value("HOST"));
    }
}
