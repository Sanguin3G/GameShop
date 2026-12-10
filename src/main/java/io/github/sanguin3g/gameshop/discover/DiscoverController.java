package io.github.sanguin3g.gameshop.discover;

import io.github.sanguin3g.gameshop.cart.Cart;
import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The Discover page. Every button is a plain form post; HTMX upgrades them so only the board
 * (the crate and "your taste") is swapped, and without JavaScript the page simply reloads.
 */
@Controller
@RequestMapping("/discover")
public class DiscoverController {

    private final DiscoverService discover;
    private final Taste taste;
    private final Cart cart;

    public DiscoverController(DiscoverService discover, Taste taste, Cart cart) {
        this.discover = discover;
        this.taste = taste;
        this.cart = cart;
    }

    @GetMapping
    public String page(Principal principal, Model model) {
        return board(principal, model, null, false);
    }

    /** "Into it" on the top game of the crate, or a starter tapped in "your taste". */
    @PostMapping("/{id}/like")
    public String like(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean fromCrate,
                       Principal principal, Model model, HttpServletRequest request) {
        taste.like(id);
        if (fromCrate) {
            taste.dig();
        }
        return answer(principal, model, request, fromCrate ? "like" : null);
    }

    @PostMapping("/{id}/pass")
    public String pass(@PathVariable Long id, Principal principal, Model model, HttpServletRequest request) {
        taste.pass(id);
        taste.dig();
        return answer(principal, model, request, "pass");
    }

    @PostMapping("/{id}/forget")
    public String forget(@PathVariable Long id, Principal principal, Model model, HttpServletRequest request) {
        taste.forget(id);
        return answer(principal, model, request, null);
    }

    @PostMapping("/new-crate")
    public String newCrate(Principal principal, Model model, HttpServletRequest request) {
        taste.newCrate();
        return answer(principal, model, request, null);
    }

    private String answer(Principal principal, Model model, HttpServletRequest request, String moved) {
        if (!Htmx.isPartial(request)) {
            return "redirect:/discover";
        }
        return board(principal, model, moved, true);
    }

    /**
     * @param moved "like" or "pass" when the top game just left the crate, so the page can animate
     *              the next one in the right direction; null otherwise
     */
    private String board(Principal principal, Model model, String moved, boolean partial) {
        model.addAttribute("crate", discover.crate(principal == null ? null : principal.getName(),
                taste, cart.quantities().keySet()));
        model.addAttribute("moved", moved);
        return partial ? "discover/index :: board" : "discover/index";
    }
}
