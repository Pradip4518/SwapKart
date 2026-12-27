# SwapKart – Smart Product Exchange Marketplace

> **Have Something. Need Something. Swap Something.**

SwapKart is a full-stack, location-based peer-to-peer product exchange marketplace built with **Java 21**, **Spring Boot 3.4**, **Spring Security (JWT)**, **Spring Data JPA / Hibernate**, **Thymeleaf**, **Bootstrap 5**, and **MySQL 8**.

Unlike traditional buying-and-selling platforms, SwapKart is built around **flexible value exchange**:
- **1 ↔ 1** single-product swaps
- **M ↔ 1** multiple items for one higher-value item
- **1 ↔ M** one item for multiple items
- **M ↔ M** multi-item bundles on both sides
- **Cash negotiation** (`PAY` / `RECEIVE`) using `BigDecimal` precision with full immutable counteroffer history

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 3.4.3, Spring MVC, Spring Data JPA, Hibernate ORM, Spring Security, JWT (`jjwt` 0.12.6), WebSocket/STOMP, Bean Validation, Lombok |
| **Frontend** | HTML5, CSS3, JavaScript (ES6), Bootstrap 5.3, Thymeleaf, Bootstrap Icons, SockJS + STOMP.js |
| **Database** | MySQL 8 (production/default), H2 in MySQL mode (automated tests & optional local preview profile) |
| **Integrations** | Google Maps JavaScript API, Google Routes API (with Haversine fallback), Cloudinary (with local disk fallback) |
| **API Docs** | SpringDoc OpenAPI / Swagger UI (`/swagger-ui.html`) — Postman compatible |
| **Testing** | JUnit 5, Spring Boot Test, MockMvc, Spring Security Test |

---

## Architecture Diagram

```mermaid
flowchart TD
    Browser["Web UI (Thymeleaf + Bootstrap 5 + JS)"] --> WebCtrl["Web Controllers"]
    API["REST / Postman / Mobile Client"] --> RestCtrl["REST API Controllers (/api/**)"]
    WS["SockJS / STOMP Client"] --> WSCtrl["WebSocket Controller (/ws)"]

    WebCtrl --> Sec["Spring Security + JWT Filter + RateLimit"]
    RestCtrl --> Sec
    WSCtrl --> Svc

    Sec --> Svc["Service Layer (@Transactional + Pessimistic Locks)"]
    Svc --> Repo["Spring Data JPA Repositories"]
    Repo --> DB[("MySQL 8 Database")]

    Svc --> Cloud["Cloudinary Image Storage (or Local Fallback)"]
    Svc --> Maps["Google Routes API (Haversine Fallback)"]
    Svc --> Broker["STOMP Simple Broker (/topic/chat, /topic/notifications)"]
```

---

## Database ER Diagram

```mermaid
erDiagram
    users ||--o{ products : owns
    categories ||--o{ products : classifies
    products ||--o{ product_images : has
    users ||--o{ exchange_requests : requests_or_receives
    exchange_requests ||--o{ exchange_request_items : offers
    exchange_requests ||--o{ exchange_requested_items : requests
    exchange_requests ||--o{ exchange_offers : tracks_history
    exchange_offers ||--o{ exchange_offer_items : snapshots
    exchange_requests ||--o{ messages : contains
    exchange_requests ||--o{ reviews : receives
    users ||--o{ notifications : receives
    users ||--o{ reports : submits
```

All monetary values use `DECIMAL(12,2)` in SQL and `BigDecimal` in Java.

---

## Key Features

1. **Authentication & Security**
   - BCrypt password hashing (strength 12)
   - Stateless JWT for `/api/**` + `HttpOnly; SameSite=Lax` JWT cookie for web views
   - Role-based access control (`USER`, `ADMIN`)
   - Duplicate email validation & auth endpoint rate limiting
   - Ownership verification on every product, exchange, message, and notification operation

2. **Product Management & Discovery**
   - Full CRUD with multi-image upload (up to 6 images, JPG/PNG/WEBP/GIF, max 5 MB)
   - Cloudinary upload integration with automatic local storage fallback when credentials are unset
   - Advanced search & filtering: keyword, category, condition, min/max estimated value, city/location, radius in km, sorting, pagination
   - Public coordinate approximation (~1.1 km rounding) to protect user privacy

3. **Core Exchange Engine (`ExchangeService`)**
   - Supports **1↔1**, **M↔1**, **1↔M**, and **M↔M** exchanges
   - Deterministic ascending `PESSIMISTIC_WRITE` row locking (`ORDER BY p.id ASC`) to prevent deadlocks and concurrent double-booking
   - Full counteroffer history stored in `exchange_offers` & `exchange_offer_items`
   - Cash adjustments (`NONE`, `PAY`, `RECEIVE`) calculated with `BigDecimal`
   - Automatic reservation & competing-request cancellation upon agreement
   - Meeting arrangement workflow + **dual-party confirmation** before marking `COMPLETED`
   - Status lifecycle: `REQUESTED` → `NEGOTIATING` → `AGREED` → `MEETING_ARRANGED` → `COMPLETED` / `REJECTED` / `CANCELLED` / `DISPUTED`

4. **Smart Product Matching ("Products That Match Your Needs")**
   - Pure Java + SQL rule-based recommendation engine scoring reciprocal desires, category compatibility, value similarity, proximity, and condition
   - Transparent human-readable match reasons on every recommendation card

5. **Google Maps Platform Integration**
   - Interactive Google Maps view with search-center marker, radius circle, quick radius presets (`1`, `5`, `10`, `25`, `50` km) + slider, category filter, and clickable product marker popups
   - Product markers use approximate coordinates (~1 km rounding) to protect user privacy
   - Road distance & travel time via **Google Routes API** (server-side `GOOGLE_ROUTES_API_KEY` or `GOOGLE_MAPS_API_KEY` fallback) with automatic Haversine straight-line distance fallback
   - Clear banner if the API key is missing or invalid (`gm_authFailure`) while keeping nearby discovery fully operational

6. **Real-Time Messaging, Notifications & Reviews**
   - One-to-one and exchange-linked conversations via REST + STOMP WebSocket
   - Real-time notification creation for all exchange events, messages, and reviews
   - 1–5 star ratings unlocked only after `COMPLETED` exchanges with duplicate prevention

7. **Admin Dashboard**
   - Overview KPIs, User management (suspend/reactivate), Product moderation (feature/delete), Category CRUD, Exchange oversight, Report resolution, Review moderation, and Analytics charts

---

## Project Structure

```text
src/main/java/com/swapkart/
├── SwapKartApplication.java
├── config/        # AppProperties, SecurityConfig, CloudinaryConfig, WebSocketConfig, DataInitializer
├── controller/
│   ├── api/       # REST API controllers (/api/**)
│   ├── web/       # Thymeleaf MVC controllers
│   └── ws/        # STOMP WebSocket controller
├── dto/           # Request/Response DTOs
├── entity/        # 14 JPA entities (13 required + contact_inquiries)
├── enums/         # Role, AccountStatus, ProductCondition, ProductStatus, ExchangeStatus, etc.
├── exception/     # Custom API exceptions + GlobalExceptionHandler
├── mapper/        # Entity <-> DTO mapper
├── repository/    # Spring Data JPA repositories with JPQL & pessimistic locks
├── security/      # JWT service, filter, UserDetails, rate limiter
├── service/       # Business logic (Exchange, Matching, Product, Maps, Messaging, etc.)
├── util/          # GeoUtils (Haversine/bounding box/privacy rounding), FileValidationUtils
└── validation/    # @StrongPassword custom validator
```

---

## Environment Variables

Copy `.env.example` to `.env` and configure your values (never commit `.env`):

| Variable | Description |
|---|---|
| `SERVER_PORT` | HTTP port (default `8080`) |
| `DB_URL` | MySQL 8 JDBC URL |
| `DB_USERNAME` | MySQL username |
| `DB_PASSWORD` | MySQL password |
| `JWT_SECRET` | Base64-encoded HS256 secret (≥ 32 bytes). If unset, an ephemeral key is generated at startup with a warning. |
| `GOOGLE_MAPS_API_KEY` | Browser API key for Google Maps JavaScript API (restrict by HTTP referrer in Google Cloud) |
| `GOOGLE_ROUTES_API_KEY` | Optional separate server-side API key for Google Routes API (falls back to `GOOGLE_MAPS_API_KEY` if blank; never exposed to frontend) |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary cloud name |
| `CLOUDINARY_API_KEY` | Cloudinary API key |
| `CLOUDINARY_API_SECRET` | Cloudinary API secret |
| `SWAPKART_SEED_DEMO_DATA` | Set `true` to seed sample users & listings on an empty database |
| `SWAPKART_ADMIN_EMAIL` | Optional initial admin email |
| `SWAPKART_ADMIN_PASSWORD` | Optional initial admin password |

---

## Running Locally

### Option 1: With MySQL 8 (Recommended)
```bash
export DB_URL="jdbc:mysql://localhost:3306/swapkart?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USERNAME="root"
export DB_PASSWORD="your_password"
export JWT_SECRET="your_base64_secret_at_least_32_bytes"
export SWAPKART_SEED_DEMO_DATA="true"
export SWAPKART_ADMIN_EMAIL="admin@swapkart.local"
export SWAPKART_ADMIN_PASSWORD="YourStrongAdminPassword1"

mvn spring-boot:run
```

### Option 2: Quick Standalone Local Preview (H2 in MySQL Mode — Windows CMD)
If you want to launch immediately without supplying MySQL credentials:
```cmd
set GOOGLE_MAPS_API_KEY=your_browser_maps_api_key
set GOOGLE_ROUTES_API_KEY=your_server_routes_api_key
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```
Or run the packaged JAR directly:
```cmd
java -jar target\swapkart-1.0.0.jar --spring.profiles.active=h2
```

### Option 3: With TiDB Cloud Starter (`tidb` profile — Windows CMD)
TiDB Cloud Starter uses the existing MySQL Connector/J driver with strict TLS (`sslMode=VERIFY_IDENTITY`), Hibernate 6's built-in `TiDBDialect`, non-destructive `ddl-auto: update`, and demo seeding disabled by default:
```cmd
set TIDB_HOST=gateway01.ap-southeast-1.prod.aws.tidbcloud.com
set TIDB_PORT=4000
set TIDB_USERNAME=Utx49PMZyyoG8Dp.root
set TIDB_DATABASE=swapkart
set TIDB_PASSWORD=your_tidb_password_here
java -jar target\swapkart-1.0.0.jar --spring.profiles.active=tidb
```
*(After initial schema creation, you may switch to strict validation by setting `set TIDB_DDL_AUTO=validate`.)*

### Option 4: Docker Compose
```bash
docker compose up --build
```

Then open:
- Web App: `http://localhost:8080`
- Swagger API UI: `http://localhost:8080/swagger-ui.html`
- Health Check: `http://localhost:8080/actuator/health`

---

## Key REST API Endpoints

| Domain | Endpoints |
|---|---|
| **Auth** | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout` |
| **Users** | `GET /api/users/profile`, `PUT /api/users/profile`, `POST /api/users/profile/image`, `GET /api/users/{id}`, `GET /api/users/{id}/reviews` |
| **Categories** | `GET /api/categories` |
| **Products** | `GET /api/products`, `GET /api/products/search`, `GET /api/products/nearby`, `GET /api/products/my`, `GET /api/products/matches`, `GET /api/products/{id}`, `POST /api/products`, `PUT /api/products/{id}`, `DELETE /api/products/{id}` |
| **Exchanges** | `POST /api/exchanges`, `GET /api/exchanges/my`, `GET /api/exchanges/{id}`, `POST /api/exchanges/{id}/offers`, `PUT /api/exchanges/{id}/accept`, `PUT /api/exchanges/{id}/reject`, `PUT /api/exchanges/{id}/cancel`, `PUT /api/exchanges/{id}/meeting`, `PUT /api/exchanges/{id}/complete`, `PUT /api/exchanges/{id}/dispute` |
| **Maps** | `GET /api/maps/config`, `GET /api/maps/route` |
| **Messages** | `GET /api/messages`, `GET /api/messages/{conversationId}`, `POST /api/messages` |
| **Notifications** | `GET /api/notifications`, `GET /api/notifications/unread-count`, `PUT /api/notifications/{id}/read`, `PUT /api/notifications/read-all` |
| **Community** | `POST /api/reviews`, `POST /api/reports`, `POST /api/contact` |
| **Admin** | `GET /api/admin/dashboard`, `GET /api/admin/users`, `PUT /api/admin/users/{id}/status`, `GET /api/admin/products`, `PUT /api/admin/products/{id}/featured`, `DELETE /api/admin/products/{id}`, `GET/POST/PUT/DELETE /api/admin/categories`, `GET /api/admin/exchanges`, `GET/PUT /api/admin/reports`, `GET/DELETE /api/admin/reviews` |

---

## Testing

```bash
mvn test
```

The automated test suite (`SwapKartIntegrationTest`, `GeoUtilsTest`) verifies:
- User registration, duplicate email rejection, login, and invalid password handling
- Product creation, ownership authorization, search, and nearby discovery
- Smart product matching recommendations
- Self-exchange rejection
- Multi-product exchanges (2↔1) with cash adjustment (`PAY`)
- Counteroffers & immutable offer history
- Product reservation & automatic cancellation of competing offers
- Conflict protection on reserved products (HTTP 409)
- Meeting arrangement & dual-party completion confirmation
- Post-completion reviews & duplicate review prevention
- Admin authorization enforcement (403 for regular users, 200 for admins)

---

## Screenshots

_Add screenshots of the Home page, Nearby Map, Exchange Builder, Exchange Detail & Chat, User Dashboard, and Admin Panel here after deployment._
