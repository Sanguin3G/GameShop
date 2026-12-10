package io.github.sanguin3g.gameshop.admin;

import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.account.Role;
import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import io.github.sanguin3g.gameshop.order.OrderRepository;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import javax.sql.DataSource;
import org.springframework.boot.SpringBootVersion;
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
    private final String database;

    public DashboardService(OrderRepository orders, AccountRepository accounts, ProductRepository products,
                            Clock clock, DataSource dataSource) {
        this.orders = orders;
        this.accounts = accounts;
        this.products = products;
        this.clock = clock;
        this.database = databaseName(dataSource); // asked once: it doesn't change while running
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

    public ShopRail rail() {
        ZoneId zone = clock.getZone();
        LocalDate today = LocalDate.now(clock);
        Instant startOfToday = today.atStartOfDay(zone).toInstant();
        Instant now = clock.instant();
        long games = products.count();
        long atMostFive = products.countByStockLessThanEqual(CatalogService.LOW_STOCK_THRESHOLD);
        long soldOut = products.countByStock(0);
        return new ShopRail(
                "Java " + Runtime.version().feature(), "Spring Boot " + SpringBootVersion.getVersion(), database,
                games, games - atMostFive, atMostFive - soldOut, soldOut, products.countBySteamAppIdIsNotNull(),
                orders.countBetween(startOfToday, now), orders.revenueBetween(startOfToday, now),
                orders.countBetween(today.minusDays(6).atStartOfDay(zone).toInstant(), now));
    }

    private static String databaseName(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            var meta = connection.getMetaData();
            return meta.getDatabaseProductName() + " " + meta.getDatabaseMajorVersion();
        } catch (SQLException e) {
            return "Database unavailable";
        }
    }
}
