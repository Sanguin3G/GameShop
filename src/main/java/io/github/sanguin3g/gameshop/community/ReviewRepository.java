package io.github.sanguin3g.gameshop.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @EntityGraph(attributePaths = "account")
    List<Review> findByProductIdOrderByCreatedAtDesc(Long productId);

    @EntityGraph(attributePaths = "product")
    List<Review> findByAccountIdOrderByCreatedAtDesc(Long accountId);

    Optional<Review> findByAccountIdAndProductId(Long accountId, Long productId);

    @EntityGraph(attributePaths = {"account", "product"})
    Optional<Review> findWithAccountById(Long id);
}
