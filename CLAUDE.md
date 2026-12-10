# Working on GameShop

Notes for anyone changing this code, people or coding agents. The README covers what the shop does and how to run it.

## Commands

```sh
docker compose up -d        # PostgreSQL on localhost:5434
./mvnw spring-boot:run      # app on :8080, devtools restarts it when classes change
./mvnw test                 # needs the database up (one test boots the whole app)
./mvnw -q process-resources # after editing templates, CSS or JS while the app runs
```

The running app serves templates and static files from `target/classes`, so edits under `src/main/resources` only show up after `process-resources` (or a build). Java changes need a compile, which triggers a devtools restart and signs everyone out.

The migrations in `db/migration` are still edited in place, since nothing is deployed yet. After changing V1 or V2, reset the database: `docker compose down -v && docker compose up -d`.

## Code

- Packages are features (`cart`, `catalog`, `order`...), not layers. Controllers stay thin; rules live in services.
- `spring.jpa.open-in-view` is off. A template can't lazy-load, so when a page needs `product.category` or `product.baseGame`, fetch it in the repository with `@EntityGraph`. A `LazyInitializationException` means a query is missing a path.
- Money is `BigDecimal`. Formatting goes through `Formats` (`@fmt` in templates), not inline patterns.
- The locale is fixed to `en_US`. Don't let dates follow the browser.
- HTMX requests get a fragment back, others a redirect; `Htmx.isPartial(request)` decides. Give every HTMX form a normal `action` as well, so it still posts without HTMX.
- Steam can be slow or down. Anything from `SteamStore` must have a fallback, and Steam data never blocks the price or the buy button.

## Templates

- `th:replace` runs before `th:if` on the same element. Put the condition on a wrapping `th:block`.
- `:empty` doesn't match an element that only holds whitespace, and Thymeleaf leaves whitespace. Use `:not(:has(...))`.
- Thymeleaf map lookups with an enum key fail (`counts[f]`). Key the map by name.
- Shared pieces live in `layout.html` (shop) and `admin/layout.html` (back office).

## Look and feel

The shop should have character, not a flat Material or Bootstrap-default look: price stickers, a till receipt for the cart, shelf labels for stock, a ledger for admin tables. Keep it functional and lean though. New UI should:

- work at 375px wide and on desktop, in light and dark (check both, `data-bs-theme`)
- use the CSS variables in `gameshop.css` (`--gs-*`) instead of new hex colours
- respect `prefers-reduced-motion`
- use plain, specific copy: say what a button does, explain how to fix an error, no filler

## AI content in the catalog

`Product.aiContent` is for content players see or hear (art, voices, music, writing), copied from the developer's Steam disclosure. AI tools used while making a game, like coding assistants, don't go there.

## Commits

Write commit messages in plain English about what changed and why. No AI co-author trailers or "generated with" lines in commits or pull requests.
