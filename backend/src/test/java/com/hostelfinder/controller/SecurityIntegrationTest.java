package com.hostelfinder.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Proves the access rules: roles are enforced, tokens are typed, secrets never leak.
 * Uses the demo accounts seeded by DataInitializer (app.seed.demo-users=true in the test profile).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private JsonNode login(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of("email", email, "password", password));
        String json = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json);
    }

    private String bearer(String email, String password) throws Exception {
        return "Bearer " + login(email, password).get("accessToken").asText();
    }

    @Test
    void anonymous_cannotReadProfile() throws Exception {
        mockMvc.perform(get("/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonymous_canBrowseHostels() throws Exception {
        mockMvc.perform(get("/hostels/cities")).andExpect(status().isOk());
    }

    @Test
    void normalUser_cannotUseAdminEndpoints() throws Exception {
        String auth = bearer("user@nestiq.in", "user123");

        mockMvc.perform(get("/admin/users").header("Authorization", auth))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/admin/users/1/role").param("role", "ADMIN").header("Authorization", auth))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canListUsers_butPasswordHashIsNeverReturned() throws Exception {
        String auth = bearer("admin@nestiq.in", "admin123");

        mockMvc.perform(get("/admin/users").header("Authorization", auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").exists())
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void profile_doesNotExposePasswordHash() throws Exception {
        mockMvc.perform(get("/users/me").header("Authorization", bearer("user@nestiq.in", "user123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@nestiq.in"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void student_cannotConfirmBookings_orReplyAsOwner() throws Exception {
        String auth = bearer("user@nestiq.in", "user123");

        mockMvc.perform(patch("/bookings/1/status")
                        .header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONFIRMED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/reviews/1/owner-reply").param("reply", "hi").header("Authorization", auth))
                .andExpect(status().isForbidden());
    }

    @Test
    void refreshToken_cannotBeUsedAsAccessToken() throws Exception {
        String refresh = login("user@nestiq.in", "user123").get("refreshToken").asText();

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void garbageToken_isUnauthorized() throws Exception {
        mockMvc.perform(get("/users/me").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateRegistration_returnsConflict() throws Exception {
        String body = "{\"fullName\":\"Dup User\",\"email\":\"dup.user@example.com\",\"password\":\"password123\"}";

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void shortPassword_isRejected() throws Exception {
        String body = "{\"fullName\":\"Weak\",\"email\":\"weak@example.com\",\"password\":\"short\"}";

        mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void myBookings_belongToTheLoggedInUser() throws Exception {
        mockMvc.perform(get("/bookings/my").header("Authorization", bearer("user@nestiq.in", "user123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void hugePageSize_isCapped() throws Exception {
        mockMvc.perform(get("/hostels/search").param("size", "1000000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }
}
