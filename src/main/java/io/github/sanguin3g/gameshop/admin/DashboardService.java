package io.github.sanguin3g.gameshop.admin;

import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.account.Role;
import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import io.github.sanguin3g.gameshop.order.OrderRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final Duration WINDOW = Duration.ofDays(30);

    private final OrderRepository orders;
    private final AccountRepository accounts;
    private final ProductRepository products;
    private final Clock clock;

    public DashboardService(OrderRepository orders, AccountRepository accounts, ProductRepository products, Clock clock) {
        this.orders = orders;
        this.accounts = accounts;
        this.products = products;
        this.clock = clock;
    }

    public ShopStats stats() {
        Instant now = clock.instant();
        Instant start = now.minus(WINDOW);
        Instant previousStart = start.minus(WINDOW);
        return new ShopStats(
                orders.revenueBetween(start, now), orders.revenueBetween(previousStart, start),
                orders.countBetween(start, now), orders.countBetween(previousStart, start),
                accounts.countByRole(Role.CUSTOMER),
                products.countByStockLessThanEqual(CatalogService.LOW_STOCK_THRESHOLD),
                products.countByStock(0));
    }
}
