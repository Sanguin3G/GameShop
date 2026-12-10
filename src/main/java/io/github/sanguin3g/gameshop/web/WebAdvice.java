package io.github.sanguin3g.gameshop.web;

import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.cart.CartException;
import io.github.sanguin3g.gameshop.cart.EmptyCartException;
import io.github.sanguin3g.gameshop.cart.OutOfStockException;
import io.github.sanguin3g.gameshop.cart.QuantityLimitException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Applies to every controller: puts the cart badge count in the model and turns cart problems
 * into a friendly message instead of an error page.
 * (Missing games and orders are handled by @ResponseStatus(NOT_FOUND) on their exceptions.)
 */
@ControllerAdvice
public class WebAdvice {

    private final Cart cart;

    public WebAdvice(Cart cart) {
        this.cart = cart;
    }

    @ModelAttribute("cartCount")
    public int cartCount() {
        return cart.itemCount();
    }

    /** Which part of the shop the page belongs to, so the header can mark it ("browse", "discover", ...). */
    @ModelAttribute("section")
    public String section(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.startsWith("/discover")) return "discover";
        if (path.startsWith("/about")) return "about";
        if (path.equals("/") || path.startsWith("/games")) return "browse";
        return "";
    }

    @ExceptionHandler(CartException.class)
    public String cartProblem(CartException problem, HttpServletRequest request, HttpServletResponse response,
                              Model model, RedirectAttributes flash) {
        // CartException is sealed, so this switch must cover every kind: adding a new one without
        // a title here is a compile error, not a blank message at runtime.
        String title = switch (problem) {
            case EmptyCartException _ -> "Nothing to check out";
            case OutOfStockException _ -> "Not enough stock";
            case QuantityLimitException _ -> "Quantity limit";
        };
        String message = title + ": " + problem.getMessage();

        if (Htmx.isPartial(request)) {
            // Show the message in the page's flash area, whatever element the request targeted.
            response.setHeader("HX-Retarget", "#flash");
            response.setHeader("HX-Reswap", "innerHTML");
            model.addAttribute("error", message);
            return "layout :: messages";
        }
        flash.addFlashAttribute("error", message);
        return "redirect:/cart";
    }
}
