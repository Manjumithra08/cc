-- CampusConnect verified schema reference (documentation only — NOT executed by the application).
-- The application NEVER creates, drops, recreates, alters, updates or truncates the user's
-- existing `campusconnect` database. Hibernate runs with ddl-auto=validate by default.
-- The definitions below match the user's verified SHOW CREATE TABLE structure.

-- 1. students
-- Login and student lookup use college_email. Admin status comes from ADMIN_COLLEGE_EMAILS,
-- not from a role column (the table has no email, role or password column).
CREATE TABLE IF NOT EXISTS students (
    student_id    INT           NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(100)  NOT NULL,
    college_email VARCHAR(255)  NOT NULL UNIQUE,
    roll_number   VARCHAR(50)   NOT NULL UNIQUE,
    college_name  VARCHAR(150)  NOT NULL,
    password_hash VARCHAR(255)  NOT NULL,          -- BCrypt hash ($2a$...)
    created_at    TIMESTAMP     DEFAULT CURRENT_TIMESTAMP
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 2. categories
CREATE TABLE IF NOT EXISTS categories (
    category_id   INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(100) NOT NULL UNIQUE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 3. products
CREATE TABLE IF NOT EXISTS products (
    product_id        INT           NOT NULL AUTO_INCREMENT PRIMARY KEY,
    seller_id         INT           NOT NULL,
    category_id       INT           NULL,
    product_name      VARCHAR(150)  NOT NULL,
    description       TEXT          NULL,
    price             DECIMAL(10,2) NOT NULL,
    product_condition ENUM('New','Used') NOT NULL,
    image_path        VARCHAR(500)  NULL,
    created_at        TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_products_seller   FOREIGN KEY (seller_id) REFERENCES students (student_id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (category_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 4. wishlists
CREATE TABLE IF NOT EXISTS wishlists (
    wishlist_id INT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id  INT       NOT NULL,
    product_id  INT       NOT NULL,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wishlists_student_product UNIQUE (student_id, product_id),
    CONSTRAINT fk_wishlists_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_wishlists_product FOREIGN KEY (product_id) REFERENCES products (product_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- Notes (no schema changes are required by the application; nothing below is run automatically):
-- 1. Admin users: set ADMIN_COLLEGE_EMAILS=you@campus.edu,another@campus.edu in the environment.
-- 2. Existing passwords must already be BCrypt hashes in students.password_hash for login.
-- 3. Compare the real database with:
--    SHOW CREATE TABLE students;
--    SHOW CREATE TABLE categories;
--    SHOW CREATE TABLE products;
--    SHOW CREATE TABLE wishlists;
