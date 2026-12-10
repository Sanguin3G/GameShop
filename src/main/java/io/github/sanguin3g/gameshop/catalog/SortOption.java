package io.github.sanguin3g.gameshop.catalog;

import org.springframework.data.domain.Sort;

/** The sort choices offered on the catalog page, each mapped to a Spring Data Sort. */
public enum SortOption {

    POPULAR("Top rated", Sort.by(Sort.Order.desc("rating"), Sort.Order.asc("name"))),
    NEWEST("Newest", Sort.by(Sort.Order.desc("releaseDate").nullsLast(), Sort.Order.asc("name"))),
    PRICE_LOW("Price: low to high", Sort.by(Sort.Order.asc("price"), Sort.Order.asc("name"))),
    PRICE_HIGH("Price: high to low", Sort.by(Sort.Order.desc("price"), Sort.Order.asc("name"))),
    NAME("Name A-Z", Sort.by("name"));

    private final String label;
    private final Sort sort;

    SortOption(String label, Sort sort) {
        this.label = label;
        this.sort = sort;
    }

    public String getLabel() {
        return label;
    }

    public Sort getSort() {
        return sort;
    }
}
