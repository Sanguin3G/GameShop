package io.github.sanguin3g.gameshop.admin;

import io.github.sanguin3g.gameshop.account.AccountException;
import io.github.sanguin3g.gameshop.account.AccountService;
import io.github.sanguin3g.gameshop.account.Role;
import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductForm;
import io.github.sanguin3g.gameshop.catalog.ProductInUseException;
import io.github.sanguin3g.gameshop.order.OrderService;
import io.github.sanguin3g.gameshop.order.ProductSales;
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

    public AdminController(CatalogService catalog, OrderService orders, AccountService accounts,
                           DashboardService dashboard) {
        this.catalog = catalog;
        this.orders = orders;
        this.accounts = accounts;
        this.dashboard = dashboard;
    }

    /** The sidebar badge on "Games": how many are at 5 copies or fewer. Added to every admin page. */
    @ModelAttribute("lowStockCount")
    public long lowStockCount() {
        return catalog.lowStock().size();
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
    public String products(@RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("products", catalog.adminPage(page - 1));
        return "admin/products";
    }

    @GetMapping("/products/new")
    public String newProduct(Model model) {
        return showForm(model, ProductForm.empty(), null);
    }

    @PostMapping("/products")
    public String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult errors,
                         Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return showForm(model, form, null);
        }
        Product product = catalog.create(form);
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
        catalog.update(id, form);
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
