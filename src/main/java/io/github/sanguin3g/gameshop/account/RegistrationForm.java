package io.github.sanguin3g.gameshop.account;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Same rules as the old register page: username 4-20 characters, password at least 6. */
public record RegistrationForm(
        @NotBlank @Size(min = 4, max = 20)
        @Pattern(regexp = "[A-Za-z0-9._@-]+", message = "may only contain letters, digits and . _ @ -")
        String username,
        // BCrypt only looks at the first 72 bytes, so longer passwords are refused rather than cut.
        @NotBlank @Size(min = 6, max = 72) String password,
        @NotBlank String confirmPassword) {

    public static RegistrationForm empty() {
        return new RegistrationForm("", "", "");
    }

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return password != null && password.equals(confirmPassword);
    }
}
