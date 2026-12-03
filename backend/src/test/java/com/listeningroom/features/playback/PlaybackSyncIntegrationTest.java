package com.listeningroom.features.playback;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.listeningroom.features.playback.dto.PlaybackCommand;
import com.listeningroom.features.playback.enums.PlaybackCommandType;
import com.listeningroom.features.playback.service.PlaybackService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlaybackSyncIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlaybackService playbackService;

    private record SessionInfo(String token, UUID userId) {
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
                UUID.fromString(data.path("userId").asText())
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
                                  "maxMembers": 20
                                }
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    private String joinRoom(String token, String roomCode) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/rooms/join")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomCode": "%s"}
                                """.formatted(roomCode)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("member").path("id").asText();
    }

    @Test
    void shouldEnforceAuthorizationForPlayPauseAndSeek() throws Exception {
        SessionInfo host = createSession("Playback Host");
        SessionInfo dj = createSession("Playback DJ");
        SessionInfo listener = createSession("Playback Listener");

        JsonNode room = createRoom(host.token(), "Sync Authorization Room");
        String roomId = room.path("id").asText();
        String roomCode = room.path("roomCode").asText();

        String djMemberId = joinRoom(dj.token(), roomCode);
        joinRoom(listener.token(), roomCode);

        // Promote DJ
        mockMvc.perform(patch("/api/rooms/{roomId}/members/{memberId}/role", roomId, djMemberId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "DJ"}
                                """))
                .andExpect(status().isOk());

        // Listener cannot PLAY or PAUSE
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + listener.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PLAY"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("PLAYBACK_CONTROL_FORBIDDEN"));

        // Host starts playback -> sequence increments
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PLAY"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.playbackStatus").value("PLAYING"))
                .andExpect(jsonPath("$.data.sequenceNumber").value(2));

        // DJ can seek & pause
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + dj.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "SEEK", "positionSeconds": 90.0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.positionSeconds").value(90.0))
                .andExpect(jsonPath("$.data.sequenceNumber").value(3));

        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + dj.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PAUSE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.playbackStatus").value("PAUSED"))
                .andExpect(jsonPath("$.data.sequenceNumber").value(4));
    }

    @Test
    void shouldValidateSeekBoundsRejectStaleSequenceAndSupportClockSync() throws Exception {
        SessionInfo host = createSession("Clock Host");
        JsonNode room = createRoom(host.token(), "Validation Room");
        String roomId = room.path("id").asText();

        // Initialize state at sequence 1
        mockMvc.perform(get("/api/rooms/{roomId}/playback", roomId)
                        .header("Authorization", "Bearer " + host.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sequenceNumber").value(1));

        // Negative seek rejected
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "SEEK", "positionSeconds": -5.0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_SEEK_POSITION"));

        // Seek beyond track duration rejected
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "SEEK", "positionSeconds": 9999.0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_SEEK_POSITION"));

        // Advance sequence to 2
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PLAY", "positionSeconds": 30.0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sequenceNumber").value(2));

        // Stale clientSequenceNumber (1 < 2) rejected
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PAUSE", "clientSequenceNumber": 1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("STALE_PLAYBACK_EVENT"));

        // Clock sync endpoint returns client and server timestamps
        long sendTime = 1764500000000L;
        mockMvc.perform(post("/api/rooms/{roomId}/playback/clock", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clientSendTimeMs": %d}
                                """.formatted(sendTime)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.clientSendTimeMs").value(sendTime))
                .andExpect(jsonPath("$.data.serverReceiveTimeMs").isNumber())
                .andExpect(jsonPath("$.data.serverSendTimeMs").isNumber());
    }

    @Test
    void shouldHandleLateJoinStateRetrievalAndConcurrentCommandsSafely() throws Exception {
        SessionInfo host = createSession("Concurrent Host");
        SessionInfo lateJoiner = createSession("Late Joiner");

        JsonNode room = createRoom(host.token(), "Concurrency Room");
        UUID roomId = UUID.fromString(room.path("id").asText());
        String roomCode = room.path("roomCode").asText();

        // Host starts playback at 45s
        mockMvc.perform(post("/api/rooms/{roomId}/playback/command", roomId)
                        .header("Authorization", "Bearer " + host.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commandType": "PLAY", "positionSeconds": 45.0}
                                """))
                .andExpect(status().isOk());

        // Late joiner retrieves authoritative playback state >= 45s
        joinRoom(lateJoiner.token(), roomCode);
        MvcResult lateResult = mockMvc.perform(get("/api/rooms/{roomId}/playback", roomId)
                        .header("Authorization", "Bearer " + lateJoiner.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.playbackStatus").value("PLAYING"))
                .andReturn();

        double computedPos = objectMapper.readTree(lateResult.getResponse().getContentAsString())
                .path("data").path("computedCurrentPositionSeconds").asDouble();
        assertThat(computedPos).isGreaterThanOrEqualTo(45.0);

        // Concurrent commands execute with strictly increasing sequence numbers
        AuthenticatedUser hostUser = new AuthenticatedUser(host.userId(), "Concurrent Host", false);
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Callable<Long>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final double targetPos = 10.0 + i * 5.0;
            tasks.add(() -> playbackService.executeCommand(
                    roomId,
                    new PlaybackCommand(PlaybackCommandType.SEEK, null, targetPos, null, null),
                    hostUser
            ).sequenceNumber());
        }
        List<Future<Long>> futures = executor.invokeAll(tasks);
        List<Long> sequences = new ArrayList<>();
        for (Future<Long> f : futures) {
            sequences.add(f.get());
        }
        executor.shutdown();

        assertThat(sequences).doesNotHaveDuplicates();
        assertThat(sequences).hasSize(4);
    }
}
