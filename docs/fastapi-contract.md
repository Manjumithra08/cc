# FastAPI recommendation service contract

CampusConnect's Java backend is the client; your Python FastAPI service is the provider.
No Python code is included in this repository.

## Endpoint called by the backend

```
GET {RECOMMENDATIONS_BASE_URL}/recommend/{student_id}?top_k={top_k}
```

- `RECOMMENDATIONS_BASE_URL` defaults to `http://localhost:8000`.
- `student_id` is the authenticated CampusConnect student's id (from the JWT).
- `top_k` comes from `GET /api/recommendations?topK=...` (default 10, clamped 1..50).
- Timeout: `RECOMMENDATIONS_TIMEOUT_MS` (default 2000 ms). Disable entirely with
  `RECOMMENDATIONS_ENABLED=false`.

## Response JSON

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

- `recommendations[].product_id` is the CampusConnect `products.id`.
- Send the list in ranked order; the backend keeps that order and drops ids that no longer exist.
- `model_version` is echoed in the `message` of the backend response for traceability.

## Backend response to the React frontend

```json
{
  "source": "fastapi-ml",
  "products": [ { "id": 5, "name": "...", "price": 450.50, "category": {...} } ],
  "message": "Recommendations served by FastAPI ML model svd-v1"
}
```

If FastAPI is unavailable (connection refused, timeout, non-2xx or malformed body) the
backend responds `200` with:

```json
{
  "source": "popular-fallback",
  "products": [ /* most wishlisted products first, then newest */ ],
  "message": "Recommendation service unavailable; showing popular CampusConnect products instead"
}
```

## Data source suggestion

The ML service should read the same MySQL database (`campusconnect`) — `wishlists` is the
implicit-feedback table (student_id, product_id), and `students`/`products` provide ids and
names. Keep the service read-only against MySQL; the backend owns all writes.
