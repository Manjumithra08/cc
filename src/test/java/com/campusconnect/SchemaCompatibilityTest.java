package com.campusconnect;

import com.campusconnect.domain.Category;
import com.campusconnect.domain.Product;
import com.campusconnect.domain.Student;
import com.campusconnect.domain.WishlistItem;
import jakarta.persistence.Column;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves (a) the default Hibernate setting in application.yml is validate and
 * (b) Hibernate boots with ddl-auto=validate against the exact verified MySQL layout
 * for students, categories, products and wishlists without altering any table.
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:schema-h2-validate.sql"
})
@ActiveProfiles("test")
class SchemaCompatibilityTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void contextBootsWithValidateAgainstTheVerifiedSchema() {
        assertThat(entityManagerFactory).isNotNull();
        assertThat(entityManagerFactory.isOpen()).isTrue();
    }

    @Test
    void defaultDdlAutoInApplicationYmlIsValidateEvenWithoutEnvVar() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("application.yml")) {
            assertThat(in).isNotNull();
            String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            Matcher matcher = Pattern.compile("(?m)^\\s*ddl-auto:\\s*(\\S+)\\s*$").matcher(yaml);
            assertThat(matcher.find()).isTrue();
            assertThat(matcher.group(1)).isEqualTo("${JPA_DDL_AUTO:validate}");
            assertThat(yaml).doesNotContain("JPA_DDL_AUTO:update");
        }
    }

    @Test
    void entitiesMapExactlyTheVerifiedTablesAndColumns() {
        assertThat(Student.class.getAnnotation(Table.class).name()).isEqualTo("students");
        assertThat(columnNames(Student.class))
                .containsExactlyInAnyOrder("student_id", "full_name", "college_email",
                        "roll_number", "college_name", "password_hash", "created_at");

        assertThat(Category.class.getAnnotation(Table.class).name()).isEqualTo("categories");
        assertThat(columnNames(Category.class))
                .containsExactlyInAnyOrder("category_id", "category_name");

        assertThat(Product.class.getAnnotation(Table.class).name()).isEqualTo("products");
        assertThat(columnNames(Product.class))
                .containsExactlyInAnyOrder("product_id", "seller_id", "category_id", "product_name",
                        "description", "price", "product_condition", "image_path", "created_at");

        assertThat(WishlistItem.class.getAnnotation(Table.class).name()).isEqualTo("wishlists");
        assertThat(columnNames(WishlistItem.class))
                .containsExactlyInAnyOrder("wishlist_id", "student_id", "product_id", "created_at");
    }

    @Test
    void idTypesAndColumnConstraintsMatchVerifiedSchema() throws Exception {
        assertThat(Student.class.getDeclaredField("id").getType()).isEqualTo(Integer.class);
        assertThat(Category.class.getDeclaredField("id").getType()).isEqualTo(Integer.class);
        assertThat(Product.class.getDeclaredField("id").getType()).isEqualTo(Integer.class);
        assertThat(WishlistItem.class.getDeclaredField("id").getType()).isEqualTo(Integer.class);

        assertThat(Student.class.getDeclaredField("fullName").getAnnotation(Column.class).length()).isEqualTo(100);
        assertThat(Student.class.getDeclaredField("collegeEmail").getAnnotation(Column.class).length()).isEqualTo(255);
        assertThat(Student.class.getDeclaredField("rollNumber").getAnnotation(Column.class).length()).isEqualTo(50);
        assertThat(Student.class.getDeclaredField("collegeName").getAnnotation(Column.class).length()).isEqualTo(150);
        assertThat(Student.class.getDeclaredField("passwordHash").getAnnotation(Column.class).length()).isEqualTo(255);

        assertThat(Category.class.getDeclaredField("name").getAnnotation(Column.class).length()).isEqualTo(100);
        assertThat(Product.class.getDeclaredField("name").getAnnotation(Column.class).length()).isEqualTo(150);
        assertThat(Product.class.getDeclaredField("imagePath").getAnnotation(Column.class).length()).isEqualTo(500);
        assertThat(Product.class.getDeclaredField("price").getAnnotation(Column.class).precision()).isEqualTo(10);
        assertThat(Product.class.getDeclaredField("price").getAnnotation(Column.class).scale()).isEqualTo(2);
    }

    private static Set<String> columnNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            Column column = field.getAnnotation(Column.class);
            if (column != null) {
                names.add(column.name());
                continue;
            }
            JoinColumn joinColumn = field.getAnnotation(JoinColumn.class);
            if (joinColumn != null) {
                names.add(joinColumn.name());
            }
        }
        return new TreeSet<>(names);
    }
}
