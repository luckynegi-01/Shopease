# Backend additions needed

## 1. Public (everyone, no login) – needed for the customer "Shop" page
| Method | Route | Response |
|---|---|---|
| GET | /api/products?q=&limit= | list of products from ALL stores, each with `storeName` and `storeSlug` |
| GET | /api/stores | (fallback if the route above is missing) list of `{name, slug}` |
Add both to `permitAll()` in SecurityConfig. Only one of them is needed; the shop tries /api/products first.

## 2. Main admin (ADMIN role only: `.requestMatchers("/api/admin/**").hasRole("ADMIN")`)
| Method | Route | Body / response |
|---|---|---|
| GET | /api/admin/users | list of `{id,name,email,role}` |
| PATCH | /api/admin/users/{id} | `{role: "customer"\|"merchant"\|"admin"}` |
| DELETE | /api/admin/users/{id} | |
| GET | /api/admin/stores | list of `{id,name,slug,ownerEmail}` |
| DELETE | /api/admin/stores/{id} | |
| GET | /api/admin/products | list of `{id,title,price,stock,storeName}` |
| DELETE | /api/admin/products/{id} | |
| GET | /api/admin/orders | list of `{id,customerEmail,total,status}` |
| PATCH | /api/admin/orders/{id}/status | `{status}` |
(The overview numbers are now counted in the browser from these lists, so no /stats endpoint is needed.)

## First admin
Registration only allows customer/merchant. Sign up as a customer, then run
`UPDATE users SET role='ADMIN' WHERE email='you@example.com'` (or use a startup seeder) and log in again.
