package io.github.sanguin3g.gameshop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    List<Order> findByAccountUsernameIgnoreCaseOrderByCreatedAtDesc(String username);

    /** A customer can only open their own orders, so the username is part of the lookup. */
    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<Order> findByIdAndAccountUsernameIgnoreCase(Long id, String username);

    /** Any order, for the admin pages. */
    @EntityGraph(attributePaths = {"account", "items", "items.product"})
    Optional<Order> findWithItemsById(Long id);

    /** Best sellers for the admin dashboard, straight into a record (no entity loading). */
    @Query("""
            select new io.github.sanguin3g.gameshop.order.ProductSales(p.name, sum(i.quantity), sum(i.subtotal))
            from OrderItem i join i.product p
            group by p.id, p.name
            order by sum(i.quantity) desc, p.name
            """)
    List<ProductSales> findBestSellers(Pageable pageable);

    /** Newest orders first, one summary row each (item count summed in SQL). */
    @Query(value = """
            select new io.github.sanguin3g.gameshop.order.OrderSummary(o.id, a.username, o.createdAt, sum(i.quantity), o.totalAmount)
            from Order o join o.account a join o.items i
            group by o.id, a.username, o.createdAt, o.totalAmount
            order by o.createdAt desc
            """,
            countQuery = "select count(o) from Order o")
    Page<OrderSummary> findSummaries(Pageable pageable);

    @Query("select coalesce(sum(o.totalAmount), 0) from Order o where o.createdAt >= :from and o.createdAt < :to")
    BigDecimal revenueBetween(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select count(o) from Order o where o.createdAt >= :from and o.createdAt < :to")
    long countBetween(@Param("from") Instant from, @Param("to") Instant to);

    /** The games an account bought, each once, most recently bought first. */
    @Query("""
            select new io.github.sanguin3g.gameshop.order.OwnedGame(p.id, p.name, p.imageUrl, min(o.createdAt))
            from OrderItem i join i.order o join i.product p
            where o.account.id = :accountId
            group by p.id, p.name, p.imageUrl
            order by min(o.createdAt) desc, p.name
            """)
    List<OwnedGame> findOwnedGames(@Param("accountId") Long accountId);

    @Query("select count(i) > 0 from OrderItem i where i.order.account.id = :accountId and i.product.id = :productId")
    boolean owns(@Param("accountId") Long accountId, @Param("productId") Long productId);

    /** How many different games each of these accounts bought (accounts with none are left out). */
    @Query("""
            select new io.github.sanguin3g.gameshop.order.AccountGames(o.account.id, count(distinct i.product.id))
            from OrderItem i join i.order o
            where o.account.id in :accountIds
            group by o.account.id
            """)
    List<AccountGames> countOwnedGames(@Param("accountIds") Collection<Long> accountIds);

    /** An account's latest purchases, one row per game, newest order first. */
    @Query("""
            select new io.github.sanguin3g.gameshop.order.PurchaseLine(o.id, o.createdAt, p.id, p.name, p.imageUrl)
            from OrderItem i join i.order o join i.product p
            where o.account.id = :accountId
            order by o.createdAt desc, p.name
            """)
    List<PurchaseLine> findPurchaseLines(@Param("accountId") Long accountId, Pageable pageable);
}
