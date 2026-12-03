package com.listeningroom.features.voting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.listeningroom.features.room.service.RoomPresenceService;
import com.listeningroom.features.voting.dto.CastVoteRequest;
import com.listeningroom.features.voting.dto.VoteProgressResponse;
import com.listeningroom.features.voting.enums.VotingRoundStatus;
import com.listeningroom.features.voting.service.VotingPolicyService;
import com.listeningroom.features.voting.service.VotingService;
import com.listeningroom.shared.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VotingSkipIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private VotingPolicyService votingPolicyService;

    @Autowired
    private VotingService votingService;

    @Autowired
    private RoomPresenceService roomPresenceService;

    private record SessionInfo(String token, UUID userId, String displayName) {
    }

    private SessionInfo createSession(String displayName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName": "%s"}
                                """.formatted(displayName)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        return new SessionInfo(
                data.path("token").asText(),
                UUID.fromString(data.path("userId").asText()),
                displayName
        );
    }

    private JsonNode createRoom(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/rooms")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "visibility": "PUBLIC",
                                  "maxMembers": 25
                                }
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private void joinRoom(String token, String roomCode) throws Exception {
        mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isOk());
    }

    private JsonNode listTracks(String token, String roomId) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/rooms/{roomId}/queue/tracks", roomId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    @Test
    void shouldCalculateMajorityThresholdCorrectly() {
        assertThat(votingPolicyService.calculateRequiredVotes(1)).isEqualTo(1);
        assertThat(votingPolicyService.calculateRequiredVotes(2)).isEqualTo(2);
        assertThat(votingPolicyService.calculateRequiredVotes(3)).isEqualTo(2);
        assertThat(votingPolicyService.calculateRequiredVotes(4)).isEqualTo(3);
        assertThat(votingPolicyService.calculateRequiredVotes(7)).isEqualTo(4);
    }

    @Test
    void shouldExecuteFullVoteToSkipPipelineAndBlockNonMembersDuplicatesAndLateComers() throws Exception {
        SessionInfo host = createSession("Vote Host");
        SessionInfo listener1 = createSession("Vote Listener 1");
        SessionInfo listener2 = createSession("Vote Listener 2");
        SessionInfo lateJoiner = createSession("Late Listener");
        SessionInfo outsider = createSession("Outsider");

        JsonNode room = createRoom(host.token(), "Voting Arena");
        String roomId = room.path("id").asText();
        String roomCode = room.path("roomCode").asText();

        joinRoom(listener1.token(), roomCode);
        joinRoom(listener2.token(), roomCode);

        JsonNode catalog = listTracks(host.token(), roomId);
        String track1Id = catalog.get(0).path("id").asText();
        String track2Id = catalog.get(1).path("id").asText();

        // Queue two tracks and advance to track 1 so track 2 is upcoming
        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track1Id)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track2Id)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/rooms/{roomId}/queue/advance", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk());

        // Non-member cannot vote
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NOT_ROOM_MEMBER"));

        // 3 active online members -> requiredVotes = floor(3/2)+1 = 2
        MvcResult firstVoteRes = mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + listener1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentVotes").value(1))
                .andExpect(jsonPath("$.data.requiredVotes").value(2))
                .andExpect(jsonPath("$.data.eligibleVoters").value(3))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn();
        String round1Id = objectMapper.readTree(firstVoteRes.getResponse().getContentAsString())
                .path("data").path("roundId").asText();

        // Duplicate vote rejected
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + listener1.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_VOTE"));

        // Newly joined member after round starts cannot vote in already-started round
        joinRoom(lateJoiner.token(), roomCode);
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + lateJoiner.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NOT_ELIGIBLE_FOR_ROUND"));

        // Disconnecting member keeps frozen eligibleVoters=3 & requiredVotes=2, and offline vote is blocked
        roomPresenceService.registerConnection("s-1", UUID.fromString(roomId), listener2.userId());
        roomPresenceService.unregisterConnection("s-1", UUID.fromString(roomId), listener2.userId());
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + listener2.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("MEMBER_OFFLINE"));

        mockMvc.perform(get("/api/rooms/{roomId}/votes/status", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.round.eligibleVoters").value(3))
                .andExpect(jsonPath("$.data.round.requiredVotes").value(2));

        // Second eligible vote from Host hits threshold (2/2) -> Queue advances to track 2
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SKIPPED"))
                .andExpect(jsonPath("$.data.currentVotes").value(2));

        // PlaybackState now plays track 2
        mockMvc.perform(get("/api/rooms/{roomId}/playback", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackId").value(track2Id))
                .andExpect(jsonPath("$.data.playbackStatus").value("PLAYING"));

        // Stale vote targeting old track1 / round1 is rejected
        mockMvc.perform(post("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + lateJoiner.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s", "roundId": "%s"}
                                """.formatted(track1Id, round1Id)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("STALE_VOTE"));

        // Fresh status on new track 2 starts at 0 votes and includes lateJoiner now!
        mockMvc.perform(get("/api/rooms/{roomId}/votes", roomId)
                        .header("Authorization", "Bearer " + lateJoiner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentTrackId").value(track2Id))
                .andExpect(jsonPath("$.data.round.currentVotes").value(0))
                .andExpect(jsonPath("$.data.round.userEligible").value(true));
    }

    @Test
    void shouldHandleConcurrentVotesWithoutMultipleSkipsAndHandleEmptyQueueFailure() throws Exception {
        SessionInfo host = createSession("Concurrent Vote Host");
        SessionInfo m1 = createSession("Concurrent M1");
        SessionInfo m2 = createSession("Concurrent M2");
        SessionInfo m3 = createSession("Concurrent M3");

        JsonNode room = createRoom(host.token(), "Concurrency Voting Room");
        UUID roomId = UUID.fromString(room.path("id").asText());
        String roomCode = room.path("roomCode").asText();

        joinRoom(m1.token(), roomCode);
        joinRoom(m2.token(), roomCode);
        joinRoom(m3.token(), roomCode);

        JsonNode catalog = listTracks(host.token(), roomId.toString());
        String t1 = catalog.get(0).path("id").asText();
        String t2 = catalog.get(1).path("id").asText();
        String t3 = catalog.get(2).path("id").asText();

        for (String tid : List.of(t1, t2, t3)) {
            mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                            .header("Authorization", "Bearer " + host.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"trackId": "%s"}
                                    """.formatted(tid)))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/rooms/{roomId}/queue/advance", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk());

        // 4 online members -> requiredVotes = floor(4/2)+1 = 3. Fire 4 concurrent votes!
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Callable<VoteProgressResponse>> tasks = new ArrayList<>();
        for (SessionInfo s : List.of(host, m1, m2, m3)) {
            tasks.add(() -> votingService.castSkipVote(
                    roomId,
                    new CastVoteRequest(UUID.fromString(t1), null),
                    new AuthenticatedUser(s.userId(), s.displayName(), false)
            ));
        }

        List<Future<VoteProgressResponse>> futures = executor.invokeAll(tasks);
        int skippedCount = 0;
        int staleRejections = 0;
        for (Future<VoteProgressResponse> f : futures) {
            try {
                VoteProgressResponse res = f.get();
                if (res.status() == VotingRoundStatus.SKIPPED) {
                    skippedCount++;
                }
            } catch (Exception ex) {
                staleRejections++;
            }
        }
        executor.shutdown();

        // Exactly 1 thread caused the skip; Playback advanced only once (to t2, NOT t3)
        assertThat(skippedCount).isEqualTo(1);
        assertThat(staleRejections).isGreaterThanOrEqualTo(1);

        mockMvc.perform(get("/api/rooms/{roomId}/playback", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackId").value(t2));

        // Now advance to t3 so queue becomes empty, and verify skip failure handling
        mockMvc.perform(post("/api/rooms/{roomId}/queue/advance", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk());

        // Single-member test in another room with empty queue -> threshold reached but skip fails cleanly
        SessionInfo soloHost = createSession("Solo Host");
        JsonNode soloRoom = createRoom(soloHost.token(), "Empty Queue Skip Room");
        String soloRoomId = soloRoom.path("id").asText();

        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", soloRoomId)
                        .header("Authorization", "Bearer " + soloHost.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PLAY"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/rooms/{roomId}/votes", soloRoomId)
                        .header("Authorization", "Bearer " + soloHost.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.failureReason").isNotEmpty());
    }
}
