package io.github.sanguin3g.gameshop.account;

import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    /** Spring Security processes the POST to /login itself; this only shows the form. */
    @GetMapping("/login")
    public String login(Principal principal) {
        return principal == null ? "account/login" : "redirect:/";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", RegistrationForm.empty());
        return "account/register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult errors,
                           RedirectAttributes flash) {
        if (!errors.hasFieldErrors("username") && accounts.usernameTaken(form.username())) {
            errors.rejectValue("username", "taken", "That username is already taken.");
        }
        if (errors.hasErrors()) {
            return "account/register"; // same page, with the messages next to the fields
        }
        accounts.register(form);
        flash.addFlashAttribute("success", "Account created. Sign in to start shopping.");
        flash.addFlashAttribute("username", form.username());
        return "redirect:/login";
    }

    @GetMapping("/account")
    public String profile(Principal principal, Model model) {
        model.addAttribute("account", accounts.byUsername(principal.getName()));
        model.addAttribute("passwordForm", PasswordChangeForm.empty());
        return "account/profile";
    }

    @PostMapping("/account/password")
    public String changePassword(@Valid @ModelAttribute("passwordForm") PasswordChangeForm form, BindingResult errors,
                                 Principal principal, Model model, RedirectAttributes flash) {
        if (!errors.hasErrors()) {
            try {
                accounts.changePassword(principal.getName(), form);
                flash.addFlashAttribute("success", "Password changed.");
                return "redirect:/account";
            } catch (AccountException e) {
                errors.rejectValue("currentPassword", "wrong", e.getMessage());
            }
        }
        model.addAttribute("account", accounts.byUsername(principal.getName()));
        return "account/profile";
    }
}
