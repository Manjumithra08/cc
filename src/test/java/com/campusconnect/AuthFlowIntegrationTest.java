package com.campusconnect;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registerReturnsJwtAndLoginWorks() throws Exception {
        String collegeEmail = "alice@campus.edu";

        MvcResult registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Alice Kumar","collegeEmail":"alice@campus.edu","rollNumber":"CSE-101","collegeName":"Test College","password":"secret123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.student.id").isNumber())
                .andExpect(jsonPath("$.student.collegeEmail").value(collegeEmail))
                .andExpect(jsonPath("$.student.role").value("STUDENT"))
                .andExpect(jsonPath("$.student.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.student.fullName").value("Alice Kumar"))
                .andReturn();

        String token = objectMapper.readTree(registered.getResponse().getContentAsString())
                .get("token").asText();

        // Duplicate registration (case-insensitive college email) is rejected with 409.
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Alice Again","collegeEmail":"ALICE@campus.edu","rollNumber":"CSE-102","collegeName":"Test College","password":"another123"}
                                """))
                .andExpect(status().isConflict());

        // Duplicate roll number is rejected with 409.
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Other Student","collegeEmail":"other@campus.edu","rollNumber":"CSE-101","collegeName":"Test College","password":"another123"}
                                """))
                .andExpect(status().isConflict());

        // Login with correct credentials issues a JWT.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"collegeEmail":"alice@campus.edu","password":"secret123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());

        // Wrong password is rejected.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"collegeEmail":"alice@campus.edu","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized());

        // Protected endpoint works with the JWT.
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeEmail").value(collegeEmail))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.rollNumber").value("CSE-101"))
                .andExpect(jsonPath("$.collegeName").value("Test College"));

        // Protected endpoint rejects missing or malformed tokens.
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void configuredAdminCollegeEmailGetsAdminRoleAndCanManageCategories() throws Exception {
        MvcResult registered = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Alice Admin","collegeEmail":"admin.auth@campus.edu","rollNumber":"ADM1","collegeName":"Test College","password":"secret123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.student.role").value("ADMIN"))
                .andExpect(jsonPath("$.student.collegeEmail").value("admin.auth@campus.edu"))
                .andExpect(jsonPath("$.student.rollNumber").value("ADM1"))
                .andReturn();
        String adminToken = objectMapper.readTree(registered.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryName":"Admin Config Category"}
                                """))
                .andExpect(status().isCreated());

        // A normal student remains STUDENT and is forbidden from category management.
        String studentToken = objectMapper.readTree(mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Plain Student","collegeEmail":"plain@campus.edu","rollNumber":"STU-1","collegeName":"Test College","password":"secret123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.student.role").value("STUDENT"))
                .andReturn().getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryName":"Student Forbidden Category"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidRegistrationPayloadReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"","collegeEmail":"not-an-email","rollNumber":"","collegeName":"","password":"123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.collegeEmail").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.password").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.fullName").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.rollNumber").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors.collegeName").isNotEmpty());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
