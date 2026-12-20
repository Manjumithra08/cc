# CampusConnect Backend (Spring Boot + MySQL)

Headless REST backend for the CampusConnect campus marketplace. It is built to sit **behind your existing React frontend** and to work with the **existing MySQL database `campusconnect`** and its existing tables `students`, `categories`, `products` and `wishlists`.

- **Stack:** Java 17+, Spring Boot 3.3.5, Spring Web, Spring Security + JWT (jjwt), Spring Data JPA (Hibernate), MySQL 8, Maven.
- **No frontend, no Node.js/Express, no Firebase, no Supabase, no PostgreSQL.**
- **Non-destructive DB handling:** `spring.jpa.hibernate.ddl-auto` defaults to `update` (never `drop`, never `create`, never `create-drop`). Existing rows and tables are preserved. Use `validate` (see below) once you have confirmed the schema matches.

---

## 1. Requirements

| Tool | Version |
| --- | --- |
| JDK | 17 or newer (Java 21 recommended) |
| Maven | 3.9+ |
| MySQL | 8.x running locally on port 3306 with a database named `campusconnect` |

Check your tooling:

```bash
java -version
mvn -version
```

---

## 2. Configuration (environment variables)

`src/main/resources/application.yml` reads the following environment variables. Defaults are in parentheses and match a typical local MySQL setup.

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/campusconnect?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&createDatabaseIfNotExist=false` | JDBC URL of your existing database. `createDatabaseIfNotExist=false` so the backend never silently creates a new empty database. Change the database name/host or `serverTimezone` to match your MySQL. |
| `DB_USERNAME` | `root` | MySQL user |
| `DB_PASSWORD` | *(empty)* | MySQL password |
| `JWT_SECRET` | dev-only placeholder in `application.yml` | HMAC signing key, **at least 32 characters**. **Set a strong secret** before using real data. |
| `JWT_EXPIRATION_MS` | `86400000` (24h) | Token lifetime in milliseconds |
| `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173,http://localhost:5174,http://127.0.0.1:5173` | Comma-separated origins of your React dev server (Vite/CRA) |
| `RECOMMENDATIONS_BASE_URL` | `http://localhost:8000` | Base URL of your Python FastAPI ML service |
| `RECOMMENDATIONS_TIMEOUT_MS` | `2000` | Timeout for the FastAPI call before falling back |
| `RECOMMENDATIONS_ENABLED` | `true` | Set `false` to skip FastAPI and always use the popular-products fallback |
| `SERVER_PORT` | `8080` | HTTP port of the backend |

Example (Linux/macOS):

```bash
export DB_USERNAME=root
export DB_PASSWORD=your_mysql_password
export JWT_SECRET="replace-with-a-long-random-secret-at-least-32-chars"
export APP_CORS_ALLOWED_ORIGINS="http://localhost:5173"
# optional
export RECOMMENDATIONS_BASE_URL="http://localhost:8000"
```

Windows PowerShell:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
$env:JWT_SECRET="replace-with-a-long-random-secret-at-least-32-chars"
$env:APP_CORS_ALLOWED_ORIGINS="http://localhost:5173"
```

---

## 3. Existing database safety

The entities map to these tables (see `docs/database-reference.sql` for the exact column/constraint layout Hibernate expects):

- `students` → `Student` (id, name, email UNIQUE, password, role, created_at)
- `categories` → `Category` (id, name UNIQUE, description, created_at)
- `products` → `Product` (id, name, description, price, image_url, stock, category_id FK, owner_id FK, created_at, updated_at)
- `wishlists` → `WishlistItem` (id, student_id FK, product_id FK, created_at, UNIQUE(student_id, product_id))

**What Hibernate `update` will and won't do**

- It **never drops, truncates or resets** tables, columns or rows.
- It will **add missing columns/tables** (e.g. `students.role`, `products.owner_id`, `wishlists.created_at`) and will not delete data into which a new column is added — new columns are added as `NULL` where rows already exist.
- Existing rows may need small backfills, because the new code relies on them:
  - `students.role` must be `STUDENT` or `ADMIN`. Existing `NULL` rows are treated as `STUDENT` by the authorization filter, but backfill explicitly:
    `UPDATE students SET role = 'STUDENT' WHERE role IS NULL;`
  - **Passwords:** login verifies BCrypt hashes only (`{bcrypt}`/`$2a$...`). If your existing rows contain plaintext or another hash format, either reset those test users or generate BCrypt hashes for them before trying to log in. There is intentionally **no "default password" backdoor**.
  - `products.owner_id`: rows created before this backend have no owner. They remain visible in public search. If you want them editable, set an owner:
    `UPDATE products p SET owner_id = (SELECT id FROM students s WHERE s.role = 'ADMIN' ORDER BY s.id LIMIT 1) WHERE p.owner_id IS NULL;`
  - If your existing column names differ from the ones above (for example `password_hash`, `category`, `seller_id`), either rename the columns once (`ALTER TABLE ... RENAME COLUMN ...`, which preserves data) or change the `@Column(name = ...)` in the entity. The reference SQL documents the canonical names.

**Recommended once the schema is aligned:** switch to validation-only mode so Hibernate never alters your schema:

```bash
export SPRING_JPA_HIBERNATE_DDL_AUTO=validate
```

---

## 4. Build, test and run locally

```bash
# Run the automated test suite (uses in-memory H2 in MySQL compatibility mode; never touches your MySQL)
mvn test

# Build the runnable jar
mvn -DskipTests package

# Run the backend (reads env vars above)
mvn spring-boot:run
# or: java -jar target/campusconnect-backend-1.0.0.jar
```

When it starts you should see `Started CampusConnectApplication` and can check:

```bash
curl http://localhost:8080/api/health
# {"status":"UP","service":"campusconnect-backend",...}
```

The tests use a separate `test` profile (`src/test/resources/application-test.yml`) with an in-memory H2 database in MySQL mode and a stub of the FastAPI service, so they cannot modify the real `campusconnect` database.

---

## 5. API overview

All endpoints are under `/api`. JSON request/response. Authenticated endpoints expect `Authorization: Bearer <token>`. Errors are JSON: `{"timestamp","status","error","message","path"}` plus `fieldErrors` for validation failures.

### Auth — `/api/auth` (public)

| Method | Path | Body | Response |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | `{"name","email","password"}` (password ≥ 8 chars) | `201` `{"token","tokenType":"Bearer","student":{"id","name","email","role","createdAt"}}`; `409` if email exists |
| POST | `/api/auth/login` | `{"email","password"}` | `200` same shape as register; `401` invalid credentials |
| GET | `/api/auth/me` | — (Bearer) | `200` current student |

New registrations get role `STUDENT`. To make an admin locally: `UPDATE students SET role='ADMIN' WHERE email='you@campus.edu';` (log out/in or request a new token).

### Categories — `/api/categories`

| Method | Path | Auth | Notes |
| --- | --- | --- | --- |
| GET | `/api/categories` | public | List with `productCount` |
| GET | `/api/categories/{id}` | public | `404` if missing |
| POST | `/api/categories` | ADMIN | `{"name","description"}` → `201`; `409` duplicate name |
| PUT | `/api/categories/{id}` | ADMIN | `200` |
| DELETE | `/api/categories/{id}` | ADMIN | `204`; `400` if category still has products |

### Products — `/api/products`

| Method | Path | Auth | Notes |
| --- | --- | --- | --- |
| GET | `/api/products` | public | Query: `q` (keyword in name/description), `categoryId`, `minPrice`, `maxPrice`, `page` (0-based), `size`, `sortBy` (`createdAt`\|`price`\|`name`\|`stock`\|`id`), `direction` (`asc`\|`desc`). Returns paginated `{"content":[...],"page","size","totalElements","totalPages","first","last,"hasNext","hasPrevious"}` |
| GET | `/api/products/{id}` | public | `404` if missing |
| GET | `/api/products/mine` | Bearer | Products owned by current user (same query params) |
| POST | `/api/products` | Bearer | `{"name","description","price","imageUrl","stock","categoryId"}` → `201`; owner = current user |
| PUT | `/api/products/{id}` | owner or ADMIN | Same body; `403` otherwise |
| DELETE | `/api/products/{id}` | owner or ADMIN | `204`; also removes the product from all wishlists |

### Wishlist — `/api/wishlist` (Bearer required)

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/wishlist` | Current user's items with full product details |
| POST | `/api/wishlist/{productId}` | Add product → `201`; `409` if already present; `404` if product missing |
| DELETE | `/api/wishlist/{productId}` | Remove → `204`; `404` if not in wishlist |
| GET | `/api/wishlist/count` | `{"count": n}` |

### Recommendations — `/api/recommendations` (Bearer required)

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/recommendations?topK=10` | Calls FastAPI `GET {RECOMMENDATIONS_BASE_URL}/recommend/{studentId}?top_k=N`, maps returned product ids onto products, preserves order and skips ids that no longer exist. Response: `{"source":"fastapi-ml" | "popular-fallback","products":[...],"message":"..."}`. If FastAPI is down/slow/errors, falls back to most-wishlisted-then-newest products with `source: "popular-fallback"`. |

### Health

`GET /api/health` (public) → `{"status":"UP","service":"campusconnect-backend","timestamp":"..."}`.

---

## 6. FastAPI recommendation-service contract

The Java backend calls your Python service; nothing in this repo implements Python.

**Request the backend sends**

```
GET {RECOMMENDATIONS_BASE_URL}/recommend/{student_id}?top_k={top_k}
```

**JSON response the backend expects**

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

The backend sorts the returned list by order (descending `score` recommended) and maps `product_id` to products. Unknown ids are ignored. Timeouts, connection errors and non-2xx responses are handled by the fallback — the CampusConnect API never fails because FastAPI is offline. You can test locally with `RECOMMENDATIONS_ENABLED=false` to force the fallback, then start FastAPI on port 8000 and the same endpoint will report `source: "fastapi-ml"`.

A minimal FastAPI shape that satisfies the contract:

```python
from fastapi import FastAPI
from pydantic import BaseModel

app = FastAPI()

class Rec(BaseModel):
    product_id: int
    score: float

class RecommendResponse(BaseModel):
    student_id: int
    model_version: str
    recommendations: list[Rec]

@app.get("/recommend/{student_id}", response_model=RecommendResponse)
def recommend(student_id: int, top_k: int = 10):
    # replace with real model inference reading from the same MySQL `campusconnect` DB
    return RecommendResponse(student_id=student_id, model_version="baseline", recommendations=[])
```

---

## 7. Connecting your React frontend

1. Start MySQL, then the backend on `http://localhost:8080`.
2. Add your React dev origin(s) to `APP_CORS_ALLOWED_ORIGINS`.
3. Point your API client at `http://localhost:8080/api`, send `Content-Type: application/json`, and attach `Authorization: Bearer <token>` for protected calls. Store the token returned by `/api/auth/register` / `/api/auth/login` (e.g. in memory or `localStorage`).
4. Note the endpoint changes vs. a static/mock frontend: products are paginated (`content` array), prices are numbers, category filter uses `categoryId`, and product ownership comes from the JWT (do not send a student id in the body).

---

## 8. Project layout

```
src/main/java/com/campusconnect/
  CampusConnectApplication.java
  config/         SecurityConfig, JwtProperties, CorsProperties, RecommendationProperties
  controller/     Auth, Category, Product, Wishlist, Recommendation, Health
  domain/         Student, Category, Product, WishlistItem, Role
  dto/            Request/response records, DtoMapper, PageResponse, ProductSearchQuery
  exception/      ApiError, GlobalExceptionHandler, domain exceptions
  recommendation/ RecommendationClient, MlRecommendationResponse
  repository/     Spring Data JPA repositories + ProductSpecifications (dynamic filters)
  security/       JwtService, JwtAuthenticationFilter, entry point/denied handlers, CurrentUserService
  service/        AuthService, CategoryService, ProductService, WishlistService, RecommendationService
src/main/resources/application.yml
src/test/         MockMvc integration tests + H2 test profile
docs/             database-reference.sql, fastapi-contract.md
```

No deployment configuration is included, as requested.
