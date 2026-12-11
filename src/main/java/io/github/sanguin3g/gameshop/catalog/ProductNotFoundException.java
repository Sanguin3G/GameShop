package io.github.sanguin3g.gameshop.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Mapped to 404, so Spring Boot shows templates/error/404.html. */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(Long id) {
        super("No game with id " + id);
    }
}
