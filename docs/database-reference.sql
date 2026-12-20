-- CampusConnect reference schema (documentation only — NOT executed by the application).
-- The application NEVER drops, recreates or truncates data. This file shows the exact
-- tables/columns/constraints that the JPA entities map to, so you can compare against
-- your existing MySQL `campusconnect` database before switching to ddl-auto=validate.
-- Use `SHOW CREATE TABLE students;` etc. in your MySQL client to compare.

CREATE TABLE IF NOT EXISTS students (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(120) NOT NULL,
    email      VARCHAR(180) NOT NULL,
    password   VARCHAR(255) NOT NULL,          -- BCrypt hash ($2a$...)
    role       VARCHAR(20)  NOT NULL DEFAULT 'STUDENT',  -- STUDENT | ADMIN
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_students_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS categories (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_categories_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS products (
    id          BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2000) NULL,
    price       DECIMAL(12,2) NOT NULL,
    image_url   VARCHAR(500)  NULL,
    stock       INT           NOT NULL DEFAULT 0,
    category_id BIGINT        NULL,
    owner_id    BIGINT        NULL,
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT fk_products_owner    FOREIGN KEY (owner_id)    REFERENCES students (id),
    KEY idx_products_category (category_id),
    KEY idx_products_owner (owner_id),
    KEY idx_products_name (name),
    KEY idx_products_price (price)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS wishlists (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT      NOT NULL,
    product_id BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_wishlists_student FOREIGN KEY (student_id) REFERENCES students (id) ON DELETE CASCADE,
    CONSTRAINT fk_wishlists_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE,
    UNIQUE KEY uk_wishlists_student_product (student_id, product_id),
    KEY idx_wishlists_product (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------------------------------------------------------------------------
-- Safe, data-preserving adjustments for an existing legacy database.
-- Review each line against your real schema before executing; these only ADD
-- or BACKFILL, never delete rows. (Hibernate ddl-auto=update adds missing
-- columns itself; the backfills below still need to be run manually.)
-- ---------------------------------------------------------------------------
-- ALTER TABLE students  ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'STUDENT';
-- ALTER TABLE students  ADD COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);
-- ALTER TABLE categories ADD COLUMN description VARCHAR(500) NULL;
-- ALTER TABLE products  ADD COLUMN owner_id BIGINT NULL;
-- ALTER TABLE products  ADD COLUMN updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);
-- ALTER TABLE wishlists ADD COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);
--
-- UPDATE students SET role = 'STUDENT' WHERE role IS NULL;
-- UPDATE products p SET owner_id = (SELECT id FROM students s WHERE s.role = 'ADMIN' ORDER BY s.id LIMIT 1)
--   WHERE p.owner_id IS NULL;
--
-- Existing password values must be BCrypt hashes to be accepted by /api/auth/login.
-- Pick one admin after backfilling:
-- UPDATE students SET role = 'ADMIN' WHERE email = 'you@campus.edu';
