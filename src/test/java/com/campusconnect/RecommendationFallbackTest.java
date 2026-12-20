package com.campusconnect;

import com.campusconnect.domain.Role;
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

/**
 * The test profile points the recommendation client at a closed port (127.0.0.1:65534),
 * so this verifies the graceful popular-products fallback when the FastAPI service is down.
 */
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
        String studentAToken = registerAndLogin("fallback.a@campus.edu");
        String studentBToken = registerAndLogin("fallback.b@campus.edu");

        long categoryId = createCategory(adminToken, "Hostel Essentials", "Lamps, buckets, extension boards");
        long popularId = createProduct(adminToken, "Study Lamp", categoryId, 650.00, 5);
        long secondId = createProduct(adminToken, "Extension Board", categoryId, 480.00, 5);
        long newestId = createProduct(adminToken, "Bucket", categoryId, 150.00, 5);

        // Two students wishlist the same lamp -> it is the most popular product.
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

        // With topK covering the whole catalog, most wanted comes first and the rest follow.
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

    // ---------- helpers ----------

    private String adminToken() throws Exception {
        Student admin = new Student();
        admin.setFullName("Admin");
        admin.setCollegeEmail("admin.fallback@campus.edu");
        admin.setPasswordHash(passwordEncoder.encode("adminpass123"));
        studentRepository.save(admin);
        return login("admin.fallback@campus.edu", "adminpass123");
    }

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Fallback Student\",\"collegeEmail\":\"" + email + "\",\"password\":\"secret123\"}"))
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

    private long createCategory(String token, String name, String description) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"description\":\"" + description + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createProduct(String token, String name, long categoryId, double price, int stock) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"price\":" + price + ",\"stock\":" + stock
                                + ",\"categoryId\":" + categoryId + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
