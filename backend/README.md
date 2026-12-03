# Shopify-style Multi-Store Backend (Spring Boot)

Spring Boot 3.3 + Spring Security (JWT) + Spring Data JPA. Merchants apne stores banate hain, customers cart se checkout karte hain.

## Zaruri cheezein
- Java 17 ya usse naya
- Maven 3.9+ (ya IntelliJ / Eclipse / VS Code mein project open karo, wo khud Maven chala dega)
- Lombok plugin IDE mein (IntelliJ mein usually built-in hota hai, "Enable annotation processing" on rakho)

## Chalane ka tarika
Sensitive settings environment variables se dein; asli credentials ko source files mein na rakhein.

PowerShell mein (apne local values use karein):
```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "<database-password>"
$env:JWT_SECRET = "<random-secret-of-at-least-32-characters>"
$env:MAIL_USERNAME = "<mail-address>"
$env:MAIL_PASSWORD = "<mail-app-password>"
$env:MAIL_FROM = "<sender-address>"
mvn spring-boot:run
```

Mail settings optional hain; email bhejne ke liye `MAIL_USERNAME` aur `MAIL_PASSWORD` configure karein.

```bash
mvn spring-boot:run
```
Server: http://localhost:8080
Swagger UI (API test karne ke liye): http://localhost:8080/swagger-ui.html

Default database **H2** hai (file `./data/shopdb`), koi install nahi chahiye.
PostgreSQL ke liye `src/main/resources/application.properties` mein comments ke hisaab se URL/username/password badlo.
Production mein `JWT_SECRET` environment variable zaroor set karo (32+ characters).

## Project structure
```
src/main/java/com/example/shop/
├── ShopApplication.java
├── config/SecurityConfig.java        # URL permissions, CORS, JWT filter
├── security/                         # JwtService, JwtAuthFilter, AuthUser
├── entity/                           # User, Store, Product, CartItem, Order, OrderItem + enums
├── repository/                       # JPA repositories
├── dto/Dtos.java                     # saare request/response records
├── service/                          # business logic (checkout yahin hai)
├── controller/                       # REST endpoints
├── exception/                        # ApiException + GlobalExceptionHandler
└── util/                             # Money (paise), Slugs
```

## API
Protected routes par header lagao: `Authorization: Bearer <token>`

| Method | Route | Kaun | Kaam |
|---|---|---|---|
| POST | /api/auth/register | public | `{name,email,password,role: customer/merchant}` |
| POST | /api/auth/login | public | token milta hai |
| GET | /api/auth/me | login | apni profile |
| POST | /api/stores | merchant | `{name, slug?}` store banao |
| GET | /api/stores/mine | merchant | mere stores |
| GET | /api/stores/{slug} | public | store info |
| GET | /api/stores/{slug}/products?q=&page=&limit= | public | products list |
| GET | /api/products/{id} | public | ek product |
| POST | /api/stores/{slug}/products | owner | `{title, price(rupees), stock, description, imageUrl}` |
| PATCH | /api/products/{id} | owner | update |
| DELETE | /api/products/{id} | owner | hide (soft delete) |
| GET | /api/cart | login | cart dekho |
| POST | /api/cart | login | `{productId, quantity}` (0 = hatao) |
| DELETE | /api/cart/{productId} | login | item hatao |
| POST | /api/orders/checkout | login | `{shippingAddress}`, store-wise alag orders |
| GET | /api/orders | login | mere orders |
| GET | /api/orders/store/{slug} | owner | store ke orders |
| PATCH | /api/orders/{id}/status | owner | PENDING/CONFIRMED/SHIPPED/DELIVERED/CANCELLED |
| POST | /api/orders/{id}/pay | customer | **MOCK** payment |

Test requests ke liye `api-requests.http` file dekho (IntelliJ ya VS Code REST Client mein chalti hai).

## Design notes
- Paisa **paise (long)** mein store hota hai; API rupees leti/deti hai.
- Checkout `@Transactional` hai. Stock atomic query se kam hota hai (`stock >= qty`), isliye overselling nahi hoti, aur koi item fail ho to poora order rollback.
- Order cancel karne par stock wapas aa jata hai.
- OrderItem mein title/price ka snapshot hota hai.

## Production se pehle
1. `/pay` mock hai. Razorpay integrate karo (server par order banao, payment ke baad signature/webhook verify karo).
2. `ddl-auto=update` ki jagah Flyway migrations use karo.
3. CORS mein sirf apna frontend domain allow karo.
4. Image upload, email, coupons, product variants aur tests add karo.
