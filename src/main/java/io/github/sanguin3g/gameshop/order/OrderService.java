package io.github.sanguin3g.gameshop.order;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private final OrderRepository orders;

    public OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    public List<Order> history(String username) {
        return orders.findByAccountUsernameIgnoreCaseOrderByCreatedAtDesc(username);
    }

    /** Someone else's order looks exactly like a missing one, so ids can't be probed. */
    public Order find(Long id, String username) {
        return orders.findByIdAndAccountUsernameIgnoreCase(id, username)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<ProductSales> bestSellers(int limit) {
        return orders.findBestSellers(Pageable.ofSize(limit));
    }
}
