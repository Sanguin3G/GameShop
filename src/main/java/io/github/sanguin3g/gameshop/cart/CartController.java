package io.github.sanguin3g.gameshop.cart;

import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Cart pages. Every action works as a plain form post (redirect afterwards), and HTMX upgrades
 * it to an in-place update when JavaScript is on. Problems (sold out, too many copies) are
 * turned into messages by WebAdvice.
 */
@Controller
@RequestMapping("/cart")
public class CartController {

    private final Cart cart;
    private final CartService cartService;
    private final CatalogService catalog;

    public CartController(Cart cart, CartService cartService, CatalogService catalog) {
        this.cart = cart;
        this.cartService = cartService;
        this.catalog = catalog;
    }

    @GetMapping
    public String cart(Model model) {
        model.addAttribute("view", cartService.view(cart));
        return "cart/cart";
    }

    @PostMapping("/add")
    public String add(@RequestParam Long productId, @RequestParam(defaultValue = "1") int quantity,
                      HttpServletRequest request, Model model, RedirectAttributes flash) {
        cartService.add(cart, productId, quantity);
        String message = "Added " + quantity + " × " + catalog.product(productId).getName() + " to your cart.";

        if (Htmx.isPartial(request)) {
            model.addAttribute("success", message);
            model.addAttribute("cartCount", cart.itemCount()); // the advice computed it before the add
            return "cart/htmx-added";
        }
        flash.addFlashAttribute("success", message);
        return "redirect:/games/" + productId;
    }

    /** +, − and Remove on the cart page all post here; a quantity of 0 removes the line. */
    @PostMapping("/update")
    public String update(@RequestParam Long productId, @RequestParam int quantity,
                         HttpServletRequest request, Model model) {
        cartService.setQuantity(cart, productId, quantity);

        if (Htmx.isPartial(request)) {
            model.addAttribute("view", cartService.view(cart));
            model.addAttribute("cartCount", cart.itemCount());
            return "cart/htmx-updated";
        }
        return "redirect:/cart";
    }
}
