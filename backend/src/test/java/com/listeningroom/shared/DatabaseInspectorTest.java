package com.listeningroom.shared;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DatabaseInspectorTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String sessionToken(String name, String adminKey) throws Exception {
        String body = adminKey == null
                ? """
                  {"displayName": "%s"}
                  """.formatted(name)
                : """
                  {"displayName": "%s", "adminKey": "%s"}
                  """.formatted(name, adminKey);
        MvcResult result = mockMvc.perform(post("/api/auth/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("token").asText();
    }

    @Test
    void shouldRestrictDatabaseInspectorToAdminsOutsideLocalProfileAndValidateTables() throws Exception {
        String userToken = sessionToken("Regular User", null);
        String adminToken = sessionToken("Admin User", "test-admin-key");

        mockMvc.perform(get("/api/admin/tables")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ADMIN_REQUIRED"));

        mockMvc.perform(get("/api/admin/tables")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.databaseProduct").isNotEmpty())
                .andExpect(jsonPath("$.data.tables").isArray());

        mockMvc.perform(get("/api/admin/tables/tracks")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tableName").value("tracks"));

        mockMvc.perform(get("/api/admin/tables/nonexistent_table")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_TABLE"));
    }
}
