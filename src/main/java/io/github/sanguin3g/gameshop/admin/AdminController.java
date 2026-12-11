package io.github.sanguin3g.gameshop.admin;

import io.github.sanguin3g.gameshop.account.AccountException;
import io.github.sanguin3g.gameshop.account.AccountService;
import io.github.sanguin3g.gameshop.account.Role;
import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductForm;
import io.github.sanguin3g.gameshop.catalog.ShelfFilter;
import io.github.sanguin3g.gameshop.catalog.ProductInUseException;
import io.github.sanguin3g.gameshop.order.OrderService;
import io.github.sanguin3g.gameshop.order.ProductSales;
import io.github.sanguin3g.gameshop.catalog.Category;
import io.github.sanguin3g.gameshop.steam.SteamException;
import io.github.sanguin3g.gameshop.steam.SteamGame;
import io.github.sanguin3g.gameshop.steam.SteamStore;
import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Shop management. Only ADMIN accounts get here: SecurityConfig guards /admin/**. */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final CatalogService catalog;
    private final OrderService orders;
    private final AccountService accounts;
    private final DashboardService dashboard;
    private final SteamStore steam;

    public AdminController(CatalogService catalog, OrderService orders, AccountService accounts,
                           DashboardService dashboard, SteamStore steam) {
        this.catalog = catalog;
        this.orders = orders;
        this.accounts = accounts;
        this.dashboard = dashboard;
        this.steam = steam;
    }

    /** The right-hand rail, and the sidebar badge on "Games". Added to every admin page. */
    @ModelAttribute
    public void shell(Model model) {
        ShopRail rail = dashboard.rail();
        model.addAttribute("rail", rail);
        model.addAttribute("lowStockCount", rail.lowStock() + rail.soldOut());
    }

    @GetMapping
    public String dashboard(Model model) {
        List<ProductSales> bestSellers = orders.bestSellers(5);
        long topUnits = bestSellers.stream().mapToLong(ProductSales::unitsSold).max().orElse(1);
        model.addAttribute("bestSellers", bestSellers);
        model.addAttribute("topUnits", topUnits); // for the bar widths
        model.addAttribute("lowStock", catalog.lowStock());
        model.addAttribute("stats", dashboard.stats());
        model.addAttribute("recentOrders", orders.summaries(0, 6).getContent());
        return "admin/dashboard";
    }

    // ---- orders ----

    @GetMapping("/orders")
    public String orders(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("orders", orders.summaries(page - 1, 20));
        return "admin/orders";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable Long id, Model model) {
        model.addAttribute("order", orders.findForAdmin(id));
        return "admin/order";
    }

    // ---- games ----

    @GetMapping("/products")
    public String products(@RequestParam(defaultValue = "1") int page,
                           @RequestParam(defaultValue = "") String q,
                           @RequestParam(defaultValue = "all") String show, Model model) {
        ShelfFilter filter = ShelfFilter.from(show);
        model.addAttribute("products", catalog.adminPage(page - 1, q, filter));
        model.addAttribute("q", q.strip());
        model.addAttribute("filter", filter);
        model.addAttribute("filters", ShelfFilter.values());
        model.addAttribute("counts", catalog.shelfCounts());
        return "admin/products";
    }

    @GetMapping("/products/new")
    public String newProduct(Model model) {
        return showForm(model, ProductForm.empty(), null);
    }

    // ---- Steam ----

    @GetMapping("/products/import")
    public String importPage() {
        return "admin/steam-import";
    }

    /** Looks the game up on Steam and opens the usual form, filled in, for the admin to check and save. */
    @PostMapping("/products/import")
    public String importFromSteam(@RequestParam String steamLink, Model model, RedirectAttributes flash) {
        try {
            int appId = SteamStore.parseAppId(steamLink);
            var existing = catalog.findBySteamAppId(appId);
            if (existing.isPresent()) {
                flash.addFlashAttribute("success", existing.get().getName() + " is already in the shop.");
                return "redirect:/admin/products/" + existing.get().getId() + "/edit";
            }
            SteamGame game = steam.fetch(appId);
            Long categoryId = guessCategory(game);
            Long baseGameId = null;
            if (game.isAddOn()) {
                // An add-on needs its game in the shop first; it goes on the same shelf.
                Product base = catalog.findBySteamAppId(game.baseAppId()).orElseThrow(() -> new SteamException(
                        game.name() + " is an add-on for " + game.baseName() + ". Add " + game.baseName() + " first."));
                baseGameId = base.getId();
                categoryId = base.getCategory().getId();
            }
            var form = new ProductForm(game.name(), game.imageUrl(), game.price(), categoryId,
                    game.releaseDate(), null, 0, game.description(), false, appId, baseGameId, null);
            model.addAttribute("fromSteam", game);
            return showForm(model, form, null);
        } catch (SteamException e) {
            model.addAttribute("steamLink", steamLink);
            model.addAttribute("error", e.getMessage());
            return "admin/steam-import";
        }
    }

    /** Refills name, cover, description and release date from Steam. Price, stock and rating stay the shop's own. */
    @PostMapping("/products/{id}/steam")
    public String refreshFromSteam(@PathVariable Long id, Model model, RedirectAttributes flash) {
        Product product = catalog.product(id);
        if (product.getSteamAppId() == null) {
            flash.addFlashAttribute("error", "Add the game's Steam app id first.");
            return "redirect:/admin/products/" + id + "/edit";
        }
        try {
            SteamGame game = steam.fetch(product.getSteamAppId());
            var current = ProductForm.from(product);
            var form = new ProductForm(game.name(), game.imageUrl(), current.price(), current.categoryId(),
                    game.releaseDate() != null ? game.releaseDate() : current.releaseDate(), current.rating(),
                    current.stock(), game.description(), current.staffPick(), current.steamAppId(),
                    current.baseGameId(), current.aiContent());
            model.addAttribute("fromSteam", game);
            return showForm(model, form, id);
        } catch (SteamException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/products/" + id + "/edit";
        }
    }

    /** Steam genres to this shop's shelves. The first match wins, so the more specific genres come first. */
    private Long guessCategory(SteamGame game) {
        var shelfFor = java.util.Map.of("RPG", "Role-playing", "Strategy", "Strategy", "Racing", "Racing",
                "Simulation", "Simulation", "Action", "Action", "Adventure", "Adventure", "Indie", "Indie");
        var order = List.of("RPG", "Strategy", "Racing", "Simulation", "Action", "Adventure", "Indie");
        return order.stream()
                .filter(game.genres()::contains)
                .map(shelfFor::get)
                .flatMap(name -> catalog.categories().stream().filter(c -> c.getName().equals(name)))
                .map(Category::getId)
                .findFirst()
                .orElse(null);
    }

    @PostMapping("/products")
    public String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult errors,
                         Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return showForm(model, form, null);
        }
        Product product;
        try {
            product = catalog.create(form);
        } catch (IllegalArgumentException e) {
            errors.rejectValue("baseGameId", "invalid", e.getMessage());
            return showForm(model, form, null);
        }
        flash.addFlashAttribute("success", product.getName() + " was added.");
        return "redirect:/admin/products";
    }

    @GetMapping("/products/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {
        return showForm(model, ProductForm.from(catalog.product(id)), id);
    }

    @PostMapping("/products/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") ProductForm form,
                         BindingResult errors, Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return showForm(model, form, id);
        }
        try {
            catalog.update(id, form);
        } catch (IllegalArgumentException e) {
            errors.rejectValue("baseGameId", "invalid", e.getMessage());
            return showForm(model, form, id);
        }
        flash.addFlashAttribute("success", form.name() + " was saved.");
        return "redirect:/admin/products";
    }

    /** Inline stock edit in the table: HTMX posts here when the number changes. */
    @PostMapping("/products/{id}/stock")
    public String changeStock(@PathVariable Long id, @RequestParam int stock, HttpServletRequest request,
                              Model model, RedirectAttributes flash) {
        String message;
        try {
            message = "Saved: " + catalog.changeStock(id, stock).getStock() + " in stock";
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        }
        if (Htmx.isPartial(request)) {
            model.addAttribute("message", message);
            return "admin/stock-status";
        }
        flash.addFlashAttribute("success", message);
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes flash) {
        try {
            catalog.delete(id);
            flash.addFlashAttribute("success", "The game was deleted.");
        } catch (ProductInUseException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/products";
    }

    private String showForm(Model model, ProductForm form, Long productId) {
        // After a failed submit the bound form and its errors are already in the model. Putting the
        // form in again would replace it and Spring would drop the error messages with it.
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", form);
        }
        model.addAttribute("productId", productId);
        model.addAttribute("categories", catalog.categories());
        model.addAttribute("games", catalog.games());
        return "admin/product-form";
    }

    // ---- accounts ----

    @GetMapping("/accounts")
    public String accounts(Model model) {
        model.addAttribute("accounts", accounts.all());
        model.addAttribute("roles", Role.values());
        return "admin/accounts";
    }

    @PostMapping("/accounts/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam Role role, Principal principal,
                             RedirectAttributes flash) {
        try {
            accounts.changeRole(id, role, principal.getName());
            flash.addFlashAttribute("success", "Role updated.");
        } catch (AccountException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/accounts";
    }

    @PostMapping("/accounts/{id}/delete")
    public String deleteAccount(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        try {
            accounts.delete(id, principal.getName());
            flash.addFlashAttribute("success", "Account removed.");
        } catch (AccountException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/accounts";
    }
}
