-- CampusConnect reference schema (documentation only — NOT executed by the application).
-- The application NEVER drops, recreates, alters or truncates your existing database.
-- Hibernate runs with ddl-auto=validate by default, so at startup it only checks that the
-- existing tables match the entity mappings below. Compare against your real database with
-- `SHOW CREATE TABLE students; SHOW CREATE TABLE categories; SHOW CREATE TABLE products;
-- SHOW CREATE TABLE wishlists;` before starting the backend.
--
-- Column lengths/nullability/keys below are the mappings the entities expect. Where your real
-- table differs only in VARCHAR length, Hibernate validation normally still passes; if a
-- validation error names a column, adjust the @Column annotation or confirm your real DDL.
-- Types listed are the conventional MySQL types for these columns.

-- students: the REAL existing layout (no email column, no role column, no password column).
-- Login and student lookup use college_email. Admin status comes from the ADMIN_COLLEGE_EMAILS
-- environment variable, not from the database.
CREATE TABLE IF NOT EXISTS students (
    student_id    BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(150) NOT NULL,
    college_email VARCHAR(190) NOT NULL,
    roll_number   VARCHAR(50)  NULL,
    college_name  VARCHAR(200) NULL,
    password_hash VARCHAR(255) NOT NULL,          -- BCrypt hash ($2a$...)
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_students_college_email (college_email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- categories: entity maps (id, name, description) only. Match your existing table.
CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- products: entity maps (id, name, description, price, image_url, stock, category_id, student_id,
-- created_at, updated_at). Match your existing table and FK column names.
CREATE TABLE IF NOT EXISTS products (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2000) NULL,
    price       DECIMAL(12,2) NOT NULL,
    image_url   VARCHAR(500)  NULL,
    stock       INT           NOT NULL DEFAULT 0,
    category_id BIGINT        NULL,
    student_id  BIGINT        NULL,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT fk_products_student  FOREIGN KEY (student_id)  REFERENCES students (student_id),
    KEY idx_products_category (category_id),
    KEY idx_products_student (student_id),
    KEY idx_products_name (name),
    KEY idx_products_price (price)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- wishlists: entity maps (id, student_id, product_id, created_at) with UNIQUE(student_id, product_id).
CREATE TABLE IF NOT EXISTS wishlists (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT      NOT NULL,
    product_id BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_wishlists_student FOREIGN KEY (student_id) REFERENCES students (student_id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlists_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
    UNIQUE KEY uk_wishlists_student_product (student_id, product_id),
    KEY idx_wishlists_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- Notes (NO schema changes are required by the application; nothing below is run automatically):
-- 1. Admin users: set ADMIN_COLLEGE_EMAILS=you@campus.edu,another@campus.edu in the environment.
--    No UPDATE of a role column is used because the students table has no role column.
-- 2. Existing passwords must already be BCrypt hashes in students.password_hash for
--    /api/auth/login to accept them. The backend has no default-password backdoor.
-- 3. If a product row has a NULL student_id (e.g. created before this backend), it stays visible
--    in public search; only its owner (or a configured admin) can edit it.
-- ---------------------------------------------------------------------------
