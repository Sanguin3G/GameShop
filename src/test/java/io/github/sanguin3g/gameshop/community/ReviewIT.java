package io.github.sanguin3g.gameshop.community;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reviews and helpful votes against the seeded database. In V4, maya.chen owns NieR:Automata (24) without
 * having reviewed it, and doesn't own The Witcher 3 (1). Hades (6) has one review, by kenji.watanabe.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewIT {

    static final long NIER = 24, WITCHER = 1, HADES = 6;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient db;

    @AfterEach
    void putItBack() {
        db.sql("delete from review where product_id = ? and account_id = (select id from account where username = 'maya.chen')")
                .param(NIER).update();
        db.sql("delete from review_vote where account_id = (select id from account where username = 'maya.chen') and review_id = ?")
                .param(hadesReview()).update();
    }

    @Test
    @WithUserDetails("maya.chen")
    void anOwnerCanReviewAGameAndItShowsOnThePage() throws Exception {
        mvc.perform(post("/reviews").with(csrf()).param("productId", String.valueOf(NIER))
                        .param("recommended", "true").param("body", "The ending made the whole thing worth it."))
                .andExpect(redirectedUrl("/games/24#reviews"))
                .andExpect(flash().attribute("success", "Review posted. Thanks for writing it."));

        assertThat(reviewsByMaya(NIER)).isEqualTo(1);
        mvc.perform(get("/games/{id}", NIER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The ending made the whole thing worth it.")))
                .andExpect(content().string(containsString("Your review")));
    }

    @Test
    @WithUserDetails("maya.chen")
    void onlyPeopleWhoBoughtAGameCanReviewIt() throws Exception {
        mvc.perform(post("/reviews").with(csrf()).param("productId", String.valueOf(WITCHER))
                        .param("recommended", "true").param("body", "Never played it but I hear it's great."))
                .andExpect(redirectedUrl("/games/1#reviews"))
                .andExpect(flash().attribute("error", "Only people who bought The Witcher 3: Wild Hunt here can review it."));

        assertThat(reviewsByMaya(WITCHER)).isZero();
    }

    @Test
    @WithUserDetails("maya.chen")
    void aTooShortReviewIsSentBackWithTheReason() throws Exception {
        mvc.perform(post("/reviews").with(csrf()).param("productId", String.valueOf(NIER))
                        .param("recommended", "false").param("body", "meh"))
                .andExpect(redirectedUrl("/games/24#reviews"))
                .andExpect(flash().attributeExists("reviewError", "reviewForm"));

        assertThat(reviewsByMaya(NIER)).isZero();
    }

    @Test
    void guestsAreAskedToSignInBeforeReviewing() throws Exception {
        mvc.perform(post("/reviews").with(csrf()).param("productId", String.valueOf(NIER))
                        .param("recommended", "true").param("body", "Posting without an account."))
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @WithUserDetails("maya.chen")
    void anHtmxHelpfulVoteTogglesAndAnswersWithJustTheButton() throws Exception {
        long review = hadesReview();
        mvc.perform(post("/reviews/{id}/helpful", review).with(csrf()).header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("aria-pressed=\"true\"")))
                .andExpect(content().string(not(containsString("<html"))));
        assertThat(votesOn(review)).isEqualTo(1);

        mvc.perform(post("/reviews/{id}/helpful", review).with(csrf()).header("HX-Request", "true"))
                .andExpect(content().string(containsString("aria-pressed=\"false\"")));
        assertThat(votesOn(review)).isZero();
    }

    @Test
    void publicProfilesOpenForGuestsAndUnknownNamesAre404() throws Exception {
        mvc.perform(get("/u/maya.chen")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Games bought here")));
        // duc.pham keeps their library private.
        mvc.perform(get("/u/duc.pham")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Games bought here"))));
        mvc.perform(get("/u/nobody-here")).andExpect(status().isNotFound());
    }

    long reviewsByMaya(long productId) {
        return db.sql("select count(*) from review r join account a on a.id = r.account_id where a.username = 'maya.chen' and r.product_id = ?")
                .param(productId).query(Long.class).single();
    }

    long hadesReview() {
        return db.sql("select r.id from review r join account a on a.id = r.account_id where a.username = 'kenji.watanabe' and r.product_id = ?")
                .param(HADES).query(Long.class).single();
    }

    long votesOn(long reviewId) {
        return db.sql("select count(*) from review_vote where review_id = ?").param(reviewId).query(Long.class).single();
    }
}
