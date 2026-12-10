package io.github.sanguin3g.gameshop.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * HTMX marks its requests with an HX-Request header. For those, controllers return only the part
 * of the page that changes (a Thymeleaf fragment) instead of the whole page.
 */
public final class Htmx {

    private Htmx() {
    }

    public static boolean isPartial(HttpServletRequest request) {
        // On back/forward with an empty history cache HTMX asks for the full page again.
        return "true".equals(request.getHeader("HX-Request"))
                && !"true".equals(request.getHeader("HX-History-Restore-Request"));
    }
}
