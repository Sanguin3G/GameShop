package io.github.sanguin3g.gameshop.admin;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The stock number on the admin Games list, which saves on its own through HTMX. */
@SpringBootTest
@AutoConfigureMockMvc
class StockEditIT {

    static final long DEEP_ROCK = 49;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient db;

    int stockBefore;

    @BeforeEach
    void rememberStock() {
        stockBefore = stock();
    }

    @AfterEach
    void putItBack() {
        db.sql("update product set stock = ? where id = ?").param(stockBefore).param(DEEP_ROCK).update();
    }

    @Test
    @WithUserDetails("admin@gamestore.com")
    void anHtmxStockChangeSavesAndAnswersWithJustTheStatus() throws Exception {
        mvc.perform(post("/admin/products/{id}/stock", DEEP_ROCK).with(csrf())
                        .header("HX-Request", "true")
                        .param("stock", "7"))
                .andExpect(status().isOk())
                // A fragment for the status cell, not a whole page.
                .andExpect(content().string(containsString("Saved: 7 in stock")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("<html"))));

        assertThat(stock()).isEqualTo(7);
    }

    @Test
    @WithUserDetails("admin@gamestore.com")
    void aNegativeStockIsRefused() throws Exception {
        mvc.perform(post("/admin/products/{id}/stock", DEEP_ROCK).with(csrf())
                        .header("HX-Request", "true")
                        .param("stock", "-3"))
                .andExpect(status().isOk());

        assertThat(stock()).isEqualTo(stockBefore);
    }

    @Test
    @WithUserDetails("maya.chen")
    void customersCannotChangeStock() throws Exception {
        mvc.perform(post("/admin/products/{id}/stock", DEEP_ROCK).with(csrf()).param("stock", "0"))
                .andExpect(status().isForbidden());

        assertThat(stock()).isEqualTo(stockBefore);
    }

    private int stock() {
        return db.sql("select stock from product where id = ?").param(DEEP_ROCK).query(Integer.class).single();
    }
}
