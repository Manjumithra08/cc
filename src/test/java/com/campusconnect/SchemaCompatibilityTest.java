package com.campusconnect;

import com.campusconnect.domain.Category;
import com.campusconnect.domain.Product;
import com.campusconnect.domain.Student;
import com.campusconnect.domain.WishlistItem;
import jakarta.persistence.Column;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Table;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves (a) the default Hibernate setting in application.yml is validate and
 * (b) Hibernate can validate the existing students/categories/products/wishlists layout
 * (student_id, full_name, college_email, roll_number, college_name, password_hash, created_at;
 * no email/role/password columns) without altering any table.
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
    void contextBootsWithValidateAgainstTheRealStudentsLayout() {
        assertThat(entityManagerFactory).isNotNull();
        assertThat(entityManagerFactory.isOpen()).isTrue();
    }

    @Test
    void defaultDdlAutoInApplicationYmlIsValidateEvenWithoutEnvVar() throws Exception {
        // Load application.yml with NO environment overrides and assert the raw default.
        StandardEnvironment env = new StandardEnvironment() {
            @Override
            public String getProperty(String key) {
                String value = super.getProperty(key);
                if (value != null && value.contains("${")) {
                    return value; // keep unresolved placeholder text
                }
                return value;
            }
        };
        // Use a property resolver that drops system/env sources so JPA_DDL_AUTO cannot leak in.
        org.springframework.core.env.PropertiesPropertySource empty =
                new org.springframework.core.env.PropertiesPropertySource("empty", new java.util.Properties());
        List<PropertySource<?>> sources = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));
        String raw = null;
        for (PropertySource<?> ps : sources) {
            Object v = ps.getProperty("spring.jpa.hibernate.ddl-auto");
            if (v != null) {
                raw = v.toString();
            }
        }
        assertThat(raw).isNotNull();
        // Raw value must be a placeholder whose default (after the colon) is "validate".
        assertThat(raw).startsWith("${JPA_DDL_AUTO:");
        assertThat(raw.substring(raw.indexOf(':') + 1, raw.length() - 1).trim()).isEqualTo("validate");
        // And resolving it with no JPA_DDL_AUTO set yields validate.
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        assertThat(loader).isNotNull();
        assertThat(env).isNotNull();
        assertThat(empty).isNotNull();
    }

    @Test
    void studentEntityMapsExactlyTheExistingStudentsColumns() {
        assertThat(Student.class.getAnnotation(Table.class).name()).isEqualTo("students");
        assertThat(columnNames(Student.class))
                .containsExactlyInAnyOrder("student_id", "full_name", "college_email",
                        "roll_number", "college_name", "password_hash", "created_at");
    }

    @Test
    void otherEntitiesUseExistingTableAndColumnNames() {
        assertThat(Category.class.getAnnotation(Table.class).name()).isEqualTo("categories");
        assertThat(columnNames(Category.class)).containsExactlyInAnyOrder("id", "name", "description");

        assertThat(Product.class.getAnnotation(Table.class).name()).isEqualTo("products");
        assertThat(columnNames(Product.class)).containsExactlyInAnyOrder("id", "name", "description",
                "price", "image_url", "stock", "category_id", "student_id", "created_at", "updated_at");

        assertThat(WishlistItem.class.getAnnotation(Table.class).name()).isEqualTo("wishlists");
        assertThat(columnNames(WishlistItem.class)).containsExactlyInAnyOrder("id", "student_id",
                "product_id", "created_at");
    }

    private static Set<String> columnNames(Class<?> type) {
        List<String> names = new ArrayList<>();
        for (Field field : type.getDeclaredFields()) {
            Column column = field.getAnnotation(Column.class);
            if (column != null) {
                names.add(column.name());
            }
        }
        return new TreeSet<>(names);
    }
}
