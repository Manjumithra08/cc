package com.campusconnect;

import com.campusconnect.domain.Student;
import com.campusconnect.repository.StudentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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
class RecommendationFallbackTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void fallsBackToMostWishlistedThenNewestWhenMlServiceIsUnavailable() throws Exception {
        String adminToken = adminToken();
        String studentAToken = registerAndLogin("fallback.a@campus.edu", "FB-A");
        String studentBToken = registerAndLogin("fallback.b@campus.edu", "FB-B");

        int categoryId = createCategory(adminToken, "Hostel Essentials");
        int popularId = createProduct(adminToken, "Study Lamp", categoryId, "650.00");
        int secondId = createProduct(adminToken, "Extension Board", categoryId, "480.00");
        int newestId = createProduct(adminToken, "Bucket", categoryId, "150.00");

        mockMvc.perform(post("/api/wishlist/" + popularId)
                        .header("Authorization", "Bearer " + studentAToken))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/wishlist/" + popularId)
                        .header("Authorization", "Bearer " + studentBToken))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + studentAToken)
                        .param("topK", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("popular-fallback"))
                .andExpect(jsonPath("$.products.length()").value(2))
                .andExpect(jsonPath("$.products[0].id").value(popularId))
                .andExpect(jsonPath("$.message").value(
                        "Recommendation service unavailable; showing popular CampusConnect products instead"));

        MvcResult all = mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + studentAToken)
                        .param("topK", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("popular-fallback"))
                .andExpect(jsonPath("$.products[0].id").value(popularId))
                .andReturn();
        String body = all.getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(body)
                .contains("\"id\":" + secondId)
                .contains("\"id\":" + newestId);
    }

    private String adminToken() throws Exception {
        Student admin = new Student();
        admin.setFullName("Admin");
        admin.setCollegeEmail("admin.fallback@campus.edu");
        admin.setRollNumber("ADMIN-FB");
        admin.setCollegeName("Test College");
        admin.setPasswordHash(passwordEncoder.encode("adminpass123"));
        studentRepository.save(admin);
        return login("admin.fallback@campus.edu", "adminpass123");
    }

    private String registerAndLogin(String email, String rollNumber) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Fallback Student\",\"collegeEmail\":\"" + email
                                + "\",\"rollNumber\":\"" + rollNumber
                                + "\",\"collegeName\":\"Test College\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated());
        return login(email, "secret123");
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"collegeEmail\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private int createCategory(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryName\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private int createProduct(String token, String name, int categoryId, String price) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productName\":\"" + name + "\",\"price\":" + price
                                + ",\"condition\":\"New\",\"categoryId\":" + categoryId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }
}
