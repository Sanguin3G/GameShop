package io.github.sanguin3g.gameshop.catalog;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * One query for the catalog page: optional category, optional name search, any sort, one page.
     * The entity graph loads each product's category in the same query (no N+1 when the page
     * shows category names).
     */
    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p
            where (:categoryId is null or p.category.id = :categoryId)
              and lower(p.name) like lower(concat('%', :search, '%'))
            """)
    Page<Product> browse(@Param("categoryId") Long categoryId,
                         @Param("search") String search,
                         Pageable pageable);

    /** findById plus the category, because pages show the category name and lazy loading is off in views. */
    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryById(Long id);

    @EntityGraph(attributePaths = "category")
    List<Product> findTop4ByCategoryIdAndIdNotOrderByRatingDescNameAsc(Long categoryId, Long excludedId);

    @EntityGraph(attributePaths = "category")
    List<Product> findByStockLessThanEqualOrderByStockAscNameAsc(int stock);

    @EntityGraph(attributePaths = "category")
    List<Product> findByStaffPickTrueOrderByRatingDescNameAsc();

    long countByStockLessThanEqual(int stock);

    long countByStock(int stock);

    long countBySteamAppIdIsNotNull();

    Optional<Product> findBySteamAppId(Integer steamAppId);

    @EntityGraph(attributePaths = "category")
    List<Product> findTop8ByOrderByRatingDescNameAsc();

    /**
     * Takes stock in a single UPDATE that only succeeds when enough is left.
     * The database row lock makes this safe when two shoppers buy the last copy at the same time:
     * the second update sees the new stock and matches 0 rows.
     *
     * @return 1 if the stock was taken, 0 if there wasn't enough
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Product p set p.stock = p.stock - :quantity where p.id = :id and p.stock >= :quantity")
    int takeStock(@Param("id") Long id, @Param("quantity") int quantity);
}
