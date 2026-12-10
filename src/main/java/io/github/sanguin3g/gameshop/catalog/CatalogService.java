package io.github.sanguin3g.gameshop.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    public static final int PAGE_SIZE = 8;
    public static final int ADMIN_PAGE_SIZE = 20;
    public static final int LOW_STOCK_THRESHOLD = 5;

    private final ProductRepository products;
    private final CategoryRepository categories;

    // Constructor injection: the dependencies are final and the class is easy to test with mocks.
    public CatalogService(ProductRepository products, CategoryRepository categories) {
        this.products = products;
        this.categories = categories;
    }

    public List<Category> categories() {
        return categories.findAllByOrderByDisplayOrderAscNameAsc();
    }

    /** @param page zero-based page number */
    public Page<Product> browse(Long categoryId, String search, SortOption sort, int page) {
        String term = search == null ? "" : search.strip();
        PageRequest request = PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort.getSort());
        return products.browse(categoryId, term, false, request);
    }

    public Product product(Long id) {
        return products.findWithCategoryById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    /** All games for the admin table, by name, 20 per page. */
    /**
     * A handful of matches for the header search, ranked the way a shopper expects (Steam does the
     * same): names that start with what you typed first, a game before its add-ons, then rating.
     */
    public Suggestions suggest(String search) {
        String term = search.strip().toLowerCase(java.util.Locale.ROOT);
        Page<Product> matches = products.browse(null, term, true, PageRequest.of(0, 40, SortOption.POPULAR.getSort()));
        List<Product> ranked = matches.getContent().stream()
                .sorted(java.util.Comparator
                        .comparingInt((Product p) -> matchRank(p.getName(), term))
                        .thenComparing(Product::isAddOn)
                        .thenComparing(Product::getRating, java.util.Comparator.reverseOrder()))
                .limit(SUGGESTIONS)
                .toList();
        return new Suggestions(ranked, matches.getTotalElements());
    }

    /** 0: the name starts with the term, 1: a word in it does, 2: it's somewhere inside. */
    static int matchRank(String name, String term) {
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith(term)) return 0;
        if (lower.contains(" " + term) || lower.contains(":" + term) || lower.contains("-" + term)) return 1;
        return 2;
    }

    public record Suggestions(List<Product> games, long total) {
        public boolean isEmpty() {
            return games.isEmpty();
        }

        public boolean hasMore() {
            return total > games.size();
        }
    }

    private static final int SUGGESTIONS = 6;

    public Page<Product> adminPage(int page, String search, ShelfFilter filter) {
        Integer maxStock = switch (filter) {
            case LOW -> 5;
            case OUT -> 0;
            default -> null;
        };
        return products.shelf(search == null ? "" : search.strip(), maxStock,
                filter == ShelfFilter.ADD_ONS, filter == ShelfFilter.PICKS,
                PageRequest.of(Math.max(page, 0), ADMIN_PAGE_SIZE, SortOption.NAME.getSort()));
    }

    /** How many games each quick filter would show, for the counts on the filter chips. */
    public java.util.Map<String, Long> shelfCounts() {
        // Keyed by name: Thymeleaf's map lookup (counts[f.name()]) can't convert to an enum key.
        return java.util.Map.of(
                ShelfFilter.ALL.name(), products.count(),
                ShelfFilter.LOW.name(), products.countByStockLessThanEqual(5),
                ShelfFilter.OUT.name(), products.countByStock(0),
                ShelfFilter.ADD_ONS.name(), products.countByBaseGameIsNotNull(),
                ShelfFilter.PICKS.name(), products.countByStaffPickTrue());
    }

    public Category category(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No category with id " + id));
    }

    public List<Product> related(Product product) {
        return products.findTop4ByCategoryIdAndIdNotAndBaseGameIsNullOrderByRatingDescNameAsc(
                product.getCategory().getId(), product.getId());
    }

    public List<Product> addOns(Product game) {
        return products.findByBaseGameIdOrderByPriceDescNameAsc(game.getId());
    }

    public List<Product> games() {
        return products.findByBaseGameIsNullOrderByNameAsc();
    }

    public List<Product> lowStock() {
        return products.findByStockLessThanEqualOrderByStockAscNameAsc(LOW_STOCK_THRESHOLD);
    }

    public Optional<Product> findBySteamAppId(int appId) {
        return products.findBySteamAppId(appId);
    }

    public List<Product> staffPicks() {
        return products.findByStaffPickTrueOrderByRatingDescNameAsc();
    }

    public List<Product> topRated() {
        return products.findTop8ByOrderByRatingDescNameAsc();
    }

    @Transactional
    public Product create(ProductForm form) {
        Product product = new Product(form.name(), form.imageUrl(), form.price(), form.description(),
                category(form.categoryId()), form.releaseDate(), form.rating(), form.stock(),
                form.isStaffPickChecked(), form.steamAppId());
        product.setBaseGame(form.baseGameId() == null ? null : product(form.baseGameId()));
        product.discloseAiContent(form.aiContent());
        return products.save(product);
    }

    @Transactional
    public void update(Long id, ProductForm form) {
        // No save() call needed: the product is managed inside this transaction, so Hibernate
        // writes the changes when the transaction commits ("dirty checking").
        Product product = product(id);
        product.update(form.name(), form.imageUrl(), form.price(), form.description(),
                category(form.categoryId()), form.releaseDate(), form.rating(), form.stock(),
                form.isStaffPickChecked(), form.steamAppId());
        Product game = form.baseGameId() == null ? null : product(form.baseGameId());
        if (game != null && !addOns(product).isEmpty()) {
            throw new IllegalArgumentException("This game has add-ons of its own, so it can't be an add-on.");
        }
        product.setBaseGame(game);
        product.discloseAiContent(form.aiContent());
    }

    @Transactional
    public Product changeStock(Long id, int stock) {
        Product product = product(id);
        product.changeStock(stock);
        return product;
    }

    /**
     * Deletes a game that has never been ordered. Ordered games are kept for order history
     * (the order_item foreign key is ON DELETE RESTRICT); set their stock to 0 instead.
     */
    @Transactional
    public void delete(Long id) {
        Product product = product(id);
        try {
            products.delete(product);
            products.flush(); // run the DELETE now so a foreign-key error surfaces here
        } catch (DataIntegrityViolationException e) {
            throw new ProductInUseException(product.getName());
        }
    }
}
