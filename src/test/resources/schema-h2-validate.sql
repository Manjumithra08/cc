-- Test-only schema mirroring the EXISTING MySQL tables, used to prove Hibernate can boot
-- with ddl-auto=validate against the real students layout (student_id, full_name,
-- college_email, roll_number, college_name, password_hash, created_at — no email/role).
CREATE TABLE IF NOT EXISTS students (
    student_id    BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(150) NOT NULL,
    college_email VARCHAR(190) NOT NULL,
    roll_number   VARCHAR(50),
    college_name  VARCHAR(200),
    password_hash VARCHAR(255) NOT NULL,
    created_at    DATETIME(6),
    CONSTRAINT uk_students_college_email UNIQUE (college_email)
);

CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500),
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS products (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2000),
    price       DECIMAL(12, 2) NOT NULL,
    image_url   VARCHAR(500),
    stock       INT           NOT NULL,
    category_id BIGINT,
    student_id  BIGINT        NOT NULL,
    created_at  DATETIME(6),
    updated_at  DATETIME(6),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT fk_products_student FOREIGN KEY (student_id) REFERENCES students (student_id)
);

CREATE TABLE IF NOT EXISTS wishlists (
    id         BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    created_at DATETIME(6),
    CONSTRAINT uk_wishlists_student_product UNIQUE (student_id, product_id),
    CONSTRAINT fk_wishlists_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_wishlists_product FOREIGN KEY (product_id) REFERENCES products (id)
);
