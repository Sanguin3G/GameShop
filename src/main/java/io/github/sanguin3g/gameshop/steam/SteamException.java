package io.github.sanguin3g.gameshop.steam;

/** A Steam lookup that didn't work. The message is written for the admin who asked for it. */
public class SteamException extends RuntimeException {

    public SteamException(String message) {
        super(message);
    }
}
