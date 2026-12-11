# GameShop

[![Build](https://github.com/Sanguin3G/GameShop/actions/workflows/build.yml/badge.svg)](https://github.com/Sanguin3G/GameShop/actions/workflows/build.yml)

A small PC game store built with Spring Boot 4 and Java 25. It started as a PRJ301 coursework project at FPT University in 2022 (Servlets and JSP). This is version 2.

![Home page](docs/screenshots/shop-home.webp)

## Features

**Shop**
- Catalog of 92 games with 15 add-ons (DLC), search with live suggestions, and filters by shelf
- Game pages with live Steam data: players online, review score, player tags, Metacritic, system requirements
- A slideshow of every trailer and screenshot, with a video quality picker; news posts with their covers
- Notices before you buy: separate launcher, third-party account, extra DRM, AI-generated content
- Discover: twelve picks at a time, each with the reason it was picked
- Guest cart, sign-in at checkout, order history
- Light and dark themes, works on phones; icons mark state (stock, verdicts, the current theme and page)

**Community**
- Player profiles at `/u/{name}`: a member card, up to four favourite games, reviews, recent activity and the games bought here (which can be made private)
- Reviews only from people who bought the game here: recommend or not, edit, delete, and mark others' reviews helpful

**Back office**
- Dashboard with revenue, orders, stock and best sellers
- Games list with filters, search and inline stock editing
- Add a game from its Steam link; the form fills itself in
- Orders and accounts (roles, removal)

| | |
| --- | --- |
| ![Game page](docs/screenshots/game-page.webp) | ![Search](docs/screenshots/search.webp) |
| ![Trailers and screenshots with the Steam review score](docs/screenshots/game-gallery.webp) | ![News with covers, dark theme](docs/screenshots/game-news-dark.webp) |
| ![Player profile](docs/screenshots/profile.webp) | ![Reviews on a game page, dark theme](docs/screenshots/game-reviews-dark.webp) |
| ![Discover](docs/screenshots/discover.webp) | ![Cart](docs/screenshots/cart.webp) |
| ![Admin dashboard](docs/screenshots/admin-dashboard.webp) | ![Admin games list, dark theme](docs/screenshots/admin-games-dark.webp) |
| ![Game editor](docs/screenshots/admin-editor.webp) | ![Order detail](docs/screenshots/admin-order.webp) |

<img src="docs/screenshots/game-page-phone-dark.webp" alt="Game page on a phone, dark theme" width="240">

## Quick start

Requirements: JDK 25 and Docker. Maven comes with the project.

```sh
docker compose up -d     # PostgreSQL 18 on localhost:5434
./mvnw spring-boot:run   # http://localhost:8080
```

Flyway creates the schema and loads demo data on first start: the catalog, 13 customers and about three months of orders. To reset the data, run `docker compose down -v` and start again.

| Demo account | Password | Role |
| --- | --- | --- |
| `maya.chen` | `gamer123` | Customer, has orders |
| `admin@gamestore.com` | `admin123` | Admin |

These passwords are public. Don't deploy with the seed data.

## Configuration

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5434/gameshop` |
| `DB_USERNAME`, `DB_PASSWORD` | `gameshop`, `gameshop` |
| `REMEMBER_ME_KEY` | dev-only key; set a long random value elsewhere |

The defaults match `compose.yaml`. It uses port 5434 to avoid clashing with other local PostgreSQL instances.

## Tests

```sh
./mvnw test     # unit tests, no database needed
./mvnw verify   # unit tests plus *IT tests against PostgreSQL
```

| Kind | What it covers |
| --- | --- |
| Unit (JUnit, Mockito) | checkout rules, Discover scoring, search ranking, Steam parsing, favourites order |
| `SecurityIT` (MockMvc) | which pages guests, customers and admins can open; CSRF; sign-in |
| `CheckoutIT` | an order takes stock at the prices paid; one game out of stock rolls back the whole order |
| `StockEditIT` | inline stock edits over HTMX, and that customers can't make them |
| `ReviewIT` | owners can review, others can't; too-short reviews come back with the reason; helpful votes over HTMX; private libraries |

GitHub Actions runs `./mvnw verify` with a PostgreSQL service on every push and pull request.

## Project structure

```text
src/main/java/io/github/sanguin3g/gameshop/
├── account/    accounts, sign-up, password change
├── admin/      back office pages and dashboard numbers
├── cart/       session cart and its rules
├── catalog/    games, shelves, search, add-ons
├── discover/   Discover picks and scoring
├── order/      checkout and order history
├── security/   Spring Security config
├── steam/      Steam store client with caching and timeouts
└── web/        helpers shared by templates
src/main/resources/
├── db/migration/   Flyway schema and seed data
├── templates/      Thymeleaf pages
└── static/         CSS, JS, images
```

Code is grouped by feature, not by layer.

## Design notes

- **Server-rendered.** Thymeleaf pages, with HTMX for partial updates (cart count, stock edits). No JavaScript framework; `app.js` is about 200 lines.
- **Open-in-view is off.** Templates can't trigger lazy loads. Each page's data is fetched explicitly with `@EntityGraph`.
- **Money is `BigDecimal`.**
- **Flyway owns the schema.** Hibernate only validates it.
- **Steam is optional.** Requests time out after a few seconds and are cached (details 30 min, player counts 5 min). Steam data loads after the page, so it never delays the price or Add to cart.
- **Where the Steam data comes from.** Store details from `appdetails`. The review score and tags from `IStoreBrowseService/GetItems`, because the public reviews endpoint redirects scripts to the store front. News from the store's events feed, which carries the cover images that `GetNewsForApp` lacks.
- **Reviews need a purchase.** The service checks the order history before saving, so every review comes from an owner. The Steam score is shown beside the shop's own reviews, not mixed in.
- **One icon sprite.** `icons.svg` holds every icon as a `<symbol>`; templates use `layout :: icon('name')`, which takes the text colour.
- **Trailers play through hls.js**, even in browsers that play HLS themselves, because only hls.js exposes the 1080p to 360p versions for the quality picker.
- **Compact object headers** (`-XX:+UseCompactObjectHeaders`, standard since JDK 25) are on for `spring-boot:run` and the tests. Measured on this app after loading every page: 38.3 MB of live heap without the flag, 34.9 MB with it (9% less), with no other changes. To use it with the packaged jar, pass it to `java` yourself.

### Checkout

Stock and the order are written in one transaction.

```mermaid
sequenceDiagram
    actor Shopper
    participant Security as Spring Security
    participant Orders as OrderController
    participant Checkout as CheckoutService
    participant DB as PostgreSQL

    Shopper->>Security: GET /checkout
    alt not signed in
        Security-->>Shopper: sign in, then back to /checkout
    end
    Security->>Orders: GET /checkout, signed in
    Orders-->>Shopper: review page
    Shopper->>Orders: POST /checkout (CSRF token)
    Orders->>Checkout: checkout(username, cart)
    Checkout->>DB: begin transaction
    loop each game, in product-id order
        Checkout->>DB: UPDATE product SET stock = stock - n<br/>WHERE id = ? AND stock >= n
        alt no row updated
            Checkout->>DB: roll back
            Checkout-->>Shopper: back to cart, "Not enough stock"
        end
    end
    Checkout->>DB: insert order and lines, commit
    Orders->>Orders: empty the session cart
    Orders-->>Shopper: redirect to /orders/{id}
```

- The conditional `UPDATE` means two buyers can't both get the last copy.
- Games are updated in product-id order, so concurrent checkouts lock rows in the same order and can't deadlock.
- The cart is cleared only after the commit, so a failed checkout leaves it intact.

## Not production-ready

This is a practice project. A real deployment would also need:

- a payment provider (for example Stripe) and order states such as pending and paid
- secrets outside the repo, and no seed accounts
- a shared session store (Spring Session with Redis) to run more than one instance
- new migrations only, instead of editing existing ones
- Actuator health checks and metrics, and login rate limiting
- order and password-reset emails
- self-hosted cover images instead of Steam's CDN

## History

| Date | Version |
| --- | --- |
| Sep 2022 | Coursework: NetBeans, Servlets, JSP, SQL Server over JDBC |
| Jul 2025 | Moved to Maven, added CI and a README |
| Aug 2026 | Switched to SQLite, new look |
| Dec 2026 | Version 2: Spring Boot, PostgreSQL, Spring Security, HTMX |

The JSP version is kept under the [`v1-jsp`](../../tree/v1-jsp) tag. [Screenshot](docs/legacy/screenshots/gameshop-home.png).

| JSP version | Version 2 |
| --- | --- |
| 18 servlets, one per action | one controller per feature |
| `DAO.java` holds every SQL query | a Spring Data repository per entity; `JdbcClient` for Discover's reports |
| JDBC connections opened by hand, schema from a script | connection pool, Flyway migrations |
| session check copied into each servlet | one `SecurityConfig` |
| plain-text passwords | BCrypt |
| prices as `double` | `BigDecimal` |
| checkout on a GET request, stock never reduced | POST with CSRF, stock taken in the same transaction |
| JSP and JSTL includes | Thymeleaf layouts and HTMX |
| Google Charts via `ChartServlet` | CSS bars on the dashboard |
| WAR deployed to Tomcat | `./mvnw spring-boot:run`, embedded Tomcat |
| no tests | unit and MockMvc tests, CI |

## How this was built

Version 2 was written with Claude Code; I decided what to build and reviewed each step. [`docs/ai-review-notes.md`](docs/ai-review-notes.md) lists what I changed or rejected and the bugs that testing caught. [`CLAUDE.md`](CLAUDE.md) has the conventions for working on the code.

## Credits

Game names, covers and Steam data belong to their publishers and Valve. Covers load from Steam's CDN. Checkout doesn't take payment.
