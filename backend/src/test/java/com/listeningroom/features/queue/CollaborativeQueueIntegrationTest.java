package com.listeningroom.features.queue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CollaborativeQueueIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createSession(String displayName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName": "%s"}
                                """.formatted(displayName)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("token").asText();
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
    void shouldSearchSeededCatalogAddTracksPreventDuplicatesAndRemoveByPermissions() throws Exception {
        String hostToken = createSession("Queue Host");
        String listenerAToken = createSession("Listener A");
        String listenerBToken = createSession("Listener B");

        JsonNode room = createRoom(hostToken, "Queue Test Room");
        String roomId = room.path("id").asText();
        String roomCode = room.path("roomCode").asText();

        joinRoom(listenerAToken, roomCode);
        joinRoom(listenerBToken, roomCode);

        // Search seeded catalog by title
        MvcResult searchRes = mockMvc.perform(get("/api/rooms/{roomId}/queue/tracks?q=Horizon", roomId)
                        .header("Authorization", "Bearer " + listenerAToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode tracks = objectMapper.readTree(searchRes.getResponse().getContentAsString()).path("data");
        assertThat(tracks.size()).isGreaterThanOrEqualTo(2);

        String track1Id = tracks.get(0).path("id").asText();
        String track2Id = tracks.get(1).path("id").asText();

        // Listener A adds track 1 -> position 0
        MvcResult add1 = mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + listenerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track1Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalUpcomingCount").value(1))
                .andExpect(jsonPath("$.data.upcoming[0].addedByName").value("Listener A"))
                .andReturn();

        String item1Id = objectMapper.readTree(add1.getResponse().getContentAsString())
                .path("data").path("upcoming").get(0).path("id").asText();

        // Duplicate track in active queue rejected
        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + listenerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track1Id)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_QUEUE_ITEM"));

        // Listener B adds track 2 -> position 1
        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + listenerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(track2Id)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalUpcomingCount").value(2));

        // Listener B cannot remove Listener A's track
        mockMvc.perform(delete("/api/rooms/{roomId}/queue/{itemId}", roomId, item1Id)
                        .header("Authorization", "Bearer " + listenerBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("QUEUE_REMOVE_FORBIDDEN"));

        // Listener A can remove their own track; remaining item shifts to position 0
        mockMvc.perform(delete("/api/rooms/{roomId}/queue/{itemId}", roomId, item1Id)
                        .header("Authorization", "Bearer " + listenerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUpcomingCount").value(1))
                .andExpect(jsonPath("$.data.upcoming[0].position").value(0));
    }

    @Test
    void shouldReorderQueueAdvanceToNextTrackAndBlockRemovingPlayingTrack() throws Exception {
        String hostToken = createSession("Advance Host");
        String listenerToken = createSession("Regular Listener");

        JsonNode room = createRoom(hostToken, "Advance Room");
        String roomId = room.path("id").asText();
        String roomCode = room.path("roomCode").asText();
        joinRoom(listenerToken, roomCode);

        MvcResult tracksRes = mockMvc.perform(get("/api/rooms/{roomId}/queue/tracks", roomId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode catalog = objectMapper.readTree(tracksRes.getResponse().getContentAsString()).path("data");
        String t1 = catalog.get(0).path("id").asText();
        String t2 = catalog.get(1).path("id").asText();
        String t3 = catalog.get(2).path("id").asText();

        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(t1)))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(t2)))
                .andExpect(status().isCreated());
        MvcResult add3 = mockMvc.perform(post("/api/rooms/{roomId}/queue", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"trackId": "%s"}
                                """.formatted(t3)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode upcoming = objectMapper.readTree(add3.getResponse().getContentAsString())
                .path("data").path("upcoming");
        String id1 = upcoming.get(0).path("id").asText();
        String id2 = upcoming.get(1).path("id").asText();
        String id3 = upcoming.get(2).path("id").asText();

        // Listener cannot reorder queue
        mockMvc.perform(patch("/api/rooms/{roomId}/queue/reorder", roomId)
                        .header("Authorization", "Bearer " + listenerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemIds": ["%s", "%s", "%s"]}
                                """.formatted(id3, id1, id2)))
                .andExpect(status().isForbidden());

        // Host reorders [id3, id1, id2]
        mockMvc.perform(patch("/api/rooms/{roomId}/queue/reorder", roomId)
                        .header("Authorization", "Bearer " + hostToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemIds": ["%s", "%s", "%s"]}
                                """.formatted(id3, id1, id2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upcoming[0].id").value(id3))
                .andExpect(jsonPath("$.data.upcoming[1].id").value(id1))
                .andExpect(jsonPath("$.data.upcoming[2].id").value(id2));

        // Host advances queue -> id3 becomes PLAYING and PlaybackState updates
        mockMvc.perform(post("/api/rooms/{roomId}/queue/advance", roomId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentItem.id").value(id3))
                .andExpect(jsonPath("$.data.currentItem.status").value("PLAYING"))
                .andExpect(jsonPath("$.data.totalUpcomingCount").value(2));

        // PlaybackState reflects track 3 playing at 0.0
        mockMvc.perform(get("/api/rooms/{roomId}/playback", roomId)
                        .header("Authorization", "Bearer " + listenerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackId").value(t3))
                .andExpect(jsonPath("$.data.playbackStatus").value("PLAYING"));

        // Removing the currently PLAYING item is blocked
        mockMvc.perform(delete("/api/rooms/{roomId}/queue/{itemId}", roomId, id3)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CANNOT_REMOVE_PLAYING_TRACK"));
    }

    @Test
    void shouldUploadAudioTrackStreamWithRangeHeadersAndRejectInvalidFiles() throws Exception {
        String hostToken = createSession("Upload Host");
        JsonNode room = createRoom(hostToken, "Upload Room");
        String roomId = room.path("id").asText();

        MockMultipartFile invalidFile = new MockMultipartFile(
                "file",
                "script.txt",
                "text/plain",
                "not audio".getBytes()
        );
        mockMvc.perform(multipart("/api/rooms/{roomId}/queue/upload", roomId)
                        .file(invalidFile)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("UNSUPPORTED_AUDIO_FORMAT"));

        byte[] fakeMp3Bytes = "ID3-MOCK-AUDIO-PAYLOAD-0123456789".getBytes();
        MockMultipartFile mp3File = new MockMultipartFile(
                "file",
                "my-favorite-song.mp3",
                "audio/mpeg",
                fakeMp3Bytes
        );

        MvcResult uploadRes = mockMvc.perform(multipart("/api/rooms/{roomId}/queue/upload", roomId)
                        .file(mp3File)
                        .param("title", "Custom Sunset Mix")
                        .param("artist", "DJ User")
                        .param("durationSeconds", "215")
                        .param("autoQueue", "true")
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.track.title").value("Custom Sunset Mix"))
                .andExpect(jsonPath("$.data.track.artist").value("DJ User"))
                .andExpect(jsonPath("$.data.queue.totalUpcomingCount").value(1))
                .andReturn();

        String audioUrl = objectMapper.readTree(uploadRes.getResponse().getContentAsString())
                .path("data").path("track").path("audioUrl").asText();
        assertThat(audioUrl).startsWith("/api/media/");

        // Full stream returns 200 with Accept-Ranges
        mockMvc.perform(get(audioUrl))
                .andExpect(status().isOk())
                .andExpect(header().string("Accept-Ranges", "bytes"));

        // Partial Range stream returns 206 Partial Content for synchronized seeking
        mockMvc.perform(get(audioUrl).header("Range", "bytes=0-9"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Accept-Ranges", "bytes"));

        // Host advances queue to play uploaded track
        mockMvc.perform(post("/api/rooms/{roomId}/queue/advance", roomId)
                        .header("Authorization", "Bearer " + hostToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentItem.track.audioUrl").value(audioUrl));
    }
}
