package io.github.sanguin3g.gameshop.catalog;

import java.util.Collection;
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
     * The entity graph loads each product's category (and base game) in the same query, so a page
     * that shows them doesn't run one more query per product (N+1). The shop's catalog leaves
     * add-ons out (they live on their game's page); the admin list includes them.
     */
    @EntityGraph(attributePaths = {"category", "baseGame"})
    @Query("""
            select p from Product p
            where (:categoryId is null or p.category.id = :categoryId)
              and lower(p.name) like lower(concat('%', :search, '%'))
              and (:withAddOns = true or p.baseGame is null)
            """)
    Page<Product> browse(@Param("categoryId") Long categoryId,
                         @Param("search") String search,
                         @Param("withAddOns") boolean withAddOns,
                         Pageable pageable);

    /** The admin's Games list: a name search plus one quick filter (see ShelfFilter). */
    @EntityGraph(attributePaths = {"category", "baseGame"})
    @Query("""
            select p from Product p
            where lower(p.name) like lower(concat('%', :search, '%'))
              and (:maxStock is null or p.stock <= :maxStock)
              and (:addOnsOnly = false or p.baseGame is not null)
              and (:picksOnly = false or p.staffPick = true)
            """)
    Page<Product> shelf(@Param("search") String search,
                        @Param("maxStock") Integer maxStock,
                        @Param("addOnsOnly") boolean addOnsOnly,
                        @Param("picksOnly") boolean picksOnly,
                        Pageable pageable);

    long countByBaseGameIsNotNull();

    long countByStaffPickTrue();

    /** findById plus category and base game, because pages show them and lazy loading is off in views. */
    @EntityGraph(attributePaths = {"category", "baseGame"})
    Optional<Product> findWithCategoryById(Long id);

    @EntityGraph(attributePaths = "category")
    List<Product> findTop4ByCategoryIdAndIdNotAndBaseGameIsNullOrderByRatingDescNameAsc(Long categoryId, Long excludedId);

    /** The cart's games with their shelf and base game, which the cart and receipt show. */
    @EntityGraph(attributePaths = {"category", "baseGame"})
    List<Product> findByIdIn(Collection<Long> ids);

    /** A game's add-ons, the big ones (expansions) first. */
    @EntityGraph(attributePaths = "category")
    List<Product> findByBaseGameIdOrderByPriceDescNameAsc(Long baseGameId);

    /** Games only (no add-ons), with their shelf: the admin's "Add-on for" choice and Discover's pool. */
    @EntityGraph(attributePaths = "category")
    List<Product> findByBaseGameIsNullOrderByNameAsc();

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
