package io.github.sanguin3g.gameshop.order;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Mapped to 404, so Spring Boot shows templates/error/404.html. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(Long id) {
        super("No order with id " + id);
    }
}
