package io.github.sanguin3g.gameshop.catalog;

import org.springframework.web.util.UriComponentsBuilder;

/**
 * The catalog page's query string (?category=2&q=witcher&sort=NEWEST&page=2), bound by Spring MVC
 * straight into this record. Pages are 1-based in the URL because people read them.
 */
public record CatalogQuery(Long category, String q, SortOption sort, Integer page) {

    // Compact constructor: fills in defaults for anything missing from the URL.
    public CatalogQuery {
        q = q == null ? "" : q.strip();
        sort = sort == null ? SortOption.POPULAR : sort;
        page = page == null || page < 1 ? 1 : page;
    }

    public boolean isFiltered() {
        return category != null || !q.isEmpty();
    }

    /** This query, on another page. */
    public String pageUrl(int newPage) {
        return url(category, newPage);
    }

    /** This search and sort within another category (null = all), back on page 1. */
    public String categoryUrl(Long newCategory) {
        return url(newCategory, 1);
    }

    private String url(Long categoryId, int pageNumber) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/");
        if (categoryId != null) {
            builder.queryParam("category", categoryId);
        }
        if (!q.isEmpty()) {
            builder.queryParam("q", q);
        }
        if (sort != SortOption.POPULAR) {
            builder.queryParam("sort", sort.name());
        }
        if (pageNumber > 1) {
            builder.queryParam("page", pageNumber);
        }
        return builder.encode().build().toUriString();
    }
}
