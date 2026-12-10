# AI review notes

Most of version 2 was written with Claude Code. I decided what to build, reviewed each step and pushed back when something was wrong or not what I wanted. This file keeps track of those moments: what the generated code did, what changed, and why. Commit hashes point at where the fix landed.

## Things I changed after review

**Scope: no microservices, no Vue.** The first plans leaned towards a bigger setup. I kept it to one Spring Boot app with Thymeleaf and HTMX, because the point was to show the basics properly, not a stack I couldn't explain line by line. Kafka, JWT, Kubernetes and a JavaScript framework stayed out.

**Dark mode looked like a reading-mode filter.** The first dark theme was a warm, sepia version of the light one. Dark mode should still look like dark mode, just with the shop's personality, so it became layered slate with the green brightened for contrast. (`21d33c4`)

**Flat, default-looking UI.** Early pages looked like any Bootstrap template. The shop now has its own details: price stickers, a till receipt for the cart, shelf labels for stock, a ledger for admin tables. The rule I set was personality without getting in the way, and nothing bloated. (`ae9518a`, `e5a5da8`)

**DLC dumped onto one long page.** The first take on add-ons stacked everything on the game page. They moved into their own tab, and the long sections (languages, content warnings) fold away. (`d7d3124`)

**AI-generated content vs AI-assisted development.** The before-you-buy notices flag games that use AI-generated content. I made sure that only covers what players see or hear (art, voices, music, writing). A studio using a coding assistant is a different thing and doesn't get a label. The admin form spells this out so nobody fills it in wrong. Steam's API doesn't return the disclosure, and scraping the store page would mean getting past its age check, so it's entered by hand from the Steam page. (`d7d3124`)

**Search stuck on the right of the header.** It looked lopsided. Search got its own row that opens under the header, the account became a small avatar with a menu, and the section links moved next to the logo, since the right side was already full. (`4680801`)

**No AI co-author lines in commits.** Claude Code adds a `Co-Authored-By` trailer by default. I turned that off. CLAUDE.md and this file already show how the project was built.

## Caught while testing

These were bugs in generated code that turned up when the pages were checked in a browser, on a phone and in both themes.

**A badge that ignored its condition.** "In stock" showed on add-on rows where it was meant to be hidden. In Thymeleaf, `th:replace` runs before `th:unless` on the same element, so the condition never applied. It's now wrapped in a `th:block` that carries the condition. (`d7d3124`)

**A CSS rule that never matched.** `.catches:empty` was meant to hide an empty notice list, but Thymeleaf leaves whitespace inside, and `:empty` doesn't count whitespace as empty. Switched to `:not(:has(li))`. (`d7d3124`)

**The cart could crash on lazy loading.** With open-in-view off, a template can't load related rows. The cart reads each game's category and base game, so it got its own query that fetches both up front (`findByIdIn` with `@EntityGraph`). (`4680801`)

**The admin Games list returned a 500.** The filter counts were a map keyed by an enum, and Thymeleaf's map lookup couldn't convert the key. The map is keyed by name now. (`e5a5da8`)

**A class name collision.** A new `.who` class for customer names clashed with one the admin sidebar already used, and the signed-in username wrapped one letter per line. Renamed to `.person`. (`e5a5da8`)

**Dates in the wrong language.** The receipt printed "thg 12 10, 2026" because dates followed the browser's language, and this machine's browser is Vietnamese. The shop is English-only, so the locale is fixed. (`b1979d7`)

**The About page overclaimed.** It said the tests used MockMvc and ran in CI before either existed, and that version 1 made you sign in before adding to the cart. The JSP code shows guests could always use the cart. Both claims came out, and the page now says what the tests actually do. (`57090e8` and the commit after it)

## Worth being able to explain

Not mistakes, but choices I should be able to defend if asked.

- **Stock is taken with a conditional UPDATE** (`... where stock >= :quantity`) instead of reading the stock and then saving. If two people buy the last copy at once, only one update succeeds. (`c9db43f`)
- **Games are taken in product-id order at checkout,** so two checkouts that share games lock rows in the same order and can't deadlock. (`c9db43f`)
- **Prices are `BigDecimal`.** The JSP version used floating point, where 0.1 + 0.2 isn't 0.3. (`f1c8be8`)
- **Open-in-view is off,** so every page's queries are visible in its repository instead of happening by accident in a template.
