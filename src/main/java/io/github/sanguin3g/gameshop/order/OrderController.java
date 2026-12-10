package io.github.sanguin3g.gameshop.order;

import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.CartService;
import io.github.sanguin3g.gameshop.cart.CartView;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Checkout and order history. All of these need a login (see SecurityConfig). */
@Controller
public class OrderController {

    private final Cart cart;
    private final CartService cartService;
    private final CheckoutService checkoutService;
    private final OrderService orderService;

    public OrderController(Cart cart, CartService cartService, CheckoutService checkoutService,
                           OrderService orderService) {
        this.cart = cart;
        this.cartService = cartService;
        this.checkoutService = checkoutService;
        this.orderService = orderService;
    }

    /**
     * A review page before paying. Also where a guest lands after logging in from the cart,
     * so the login redirect has a GET page to return to.
     */
    @GetMapping("/checkout")
    public String review(Model model) {
        CartView view = cartService.view(cart);
        if (view.isEmpty()) {
            return "redirect:/cart";
        }
        model.addAttribute("view", view);
        return "orders/checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(Principal principal, RedirectAttributes flash) {
        Order order = checkoutService.checkout(principal.getName(), cart);
        cart.clear(); // only reached when the transaction committed
        flash.addFlashAttribute("success", "Thanks! Order #" + order.getId() + " is confirmed.");
        return "redirect:/orders/" + order.getId();
    }

    @GetMapping("/orders")
    public String history(Principal principal, Model model) {
        model.addAttribute("orders", orderService.history(principal.getName()));
        return "orders/list";
    }

    @GetMapping("/orders/{id}")
    public String order(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("order", orderService.find(id, principal.getName()));
        return "orders/detail";
    }
}
