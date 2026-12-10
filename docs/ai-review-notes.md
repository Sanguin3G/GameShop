# AI review notes

Version 2 was written with Claude Code. I decided what to build and reviewed each step. This file records what I changed or rejected, the bugs testing caught in generated code, and the decisions I should be able to explain. Commit hashes show where each fix landed.

## Changed after my review

| Problem | Change | Commit |
| --- | --- | --- |
| Rebuilding with microservices, Kafka or Vue was on the table | Kept one Spring Boot app with Thymeleaf and HTMX: the goal is basics I can explain line by line | |
| Dark mode looked like a sepia reading filter | Real dark theme: layered slate, brighter green for contrast | `21d33c4` |
| UI looked like a default Bootstrap template | Shop-specific details (price stickers, till receipt, shelf labels, ledger tables), kept functional and light | `ae9518a`, `e5a5da8` |
| All DLC on one long game page | Add-ons tab; long sections fold away | `d7d3124` |
| "AI content" notice could cover any AI use | Only content players see or hear (art, voices, music, writing). AI-assisted development is excluded, and the admin form says so | `d7d3124` |
| Search on the right made the header lopsided | Search opens in its own row; compact avatar menu; section links next to the logo | `4680801` |
| AI co-author trailers in commits | Removed; CLAUDE.md and this file document how the project was built | |
| `-XX:+UseCompactObjectHeaders` added on a recommendation | Kept only after measuring: 9% less live heap on this app, all tests pass | "Add MockMvc tests and CI" |

Steam's API doesn't return the AI disclosure, and scraping the store page would mean bypassing its age check. The admin enters it from the Steam page instead.

## Caught while testing

| Bug | Cause | Fix | Commit |
| --- | --- | --- | --- |
| "In stock" badge showed on add-on rows | `th:replace` runs before `th:unless` on the same element | Condition moved to a wrapping `th:block` | `d7d3124` |
| Empty notice list never hidden | `:empty` fails when Thymeleaf leaves whitespace | `:not(:has(li))` | `d7d3124` |
| Cart could throw `LazyInitializationException` | Open-in-view is off; the cart read related rows lazily | `findByIdIn` with `@EntityGraph` | `4680801` |
| Admin Games list returned 500 | Thymeleaf map lookup can't convert an enum key | Map keyed by name | `e5a5da8` |
| Admin username wrapped one letter per line | New `.who` class clashed with the sidebar's | Renamed to `.person` | `e5a5da8` |
| Receipt date printed as "thg 12 10, 2026" | Dates followed the browser's language (Vietnamese) | Locale fixed to `en_US` | `b1979d7` |
| About page claimed MockMvc and CI before they existed, and that v1 required sign-in for the cart | Text written ahead of the code; the v1 code shows guests could always use the cart | Claims corrected | `57090e8`, `9376a3b` |
| `./mvnw` would fail on Linux CI | `mvnw` was committed without the execute bit | `git update-index --chmod=+x mvnw` | "Add MockMvc tests and CI" |
| Trailers had no quality picker in Chrome | Chrome now plays HLS natively, so the "native first" check skipped hls.js | hls.js first, native only where it can't run | "Add a media slideshow, Steam reviews and 16 games" |
| News snippets showed a stray `\` | Steam escapes brackets meant as text (`\[RC:EA:04]`); stripping BBCode left the backslash | Escaped brackets kept as text, with a unit test | "Add a media slideshow, Steam reviews and 16 games" |
| Profile pages stopped the app from starting | `showcase.position` was `SMALLINT`; Hibernate expects `INTEGER` for an `@OrderColumn` | Column made `INT` | "Add player profiles, reviews and icons" |
| Game page failed to render after adding reviews | A Thymeleaf text literal used SQL-style `''` for an apostrophe | Escaped as `\'` | "Add player profiles, reviews and icons" |
| Saving a profile reshuffled the favourites | Ticked boxes post in library order, not in the order shown | Kept games keep their place, new picks go last; unit test | "Add player profiles, reviews and icons" |
| Game page scrolled sideways on phones | Bootstrap's `g-5` gutter is wider than the container padding at 375px | `g-4 g-lg-5` | "Add player profiles, reviews and icons" |
| Deadlock couldn't be added | `release_date` was `NOT NULL`; Valve hasn't announced a date | Column made optional; pages show "not announced", Newest sorts it last | "Add a media slideshow, Steam reviews and 16 games" |

## Decisions to be able to explain

- **Conditional stock update.** `UPDATE ... SET stock = stock - n WHERE id = ? AND stock >= n` instead of read-then-save. Two buyers can't both get the last copy. (`c9db43f`)
- **Lock order.** Checkout takes games in product-id order, so concurrent checkouts can't deadlock. (`c9db43f`)
- **`BigDecimal` for money.** The JSP version used `double`, where 0.1 + 0.2 ≠ 0.3. (`f1c8be8`)
- **Open-in-view off.** Every page's queries are visible in its repository, not hidden in template rendering.
- **Checkout test isn't `@Transactional`.** It would share checkout's transaction, and the rollback it checks would never happen. It commits and cleans up instead.
