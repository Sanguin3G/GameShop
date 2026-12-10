package io.github.sanguin3g.gameshop.order;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    List<Order> findByAccountUsernameIgnoreCaseOrderByCreatedAtDesc(String username);

    /** A customer can only open their own orders, so the username is part of the lookup. */
    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<Order> findByIdAndAccountUsernameIgnoreCase(Long id, String username);

    /** Best sellers for the admin stats page, straight into a record (no entity loading). */
    @Query("""
            select new io.github.sanguin3g.gameshop.order.ProductSales(p.name, sum(i.quantity), sum(i.subtotal))
            from OrderItem i join i.product p
            group by p.id, p.name
            order by sum(i.quantity) desc, p.name
            """)
    List<ProductSales> findBestSellers(Pageable pageable);
}
