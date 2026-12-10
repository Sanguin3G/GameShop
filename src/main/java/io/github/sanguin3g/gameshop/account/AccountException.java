package io.github.sanguin3g.gameshop.account;

/** An account action that was refused for a reason the user should see (shown as a flash message). */
public class AccountException extends RuntimeException {

    public AccountException(String message) {
        super(message);
    }
}
