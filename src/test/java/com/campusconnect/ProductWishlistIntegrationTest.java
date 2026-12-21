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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductWishlistIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void auth_securityIsEnforcedOnPublicAndProtectedRoutes() throws Exception {
        mockMvc.perform(get("/api/products")).andExpect(status().isOk());
        mockMvc.perform(get("/api/categories")).andExpect(status().isOk());
        mockMvc.perform(get("/api/wishlist")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/recommendations")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Laptop Stand", 1, "1200.00", "New", null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void catalogSearchCreateUpdateDeleteAndWishlistEndToEnd() throws Exception {
        String ownerToken = register("Owner Student", "owner@campus.edu", "R-OWNER");
        String otherToken = register("Other Student", "other@campus.edu", "R-OTHER");
        String adminToken = login(createAdmin("admin@campus.edu"));

        mockMvc.perform(auth(post("/api/categories"), ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryName\":\"Forbidden\"}"))
                .andExpect(status().isForbidden());

        int categoryId = createCategory(adminToken, "Books");
        int stationeryId = createCategory(adminToken, "College stationery");
        int emptyCategoryId = createCategory(adminToken, "Empty draft");

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + categoryId + ")].name").value("Books"))
                .andExpect(jsonPath("$[?(@.id == " + emptyCategoryId + ")].productCount").value(0));

        int bookId = createProduct(ownerToken, "Data Structures Textbook", categoryId,
                "450.50", "New", "Second-year algorithms textbook");
        createProduct(ownerToken, "Graphic Calculator", stationeryId,
                "1950.00", "Used", "For engineering exams");

        mockMvc.perform(get("/api/products/" + bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Data Structures Textbook"))
                .andExpect(jsonPath("$.condition").value("New"))
                .andExpect(jsonPath("$.category.id").value(categoryId))
                .andExpect(jsonPath("$.sellerId").isNumber())
                .andExpect(jsonPath("$.sellerName").value("Owner Student"));

        mockMvc.perform(get("/api/products").param("q", "ALGORITHMS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bookId));

        mockMvc.perform(get("/api/products").param("categoryId", String.valueOf(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bookId));

        mockMvc.perform(get("/api/products").param("minPrice", "1000").param("maxPrice", "2000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Graphic Calculator"));

        mockMvc.perform(get("/api/products").param("q", "calculator").param("maxPrice", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/products").param("sortBy", "price").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Data Structures Textbook"))
                .andExpect(jsonPath("$.content[1].name").value("Graphic Calculator"));

        mockMvc.perform(auth(get("/api/products/mine"), ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(auth(get("/api/products/mine"), otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(auth(put("/api/products/" + bookId), otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Hijacked title", categoryId, "1.00", "Used", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(auth(delete("/api/products/" + bookId), otherToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(auth(put("/api/products/" + bookId), ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Data Structures Textbook 2nd Edition", categoryId,
                                "399.99", "Used", "Updated")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Data Structures Textbook 2nd Edition"))
                .andExpect(jsonPath("$.price").value(399.99))
                .andExpect(jsonPath("$.condition").value("Used"));

        mockMvc.perform(auth(delete("/api/categories/" + categoryId), adminToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(auth(post("/api/wishlist/" + bookId), otherToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.id").value(bookId));
        mockMvc.perform(auth(post("/api/wishlist/" + bookId), otherToken))
                .andExpect(status().isConflict());
        mockMvc.perform(auth(get("/api/wishlist"), otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].product.name").value("Data Structures Textbook 2nd Edition"));
        mockMvc.perform(auth(get("/api/wishlist/count"), otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
        mockMvc.perform(auth(post("/api/wishlist/999999"), otherToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(post("/api/wishlist/" + bookId), ownerToken)).andExpect(status().isCreated());
        mockMvc.perform(auth(delete("/api/products/" + bookId), ownerToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/products/" + bookId))
                .andExpect(status().isNotFound());
        mockMvc.perform(auth(get("/api/wishlist"), otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(auth(delete("/api/wishlist/" + bookId), otherToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(auth(delete("/api/categories/" + emptyCategoryId), adminToken))
                .andExpect(status().isNoContent());
    }

    private String register(String name, String email, String rollNumber) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"collegeEmail\":\"" + email
                                + "\",\"rollNumber\":\"" + rollNumber
                                + "\",\"collegeName\":\"Test College\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Student createAdmin(String email) {
        Student admin = new Student();
        admin.setFullName("Campus Admin");
        admin.setCollegeEmail(email);
        admin.setRollNumber("ADMIN-" + Math.abs(email.hashCode()));
        admin.setCollegeName("Test College");
        admin.setPasswordHash(passwordEncoder.encode("adminpass123"));
        return studentRepository.save(admin);
    }

    private String login(Student student) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"collegeEmail\":\"" + student.getCollegeEmail()
                                + "\",\"password\":\"adminpass123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private int createCategory(String adminToken, String name) throws Exception {
        MvcResult result = mockMvc.perform(auth(post("/api/categories"), adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryName\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private int createProduct(String token, String name, int categoryId, String price,
                              String condition, String description) throws Exception {
        MvcResult result = mockMvc.perform(auth(post("/api/products"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, categoryId, price, condition, description)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private static String productJson(String name, int categoryId, String price,
                                      String condition, String description) {
        String desc = description == null ? "" : ",\"description\":\"" + description + "\"";
        return "{\"productName\":\"" + name + "\",\"price\":" + price
                + ",\"condition\":\"" + condition + "\",\"categoryId\":" + categoryId + desc + "}";
    }
}
