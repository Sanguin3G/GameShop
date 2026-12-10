package io.github.sanguin3g.gameshop.order;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;

/**
 * Checkout end to end, from adding games to the cart to the saved order.
 * <p>
 * Not @Transactional on purpose: the test would then share one transaction with checkout, and the
 * rollback it checks for would never really happen. Each test commits for real and puts the stock and
 * orders back afterwards.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithUserDetails("maya.chen")
class CheckoutIT {

    // Two games with plenty of stock in the seed. The Witcher (1) has the lower id, so checkout takes it first.
    static final long WITCHER = 1;
    static final long DEEP_ROCK = 49;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient db;

    // The cart is session-scoped, so every request in a test shares this session.
    final MockHttpSession session = new MockHttpSession();
    final List<Long> ordersToRemove = new ArrayList<>();
    int witcherStock;
    int deepRockStock;

    @BeforeEach
    void rememberStock() {
        witcherStock = stockOf(WITCHER);
        deepRockStock = stockOf(DEEP_ROCK);
    }

    @AfterEach
    void putEverythingBack() {
        for (long id : ordersToRemove) {
            db.sql("delete from order_item where order_id = ?").param(id).update();
            db.sql("delete from orders where id = ?").param(id).update();
        }
        setStock(WITCHER, witcherStock);
        setStock(DEEP_ROCK, deepRockStock);
    }

    @Test
    void anOrderTakesTheStockAndKeepsThePricesPaid() throws Exception {
        addToCart(WITCHER, 2);
        addToCart(DEEP_ROCK, 1);

        String location = mvc.perform(post("/checkout").session(session).with(csrf()))
                .andExpect(redirectedUrlPattern("/orders/*"))
                .andReturn().getResponse().getRedirectedUrl();
        long orderId = Long.parseLong(location.substring("/orders/".length()));
        ordersToRemove.add(orderId);

        assertThat(stockOf(WITCHER)).isEqualTo(witcherStock - 2);
        assertThat(stockOf(DEEP_ROCK)).isEqualTo(deepRockStock - 1);

        BigDecimal expected = priceOf(WITCHER).multiply(BigDecimal.TWO).add(priceOf(DEEP_ROCK));
        BigDecimal total = db.sql("select total_amount from orders where id = ?").param(orderId)
                .query(BigDecimal.class).single();
        assertThat(total).isEqualByComparingTo(expected);

        // The cart was emptied, so a second checkout has nothing to buy.
        mvc.perform(post("/checkout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attribute("error", containsString("Nothing to check out")));
    }

    @Test
    void ifOneGameRunsOutNothingIsBought() throws Exception {
        addToCart(WITCHER, 1);
        addToCart(DEEP_ROCK, 1);
        long ordersBefore = orderCount();

        // Someone else buys the last Deep Rock while this cart waits.
        setStock(DEEP_ROCK, 0);

        mvc.perform(post("/checkout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/cart"))
                .andExpect(flash().attribute("error", containsString("Not enough stock")));

        // The Witcher was taken first; the rollback must have put it back.
        assertThat(stockOf(WITCHER)).isEqualTo(witcherStock);
        assertThat(orderCount()).isEqualTo(ordersBefore);
    }

    private void addToCart(long productId, int quantity) throws Exception {
        mvc.perform(post("/cart/add").session(session).with(csrf())
                        .param("productId", String.valueOf(productId))
                        .param("quantity", String.valueOf(quantity)))
                .andExpect(redirectedUrl("/games/" + productId));
    }

    private int stockOf(long productId) {
        return db.sql("select stock from product where id = ?").param(productId).query(Integer.class).single();
    }

    private BigDecimal priceOf(long productId) {
        return db.sql("select price from product where id = ?").param(productId).query(BigDecimal.class).single();
    }

    private void setStock(long productId, int stock) {
        db.sql("update product set stock = ? where id = ?").param(stock).param(productId).update();
    }

    private long orderCount() {
        return db.sql("select count(*) from orders").query(Long.class).single();
    }
}
