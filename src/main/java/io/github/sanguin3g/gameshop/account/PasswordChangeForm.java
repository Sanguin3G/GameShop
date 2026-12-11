package io.github.sanguin3g.gameshop.account;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordChangeForm(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 6, max = 72) String newPassword,
        @NotBlank String confirmPassword) {

    public static PasswordChangeForm empty() {
        return new PasswordChangeForm("", "", "");
    }

    @AssertTrue(message = "Passwords do not match")
    public boolean isPasswordConfirmed() {
        return newPassword != null && newPassword.equals(confirmPassword);
    }
}
