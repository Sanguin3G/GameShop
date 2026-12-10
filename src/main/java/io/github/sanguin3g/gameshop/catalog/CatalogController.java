package io.github.sanguin3g.gameshop.catalog;

import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.CartService;
import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class CatalogController {

    private final CatalogService catalog;
    private final Cart cart;

    public CatalogController(CatalogService catalog, Cart cart) {
        this.catalog = catalog;
        this.cart = cart;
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

    @GetMapping("/games/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Product product = catalog.product(id);
        model.addAttribute("product", product);
        model.addAttribute("related", catalog.related(product));
        model.addAttribute("inCart", cart.quantityOf(id));
        model.addAttribute("maxQuantity", Math.min(product.getStock(), CartService.MAX_PER_PRODUCT));
        return "catalog/detail";
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }
}
