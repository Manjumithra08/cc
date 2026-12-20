package com.campusconnect;

import com.campusconnect.domain.Role;
import com.campusconnect.domain.Student;
import com.campusconnect.repository.StudentRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
                        .content(productJson("Laptop Stand", 1, 1200.00, 5, null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void catalogSearchCreateUpdateDeleteAndWishlistEndToEnd() throws Exception {
        String ownerToken = register("Owner Student", "owner@campus.edu");
        String otherToken = register("Other Student", "other@campus.edu");
        String adminToken = login(createAdmin("admin@campus.edu"));

        // Non-admin students cannot manage categories.
        mockMvc.perform(auth(post("/api/categories"), ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Forbidden\"}"))
                .andExpect(status().isForbidden());

        long categoryId = createCategory(adminToken, "Books", "Course books and novels");
        long stationeryId = createCategory(adminToken, "College stationery", "Notebooks and calculators");
        long emptyCategoryId = createCategory(adminToken, "Empty draft", "Placeholder category to delete");

        // Categories are public and include product counts.
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + categoryId + ")].name").value("Books"))
                .andExpect(jsonPath("$[?(@.id == " + emptyCategoryId + ")].productCount").value(0));

        // Create two products as the owner.
        long bookId = createProduct(ownerToken, "Data Structures Textbook", categoryId, 450.50, 3,
                "Second-year algorithms textbook");
        createProduct(ownerToken, "Graphic Calculator", stationeryId, 1950.00, 4, "For engineering exams");

        // Public product detail.
        mockMvc.perform(get("/api/products/" + bookId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Data Structures Textbook"))
                .andExpect(jsonPath("$.category.id").value(categoryId))
                .andExpect(jsonPath("$.ownerName").value("Owner Student"));

        // Keyword search matches name and description, case-insensitive.
        mockMvc.perform(get("/api/products").param("q", "ALGORITHMS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bookId));

        // Category filter.
        mockMvc.perform(get("/api/products").param("categoryId", String.valueOf(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bookId));

        // Price range filter (includes only the expensive calculator).
        mockMvc.perform(get("/api/products").param("minPrice", "1000").param("maxPrice", "2000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Graphic Calculator"));

        // Combined keyword + price filter with no match.
        mockMvc.perform(get("/api/products").param("q", "calculator").param("maxPrice", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Sort by price ascending.
        mockMvc.perform(get("/api/products").param("sortBy", "price").param("direction", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Data Structures Textbook"))
                .andExpect(jsonPath("$.content[1].name").value("Graphic Calculator"));

        // /mine returns only the owner's products.
        mockMvc.perform(auth(get("/api/products/mine"), ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(auth(get("/api/products/mine"), otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Another student cannot update or delete the product.
        mockMvc.perform(auth(put("/api/products/" + bookId), otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Hijacked title", categoryId, 1.00, 1, null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(auth(delete("/api/products/" + bookId), otherToken))
                .andExpect(status().isForbidden());

        // Owner can update.
        mockMvc.perform(auth(put("/api/products/" + bookId), ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Data Structures Textbook 2nd Edition", categoryId, 399.99, 2, "Updated")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Data Structures Textbook 2nd Edition"))
                .andExpect(jsonPath("$.price").value(399.99));

        // Category with products cannot be deleted.
        mockMvc.perform(auth(delete("/api/categories/" + categoryId), adminToken))
                .andExpect(status().isBadRequest());

        // Wishlist lifecycle for the other student.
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

        // Deleting a product also removes it from wishlists.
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

        // Empty category can now be removed by an admin.
        mockMvc.perform(auth(delete("/api/categories/" + emptyCategoryId), adminToken))
                .andExpect(status().isNoContent());
    }

    // ---------- helpers ----------

    private String register(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"collegeEmail\":\"" + email + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private Student createAdmin(String email) {
        Student admin = new Student();
        admin.setFullName("Campus Admin");
        admin.setCollegeEmail(email);
        admin.setPasswordHash(passwordEncoder.encode("adminpass123"));
        return studentRepository.save(admin);
    }

    private String login(Student student) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"collegeEmail\":\"" + student.getCollegeEmail() + "\",\"password\":\"adminpass123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    private long createCategory(String adminToken, String name, String description) throws Exception {
        MvcResult result = mockMvc.perform(auth(post("/api/categories"), adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + name + "\",\"description\":\"" + description + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long createProduct(String token, String name, long categoryId, double price, int stock, String description)
            throws Exception {
        MvcResult result = mockMvc.perform(auth(post("/api/products"), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, categoryId, price, stock, description)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }

    private static String productJson(String name, long categoryId, double price, int stock, String description) {
        String desc = description == null ? "" : ",\"description\":\"" + description + "\"";
        return "{\"fullName\":\"" + name + "\",\"price\":" + price + ",\"stock\":" + stock
                + desc + ",\"categoryId\":" + categoryId + "}";
    }
}
