# CampusConnect Backend (Spring Boot + MySQL)

Headless REST backend for the CampusConnect campus marketplace, built to sit **behind your existing React frontend** and to run against your **existing MySQL database `campusconnect`** with its existing tables `students`, `categories`, `products` and `wishlists`.

- **Stack:** Java 17+, Spring Boot 3.3.5, Spring Web, Spring Security + JWT (jjwt), Spring Data JPA (Hibernate), MySQL 8, Maven.
- **No frontend, no Node.js/Express, no Firebase, no Supabase, no PostgreSQL.**
- **Non-destructive DB handling:** `spring.jpa.hibernate.ddl-auto` defaults to **`validate`** (even when `JPA_DDL_AUTO` is not set). Hibernate only verifies the schema; it never creates, alters, drops, truncates or resets tables. Do not set `JPA_DDL_AUTO=update` against your real data.
- **No schema changes are required.** Admin authorization uses the `ADMIN_COLLEGE_EMAILS` environment variable, not a database column.

---

## 1. Requirements

| Tool | Version |
| --- | --- |
| JDK | 17 or newer |
| Maven | 3.9+ |
| MySQL | 8.x with the existing database `campusconnect` |

---

## 2. Configuration (environment variables)

`src/main/resources/application.yml` reads:

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_HOST` | `localhost` | MySQL host |
| `DB_PORT` | `3306` | MySQL port |
| `DB_NAME` | `campusconnect` | Existing database name (`createDatabaseIfNotExist=false`, the backend never creates a database) |
| `DB_USERNAME` | `root` | MySQL user |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `DB_USE_SSL` | `false` | JDBC SSL flag |
| `DB_ALLOW_PUBLIC_KEY_RETRIEVAL` | `true` | Needed for MySQL 8 caching_sha2 auth without SSL in local dev |
| `JPA_DDL_AUTO` | `validate` | Leave as `validate`. Never use `update`/`create` against existing data. |
| `JPA_SHOW_SQL` | `false` | Log SQL statements |
| `JWT_SECRET` | dev placeholder | HMAC key, **at least 32 bytes**. Set a strong value. |
| `JWT_EXPIRATION_MINUTES` | `1440` | Token lifetime in minutes |
| `JWT_ISSUER` | `campusconnect` | Token issuer |
| `ADMIN_COLLEGE_EMAILS` | *(empty)* | Comma-separated `college_email` values that get ADMIN rights. No DB column involved. |
| `CORS_ALLOWED_ORIGINS` | local Vite/CRA origins | Comma-separated frontend origins |
| `RECOMMENDATION_SERVICE_URL` | `http://localhost:8000` | Base URL of the separate FastAPI ML service |
| `RECOMMENDATION_PATH` | `/recommend/{studentId}` | Path template |
| `RECOMMENDATION_TOP_K` | `10` | Default top-K |
| `RECOMMENDATION_CONNECT_TIMEOUT_MS` | `2000` | Connect timeout |
| `RECOMMENDATION_READ_TIMEOUT_MS` | `4000` | Read timeout |
| `RECOMMENDATION_FALLBACK_ENABLED` | `true` | Fall back to popular products when FastAPI is unavailable |
| `SERVER_PORT` | `8080` | HTTP port |

Example (Linux/macOS):

```bash
export DB_HOST=localhost
export DB_USERNAME=root
export DB_PASSWORD=your_mysql_password
export JWT_SECRET="replace-with-a-long-random-secret-at-least-32-bytes"
export ADMIN_COLLEGE_EMAILS="you@campus.edu,assistant@campus.edu"
export CORS_ALLOWED_ORIGINS="http://localhost:5173"
mvn spring-boot:run
```

Windows PowerShell:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="replace-with-a-long-random-secret-at-least-32-bytes"
$env:ADMIN_COLLEGE_EMAILS="you@campus.edu"
$env:CORS_ALLOWED_ORIGINS="http://localhost:5173"
mvn spring-boot:run
```

---

## 3. Existing database mapping

Hibernate validates (never modifies) these mappings. Compare with your real DB using `SHOW CREATE TABLE ...` (see `docs/database-reference.sql` for the reference layout).

- **`students`** → `Student`
  - `student_id` (PK, identity), `full_name`, `college_email`, `roll_number`, `college_name`, `password_hash`, `created_at`.
  - **There is no `email`, no `role` and no `password` column**, and the entities do not assume one.
  - `college_email` is the login identifier and the student lookup key everywhere.
  - Existing passwords must be **BCrypt** hashes in `password_hash` (`$2a$...`, `$2b$...`). There is no default-password backdoor.
- **`students` exact verified columns:** `student_id INT PK`, `full_name VARCHAR(100) NOT NULL`, `college_email VARCHAR(255) NOT NULL UNIQUE`, `roll_number VARCHAR(50) NOT NULL UNIQUE`, `college_name VARCHAR(150) NOT NULL`, `password_hash VARCHAR(255) NOT NULL`, `created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`.
- **`categories`** → `Category` (`category_id INT PK`, `category_name VARCHAR(100) NOT NULL UNIQUE`).
- **`products`** → `Product` (`product_id INT PK`, `seller_id INT NOT NULL FK → students.student_id`, `category_id INT NULL FK → categories.category_id`, `product_name VARCHAR(150) NOT NULL`, `description TEXT NULL`, `price DECIMAL(10,2) NOT NULL`, `product_condition ENUM('New','Used') NOT NULL`, `image_path VARCHAR(500) NULL`, `created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`).
- **`wishlists`** → `WishlistItem` (`wishlist_id INT PK`, `student_id INT NOT NULL FK → students.student_id`, `product_id INT NOT NULL FK → products.product_id`, `created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP`, `UNIQUE(student_id, product_id)`).

### Behavior with `ddl-auto=validate`

- Startup fails fast with a validation error if a column/table is missing or has an incompatible type; it **does not alter the schema**. Fix the entity mapping or your schema yourself, never by switching to `update`.
- No SQL in this repository is executed against your database. `docs/database-reference.sql` is documentation only; `spring.sql.init.mode=never`.
- If any `products.student_id` (or equivalent FK) differs in your real table, align the `@Column`/`@JoinColumn` names in the entity — do not rename columns in the live DB unless you choose to.

### Admin authorization (no schema change)

- Set `ADMIN_COLLEGE_EMAILS` to the college email(s) of authorized admins.
- The role is computed on every request from configuration (`Role.STUDENT` or `Role.ADMIN`) and included in API responses.
- Revoking admin access = removing the email from the variable and restarting; no DB updates needed.
- Security note: `/api/auth/register` is open. Because admin is granted by email match, ensure admin accounts already exist in `students` (registration then returns `409`), or restrict registration at your gateway, when you enable a real admin email.

---

## 4. API overview

Base path `/api`. Public: products, categories, health, recommendations fallback feed; everything else needs `Authorization: Bearer <token>`.

| Method | Path | Auth | Purpose |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | public | Body `{"fullName","collegeEmail","rollNumber","collegeName","password"}` (roll number and college name required; password 6–72 chars). `201` with `{"token","tokenType":"Bearer","expiresInMinutes","student":{"id","fullName","collegeEmail","rollNumber","collegeName","role","createdAt"}}`; `409` if `college_email` or `roll_number` already exists. |
| POST | `/api/auth/login` | public | `{"collegeEmail","password"}` → `200` same shape; `401` invalid credentials. |
| GET | `/api/auth/me` | Bearer | Current student profile. |
| GET/POST/PUT/DELETE | `/api/categories...` | write = ADMIN | Category listing (public, includes product counts); mutations require a configured admin email. |
| GET | `/api/products`, `/api/products/{id}` | public | Search/filter/sort/paginate (`q`, `categoryId`, `minPrice`, `maxPrice`, `sortBy`, `direction`, `page`, `size`). Product response includes `condition` (`New`/`Used`), `imagePath`, `category`, `sellerId` and `sellerName` (student `full_name`). |
| POST/PUT/DELETE | `/api/products...` | Bearer | Create/edit/delete; body `{"productName","description?","price","condition":"New|Used","imagePath?","categoryId?"}`. Edit/delete allowed for the product's `seller_id` owner or a configured admin. |
| GET | `/api/products/mine` | Bearer | Products owned by the current student. |
| GET/POST/DELETE | `/api/wishlist...` | Bearer | Wishlist list/add/remove for the current student. |
| GET | `/api/recommendations?topK=10` | Bearer | Calls FastAPI `GET {RECOMMENDATION_SERVICE_URL}/recommend/{studentId}?top_k=N`; falls back to popular products when unavailable (`source: "fastapi-ml"` or `"popular-fallback"`). |
| GET | `/api/health` | public | `{"status":"UP","service":"campusconnect-backend","timestamp":"..."}` |

Request JSON also accepts snake_case aliases (`full_name`, `college_email`, `roll_number`, `college_name`, `product_name`, `product_condition`, `image_path`, `category_id`) for convenience; responses use camelCase (`productName` is accepted as `name` alias too).

---

## 5. FastAPI recommendation service contract

The Java backend calls your separate Python service; nothing here implements Python.

Request: `GET {RECOMMENDATION_SERVICE_URL}/recommend/{student_id}?top_k={top_k}`

Expected JSON:

```json
{
  "student_id": 12,
  "model_version": "svd-v1",
  "recommendations": [
    { "product_id": 5, "score": 0.93 },
    { "product_id": 9, "score": 0.42 }
  ]
}
```

Unknown product ids are skipped; timeouts and errors trigger the fallback. See `docs/fastapi-contract.md`.

---

## 6. Running tests and connecting the React frontend

```bash
mvn -B test
```

Tests use an in-memory H2 database in MySQL mode (`src/test/resources/application-test.yml`) and never touch your MySQL database. A schema-validation test creates the four tables with the real `students` layout in H2 and boots Hibernate with `ddl-auto=validate`.

Frontend: point your API client at `http://localhost:8080/api`, send JSON, attach `Authorization: Bearer <token>` from register/login. Products are paginated (`content` array), prices are numbers, and product ownership comes from the JWT.

---

## 7. Project layout

```
src/main/java/com/campusconnect/
  CampusConnectApplication.java
  config/         SecurityConfig, JwtProperties, CorsProperties, AdminProperties, RecommendationProperties
  controller/     Auth, Category, Product, Wishlist, Recommendation, Health
  domain/         Student, Category, Product, WishlistItem, Role
  dto/            Request/response records, DtoMapper, PageResponse, ProductSearchQuery
  exception/      ApiError, GlobalExceptionHandler, domain exceptions
  recommendation/ RecommendationClient, MlRecommendationResponse
  repository/     Spring Data JPA repositories + ProductSpecifications
  security/       JwtService, JwtAuthenticationFilter, entry point/denied handlers, CurrentUserService
  service/        AuthService, CategoryService, ProductService, WishlistService, RecommendationService
src/main/resources/application.yml
src/test/         MockMvc integration tests, schema-validation test, H2 test profile
docs/             database-reference.sql, fastapi-contract.md
```
