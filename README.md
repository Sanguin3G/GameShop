# GameShop

A small PC game store: 76 games, a cart you can fill without signing up, checkout, order history and a back office to run it. It started as my PRJ301 coursework at FPT University in 2022 (Servlets, JSP, SQL Server). This is version 2, rebuilt on Spring Boot 4 and Java 25.

![The shop's home page](docs/screenshots/shop-home.webp)

## The shop

The catalog is short on purpose. Every game has a shelf (category), a price sticker and a rating, and a few are staff picks, the games I keep coming back to.

**Game pages** pull live data from the Steam store next to our own: how many people are playing right now, review counts, Metacritic, trailers, screenshots, system requirements and patch news. If Steam is slow or down, the page still works and shows our own details. DLC is sold as add-ons on its game's page instead of cluttering the catalog.

![A game page with Steam data and its add-ons tab](docs/screenshots/game-page.webp)

Before you buy, the page says what Steam's buy button doesn't make obvious: whether the game opens another launcher (Ubisoft Connect, the EA app and so on), needs a separate account, has extra DRM, or uses AI-generated content. That last one only covers what players see or hear (art, voices, music, writing). AI tools the developers used while building the game don't count, and the admin form says so.

**Search** opens under the header and suggests as you type. Games come before their add-ons, and a name that starts with what you typed beats one that only contains it.

![Live search suggestions for "witcher"](docs/screenshots/search.webp)

**Discover** deals you a crate of twelve games, one at a time, each with a note saying why it's there: "4 players who own Lethal Company picked this up too", or "from the Horror shelf, where Resident Evil 4 lives". It learns from what you own, what's in your cart and what you mark as *Into it*. There's no model behind it, just a few SQL queries and a scoring function you can read in [`DiscoverService`](src/main/java/io/github/sanguin3g/gameshop/discover/DiscoverService.java).

![Discover, one game at a time](docs/screenshots/discover.webp)

**The cart** prints as a till receipt. You only sign in at checkout, and stock is checked and taken in the same transaction as the order, so two people can't both buy the last copy.

![The cart with its receipt](docs/screenshots/cart.webp)

Everything works on a phone, in light or dark, and follows your system theme until you pick one.

<img src="docs/screenshots/game-page-phone-dark.webp" alt="A game page on a phone in dark mode" width="300">

## The back office

Sign in as the admin and you get a different layout: a sidebar, a rail on the right with what the shop is running on and how well stocked the shelves are, and a dashboard that starts with what happened today.

![The admin dashboard](docs/screenshots/admin-dashboard.webp)

The games list is a ledger. Filter it to what needs restocking, type a new stock number and it saves on its own (HTMX, no Save button). Adding a game usually means pasting its Steam link. Name, cover, description, release date and price come from the store page; you pick the shelf, rating and stock. Paste a DLC and it gets attached to its base game, as long as that game is already in the shop.

![The games ledger filtered to low stock, in dark mode](docs/screenshots/admin-games-dark.webp)

While you edit a game, the card on the right shows it the way shoppers will see it on the shelf.

![Editing a game, with a live preview of its shop card](docs/screenshots/admin-editor.webp)

Orders open as the receipt the customer got, at the prices they paid, whatever the shop charges now.

![An order as a receipt](docs/screenshots/admin-order.webp)

## Running it

You need JDK 25 and Docker. Maven comes with the project (`mvnw`).

```sh
docker compose up -d     # PostgreSQL 18 on localhost:5434
./mvnw spring-boot:run   # the shop on http://localhost:8080
```

On first start Flyway creates the tables and loads the catalog, 13 customers and about three months of orders. To start over with fresh data, drop the volume: `docker compose down -v`, then `up -d` again.

Demo accounts:

| Account | Password | |
| --- | --- | --- |
| `maya.chen` | `gamer123` | a customer with orders, so Discover has something to go on |
| `admin@gamestore.com` | `admin123` | the back office |

These are for trying it out locally. Passwords are stored as BCrypt hashes, but the seeded ones are public, so don't deploy with them.

Settings come from environment variables, with defaults that match `compose.yaml`:

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5434/gameshop` |
| `DB_USERNAME` / `DB_PASSWORD` | `gameshop` / `gameshop` |
| `REMEMBER_ME_KEY` | a dev-only key; set a long random one anywhere else |

Port 5434 is there because 5432 and 5433 were already taken on my machine. Change it in `compose.yaml` and `DB_URL` if you like.

## How it's put together

One Spring Boot app, server-rendered. Code is grouped by feature rather than by layer, so everything about the cart lives in `cart/`:

```text
src/main/java/io/github/sanguin3g/gameshop/
├── account/    sign-up, password change, the Account entity
├── admin/      back office pages, dashboard numbers
├── cart/       the session cart and its rules (stock, limits)
├── catalog/    games, shelves, search, add-ons
├── discover/   the crate and how picks are scored
├── order/      checkout and order history
├── security/   Spring Security setup
├── steam/      talks to the Steam store, with caching and timeouts
└── web/        small helpers the templates share
```

A few choices worth knowing about:

- **Thymeleaf and HTMX instead of a JavaScript framework.** Pages are plain HTML from the server. HTMX swaps in small pieces, like the cart count or a saved stock number, and the forms underneath are ordinary forms, so they still post if HTMX doesn't load. The rest is about 200 lines of plain JavaScript in `app.js`: the theme switch, search keys, Discover's arrow keys.
- **Open-in-view is off.** Templates can't trigger lazy database loads, so each page's queries are written out in its repository (`@EntityGraph`) and there are no surprise N+1 queries.
- **Money is `BigDecimal`**, never `double`.
- **Flyway owns the schema.** Hibernate only checks that the entities match it.
- **Steam is optional.** Calls have short timeouts and are cached (details for 30 minutes, player counts for 5). The Steam tabs load after the page, so a slow Steam never holds up the price and the Add to cart button.
- **The cart lives in the session**, so guests can shop. It becomes the order at checkout, after sign-in.

### Checkout, step by step

Checkout is the one place where money and stock change together, so it's all one transaction. Either everything happens or nothing does.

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
    Orders-->>Shopper: review page with the receipt
    Shopper->>Orders: POST /checkout (with CSRF token)
    Orders->>Checkout: checkout(username, cart)
    Checkout->>DB: begin transaction
    loop each game, in product-id order
        Checkout->>DB: UPDATE product SET stock = stock - n<br/>WHERE id = ? AND stock >= n
        alt no row updated
            Checkout->>DB: roll back everything
            Checkout-->>Shopper: back to the cart: "Not enough stock"
        end
    end
    Checkout->>DB: insert the order and its lines, commit
    Orders->>Orders: empty the session cart
    Orders-->>Shopper: redirect to /orders/{id}
```

Taking games in product-id order means two checkouts that share games lock the rows in the same order, so they can't deadlock each other. The cart is only emptied after the commit, so a failed checkout leaves it as it was.

## Tests

```sh
./mvnw test
```

Unit tests cover checkout and stock rules, the Discover scoring, search ranking and parsing Steam data. `GameShopApplicationTests` starts the whole app, so it needs the database from `docker compose up -d`.

## What I'd do before running it for real

This is a practice project and stops short of a real store on purpose. Before real customers, I'd:

- take real payments through a provider such as Stripe, with orders that go from pending to paid when its webhook confirms
- keep secrets (database password, `REMEMBER_ME_KEY`) out of the repo and drop the seeded accounts
- move sessions to a shared store (Spring Session with Redis), so more than one instance can run and a restart doesn't empty carts
- stop editing the existing migrations and only add new ones
- add Spring Boot Actuator for health checks and metrics, and limit login attempts
- send order confirmation and password-reset emails
- host cover images myself instead of linking to Steam's CDN

## History

| When | What |
| --- | --- |
| Sep 2022 | Coursework: NetBeans, Servlets, JSP and SQL Server over plain JDBC |
| Jul 2025 | Moved to a Maven build, added a GitHub Actions workflow and a README |
| Aug 2026 | Swapped SQL Server for SQLite so it ran with nothing to install, new look |
| Dec 2026 | Version 2: Spring Boot, PostgreSQL, Spring Security, HTMX |

The JSP version is kept under the [`v1-jsp`](../../tree/v1-jsp) tag if you want to compare. This is how it looked just before the rewrite:

<img src="docs/legacy/screenshots/gameshop-home.png" alt="The JSP version's home page" width="600">

### What changed from the JSP version

| JSP version (`v1-jsp`) | Version 2 |
| --- | --- |
| 18 servlets, one per action (`AddServlet`, `DeleteServlet`, `PurchaseServlet`...) | one controller per feature (`CatalogController`, `CartController`, `AdminController`...) |
| `DAO.java`, one class holding every SQL query | a Spring Data repository per entity, plus `JdbcClient` for Discover's report queries |
| `DBContext` opening JDBC connections, schema from a script run by hand | Spring Boot's connection pool, Flyway migrations |
| the session check copied into each servlet | `SecurityConfig`, one place that says who can open what |
| passwords stored as typed | BCrypt hashes |
| prices as `double` | `BigDecimal` |
| checkout on a GET request, stock never reduced | POST with a CSRF token, stock taken in the same transaction as the order |
| JSP and JSTL with `header.jsp` / `footer.jsp` includes | Thymeleaf layouts and HTMX |
| `ChartServlet` with Google Charts | a dashboard with plain CSS bars |
| a WAR deployed to Tomcat | `./mvnw spring-boot:run`, Tomcat embedded |
| no tests | JUnit and Mockito tests |

The shop's own Our story page (`/about`) tells it in more detail, with a side-by-side of what changed between the versions.

## How this was built

Most of version 2 was written with Claude Code, with me deciding what to build and reviewing each step. [`docs/ai-review-notes.md`](docs/ai-review-notes.md) lists what I changed or pushed back on, and the bugs that testing caught in generated code. [`CLAUDE.md`](CLAUDE.md) holds the conventions any contributor, human or not, should follow.

## Credits

Game names, covers and Steam data belong to their publishers and Valve. Covers are loaded from Steam's CDN, not stored here. This is a student project, not a real store: checkout doesn't take payment.
