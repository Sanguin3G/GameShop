package io.github.sanguin3g.gameshop.community;

import io.github.sanguin3g.gameshop.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Profiles (/u/name, open to everyone) and the review actions on game pages (signed in). */
@Controller
public class CommunityController {

    private final ProfileService profiles;
    private final ReviewService reviews;

    public CommunityController(ProfileService profiles, ReviewService reviews) {
        this.profiles = profiles;
        this.reviews = reviews;
    }

    @GetMapping("/u/{username}")
    public String profile(@PathVariable String username, Principal principal, Model model) {
        model.addAttribute("profile", profiles.profile(username, principal == null ? null : principal.getName()));
        return "community/profile";
    }

    @GetMapping("/account/profile")
    public String editProfile(Principal principal, Model model) {
        var account = profiles.account(principal.getName());
        model.addAttribute("form", new ProfileForm(account.getBio(), account.isShowLibrary(), account.getShowcase()));
        model.addAttribute("owned", profiles.ownedGames(principal.getName()));
        return "community/edit-profile";
    }

    @PostMapping("/account/profile")
    public String saveProfile(@Valid @ModelAttribute("form") ProfileForm form, BindingResult errors,
                              Principal principal, Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            model.addAttribute("owned", profiles.ownedGames(principal.getName()));
            return "community/edit-profile";
        }
        profiles.update(principal.getName(), form);
        flash.addFlashAttribute("success", "Profile saved.");
        return "redirect:/u/" + principal.getName();
    }

    /** Writes or updates the viewer's review. Problems go back to the game page with the text kept. */
    @PostMapping("/reviews")
    public String saveReview(@RequestParam Long productId, @Valid @ModelAttribute("reviewForm") ReviewForm form,
                             BindingResult errors, Principal principal, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            flash.addFlashAttribute("reviewForm", form);
            flash.addFlashAttribute("reviewError", errors.getFieldErrors().getFirst().getDefaultMessage());
        } else {
            try {
                reviews.save(productId, principal.getName(), form);
                flash.addFlashAttribute("success", "Review posted. Thanks for writing it.");
            } catch (ReviewException e) {
                flash.addFlashAttribute("error", e.getMessage());
            }
        }
        return "redirect:/games/" + productId + "#reviews";
    }

    @PostMapping("/reviews/{id}/delete")
    public String deleteReview(@PathVariable Long id, Principal principal, RedirectAttributes flash) {
        try {
            Long game = reviews.delete(id, principal.getName());
            flash.addFlashAttribute("success", "Review deleted.");
            return "redirect:/games/" + game + "#reviews";
        } catch (ReviewException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/";
        }
    }

    /** HTMX swaps just the button; without HTMX the page reloads at the reviews. */
    @PostMapping("/reviews/{id}/helpful")
    public String helpful(@PathVariable Long id, Principal principal, HttpServletRequest request,
                          Model model, RedirectAttributes flash) {
        try {
            Helpful result = reviews.toggleHelpful(id, principal.getName());
            if (Htmx.isPartial(request)) {
                model.addAttribute("h", result);
                return "community/helpful";
            }
        } catch (ReviewException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/games/" + reviews.gameOf(id) + "#reviews";
    }
}
