package com.apisentinel.api_sentinel.controller;

import com.apisentinel.api_sentinel.entity.RoleName;
import com.apisentinel.api_sentinel.entity.User;
import com.apisentinel.api_sentinel.monitoring.UrlSafetyValidator;
import com.apisentinel.api_sentinel.repository.UserRepository;
import com.apisentinel.api_sentinel.security.SentinelUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.InetAddress;
import java.net.URI;
import java.util.EnumSet;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityAndCrudIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private UrlSafetyValidator urlSafetyValidator;

    private SentinelUserDetails alice;
    private SentinelUserDetails bob;
    private SentinelUserDetails admin;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString();
        alice = new SentinelUserDetails(userRepository.save(new User(
                "alice-" + suffix + "@example.com", passwordEncoder.encode("StrongPass123!"), EnumSet.of(RoleName.USER))));
        bob = new SentinelUserDetails(userRepository.save(new User(
                "bob-" + suffix + "@example.com", passwordEncoder.encode("StrongPass123!"), EnumSet.of(RoleName.USER))));
        admin = new SentinelUserDetails(userRepository.save(new User(
                "admin-" + suffix + "@example.com", passwordEncoder.encode("StrongPass123!"), EnumSet.of(RoleName.ADMIN, RoleName.USER))));

        when(urlSafetyValidator.validate(anyString())).thenReturn(
                new UrlSafetyValidator.ValidatedTarget(URI.create("https://api.example.com/health"),
                        "api.example.com", 443, InetAddress.getByName("93.184.216.34"))
        );
    }

    @Test
    void unauthenticatedRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/apis"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidPayloadReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/apis")
                        .with(user(alice))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"url\":\"https://api.example.com\",\"httpMethod\":\"DELETE\",\"intervalSeconds\":1,\"timeoutMs\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.httpMethod").exists());
    }

    @Test
    void ownershipPreventsIdorAndArchiveHidesEndpoint() throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/apis")
                        .with(user(alice))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Alice Service",
                                  "url": "https://api.example.com/health",
                                  "httpMethod": "GET",
                                  "intervalSeconds": 60,
                                  "timeoutMs": 3000,
                                  "expectedStatusCodes": "200-299"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Alice Service"))
                .andReturn();

        String body = createResult.getResponse().getContentAsString();
        String idStr = body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // Bob cannot view or delete Alice's endpoint (404 avoids existence leak)
        mockMvc.perform(get("/api/apis/" + idStr).with(user(bob)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/apis/" + idStr).with(user(bob)).with(csrf()))
                .andExpect(status().isNotFound());

        // Admin CAN view Alice's endpoint
        mockMvc.perform(get("/api/apis/" + idStr).with(user(admin)))
                .andExpect(status().isOk());

        // Alice archives her endpoint
        mockMvc.perform(delete("/api/apis/" + idStr).with(user(alice)).with(csrf()))
                .andExpect(status().isNoContent());

        // Archived endpoint no longer returned
        mockMvc.perform(get("/api/apis/" + idStr).with(user(alice)))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/audit-events").with(user(alice)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/audit-events").with(user(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void actuatorHealthIsPublicAndSanitized() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
