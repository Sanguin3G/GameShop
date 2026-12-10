package io.github.sanguin3g.gameshop.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who can open what, checked against the real app and the seeded database.
 * Every page is requested once per kind of visitor, so a template that breaks shows up here too.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIT {

    @Autowired
    MockMvc mvc;

    @Test
    void guestsCanBrowseAndFillACart() throws Exception {
        for (String page : new String[] {"/", "/?q=witcher", "/games/1", "/games/82", "/discover", "/about",
                "/search/suggest?q=wit", "/cart", "/login", "/register", "/u/maya.chen", "/games/6#reviews"}) {
            mvc.perform(get(page)).andExpect(status().isOk());
        }
    }

    @Test
    void checkoutAndOrdersAskGuestsToSignIn() throws Exception {
        for (String page : new String[] {"/checkout", "/orders", "/account", "/account/profile"}) {
            mvc.perform(get(page)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    void theBackOfficeAsksGuestsToSignIn() throws Exception {
        mvc.perform(get("/admin")).andExpect(redirectedUrl("/login"));
    }

    @Test
    @WithUserDetails("maya.chen")
    void customersSeeTheirOwnPagesButNotTheBackOffice() throws Exception {
        for (String page : new String[] {"/orders", "/account", "/account/profile", "/u/maya.chen", "/games/24", "/discover"}) {
            mvc.perform(get(page)).andExpect(status().isOk());
        }
        mvc.perform(get("/admin")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/products")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("admin@gamestore.com")
    void adminsCanOpenEveryBackOfficePage() throws Exception {
        for (String page : new String[] {"/admin", "/admin/products", "/admin/products?show=low",
                "/admin/products?show=add-ons&q=witcher", "/admin/products/new", "/admin/products/49/edit",
                "/admin/products/import", "/admin/orders", "/admin/orders/1", "/admin/accounts"}) {
            mvc.perform(get(page)).andExpect(status().isOk());
        }
    }

    @Test
    void formsWithoutACsrfTokenAreRejected() throws Exception {
        mvc.perform(post("/cart/add").param("productId", "1")).andExpect(status().isForbidden());
    }

    @Test
    void aSeededCustomerCanSignIn() throws Exception {
        // Demo credentials from V2__seed_data.sql.
        mvc.perform(formLogin("/login").user("maya.chen").password("gamer123"))
                .andExpect(authenticated().withUsername("maya.chen"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void aWrongPasswordIsTurnedAway() throws Exception {
        mvc.perform(formLogin("/login").user("maya.chen").password("not-her-password"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }
}
