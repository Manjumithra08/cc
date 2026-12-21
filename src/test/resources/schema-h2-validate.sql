-- Test-only schema mirroring the user's verified MySQL `campusconnect` tables.
-- Used to prove Hibernate can boot with ddl-auto=validate against the exact layout.
CREATE TABLE IF NOT EXISTS students (
    student_id    INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(100) NOT NULL,
    college_email VARCHAR(255) NOT NULL,
    roll_number   VARCHAR(50)  NOT NULL,
    college_name  VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_students_college_email UNIQUE (college_email),
    CONSTRAINT uk_students_roll_number UNIQUE (roll_number)
);

CREATE TABLE IF NOT EXISTS categories (
    category_id   INT          NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_categories_category_name UNIQUE (category_name)
);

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
    CONSTRAINT fk_products_seller FOREIGN KEY (seller_id) REFERENCES students (student_id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (category_id)
);

CREATE TABLE IF NOT EXISTS wishlists (
    wishlist_id INT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id  INT       NOT NULL,
    product_id  INT       NOT NULL,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wishlists_student_product UNIQUE (student_id, product_id),
    CONSTRAINT fk_wishlists_student FOREIGN KEY (student_id) REFERENCES students (student_id),
    CONSTRAINT fk_wishlists_product FOREIGN KEY (product_id) REFERENCES products (product_id)
);
