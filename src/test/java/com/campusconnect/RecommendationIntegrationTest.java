package com.campusconnect;

import com.campusconnect.domain.Student;
import com.campusconnect.repository.StudentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the FastAPI ML recommendation integration against a real local HTTP server
 * that mimics the FastAPI contract: GET /recommend/{studentId}?top_k=N.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecommendationIntegrationTest {

    private static HttpServer mlServer;
    private static final AtomicInteger RECOMMENDED_PRODUCT_ID = new AtomicInteger(-1);
    private static final AtomicReference<String> LAST_REQUEST_URI = new AtomicReference<>("");
    private static final AtomicReference<String> LAST_REQUEST_PATH = new AtomicReference<>("");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeAll
    static void startMlStub() throws IOException {
        mlServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mlServer.createContext("/recommend", (HttpExchange exchange) -> {
            LAST_REQUEST_URI.set(exchange.getRequestURI().toString());
            LAST_REQUEST_PATH.set(exchange.getRequestURI().getPath());
            int productId = RECOMMENDED_PRODUCT_ID.get();
            String body = "{\"student_id\":1,\"model_version\":\"svd-v1\",\"recommendations\":["
                    + "{\"product_id\":" + productId + ",\"score\":0.93},"
                    + "{\"product_id\":999999,\"score\":0.42}]}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        mlServer.start();
    }

    @AfterAll
    static void stopMlStub() {
        if (mlServer != null) {
            mlServer.stop(0);
        }
    }

    @DynamicPropertySource
    static void recommendationProperties(DynamicPropertyRegistry registry) {
        registry.add("campusconnect.recommendations.base-url",
                () -> "http://127.0.0.1:" + mlServer.getAddress().getPort());
    }

    @Test
    void recommendationsUseFastApiMlServiceAndPreserveItsOrder() throws Exception {
        String adminToken = adminToken();
        String studentToken = registerAndLogin("ml.student@campus.edu", "ML-1");

        int categoryId = createCategory(adminToken, "Cycles");
        int productId = createProduct(adminToken, "City Cycle", categoryId, "4500.00");
        RECOMMENDED_PRODUCT_ID.set(productId);

        MvcResult result = mockMvc.perform(get("/api/recommendations")
                        .header("Authorization", "Bearer " + studentToken)
                        .param("topK", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("fastapi-ml"))
                .andExpect(jsonPath("$.products.length()").value(1))
                .andExpect(jsonPath("$.products[0].id").value(productId))
                .andExpect(jsonPath("$.products[0].name").value("City Cycle"))
                .andReturn();

        assertThat(LAST_REQUEST_PATH.get()).matches("/recommend/\\d+");
        assertThat(LAST_REQUEST_URI.get()).contains("top_k=3");
        assertThat(result.getResponse().getContentAsString()).contains("svd-v1");
    }

    private String adminToken() throws Exception {
        Student admin = new Student();
        admin.setFullName("Admin");
        admin.setCollegeEmail("admin.rec@campus.edu");
        admin.setRollNumber("ADMIN-REC");
        admin.setCollegeName("Test College");
        admin.setPasswordHash(passwordEncoder.encode("adminpass123"));
        studentRepository.save(admin);
        return login("admin.rec@campus.edu", "adminpass123");
    }

    private String registerAndLogin(String email, String rollNumber) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Rec Student\",\"collegeEmail\":\"" + email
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
