package io.github.sanguin3g.gameshop.catalog;

import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.CartService;
import io.github.sanguin3g.gameshop.community.ReviewForm;
import io.github.sanguin3g.gameshop.community.ReviewService;
import io.github.sanguin3g.gameshop.steam.SteamException;
import io.github.sanguin3g.gameshop.steam.SteamStore;
import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class CatalogController {

    private final CatalogService catalog;
    private final Cart cart;
    private final ReviewService reviews;
    private final SteamStore steam;

    public CatalogController(CatalogService catalog, Cart cart, SteamStore steam, ReviewService reviews) {
        this.catalog = catalog;
        this.cart = cart;
        this.steam = steam;
        this.reviews = reviews;
    }

    /**
     * The catalog. A normal request gets the whole page; an HTMX request (live search, sort,
     * paging) gets only the results fragment, which HTMX swaps into the page.
     */
    @GetMapping("/")
    public String catalog(CatalogQuery query, HttpServletRequest request, HttpServletResponse response, Model model) {
        List<Category> categories = catalog.categories();
        Page<Product> results = catalog.browse(query.category(), query.q(), query.sort(), query.page() - 1);

        model.addAttribute("query", query);
        model.addAttribute("results", results);
        model.addAttribute("categories", categories);
        model.addAttribute("sortOptions", SortOption.values());
        // Staff picks: three fanned out in the hero, all of them on their own shelf below it.
        model.addAttribute("staffPicks", query.isFiltered() || query.page() > 1 ? List.of() : catalog.staffPicks());
        model.addAttribute("currentCategory", categories.stream()
                .filter(c -> c.getId().equals(query.category()))
                .findFirst()
                .orElse(null));

        // The same URL returns a page or a fragment, so browsers must not cache one for the other.
        response.addHeader("Vary", "HX-Request");
        return Htmx.isPartial(request) ? "catalog/index :: results" : "catalog/index";
    }

    /** Live results under the header search, as you type. */
    @GetMapping("/search/suggest")
    public String suggest(@RequestParam(defaultValue = "") String q, Model model) {
        String term = q.strip();
        model.addAttribute("q", term);
        model.addAttribute("results", term.length() < 2
                ? new CatalogService.Suggestions(List.of(), 0) : catalog.suggest(term));
        return "catalog/suggest";
    }

    @GetMapping("/games/{id}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        Product product = catalog.product(id);
        model.addAttribute("product", product);
        if (product.isAddOn()) {
            // An add-on's page suggests the game's other add-ons, not other games.
            model.addAttribute("addOns", List.of());
            model.addAttribute("related", catalog.addOns(product.getBaseGame()).stream()
                    .filter(other -> !other.getId().equals(id)).toList());
        } else {
            model.addAttribute("addOns", catalog.addOns(product));
            model.addAttribute("related", catalog.related(product));
        }
        model.addAttribute("inCart", cart.quantityOf(id));
        model.addAttribute("maxQuantity", Math.min(product.getStock(), CartService.MAX_PER_PRODUCT));
        model.addAttribute("reviews", reviews.forGame(id, principal == null ? null : principal.getName()));
        if (!model.containsAttribute("reviewForm")) { // kept from a failed post (see CommunityController)
            model.addAttribute("reviewForm", ReviewForm.empty());
        }
        return "catalog/detail";
    }

    /**
     * The live Steam panel on a game page. The page asks for it with HTMX after it has loaded,
     * so the page itself never waits on Steam; if Steam is down, the panel just says so.
     */
    @GetMapping("/games/{id}/steam")
    public String steamPanel(@PathVariable Long id, Model model) {
        Product product = catalog.product(id);
        if (product.getSteamAppId() != null) {
            try {
                model.addAttribute("steam", steam.details(product.getSteamAppId()));
            } catch (SteamException e) {
                model.addAttribute("steamDown", true);
            }
        }
        return "catalog/steam-panel";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }
}
