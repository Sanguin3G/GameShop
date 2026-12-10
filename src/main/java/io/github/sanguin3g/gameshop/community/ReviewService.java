package io.github.sanguin3g.gameshop.community;

import io.github.sanguin3g.gameshop.account.Account;
import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.catalog.CatalogService;
import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.order.AccountGames;
import io.github.sanguin3g.gameshop.order.OrderRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Player reviews. Only someone who bought a game here can review it, once (they can edit or
 * delete it later). Helpful votes are plain rows in review_vote, so they go through JdbcClient.
 */
@Service
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviews;
    private final AccountRepository accounts;
    private final OrderRepository orders;
    private final CatalogService catalog;
    private final JdbcClient jdbc;

    public ReviewService(ReviewRepository reviews, AccountRepository accounts, OrderRepository orders,
                         CatalogService catalog, JdbcClient jdbc) {
        this.reviews = reviews;
        this.accounts = accounts;
        this.orders = orders;
        this.catalog = catalog;
        this.jdbc = jdbc;
    }

    /** Everything a game page shows about reviews, for this viewer (null when signed out). */
    public GameReviews forGame(Long productId, String viewer) {
        Account me = viewer == null ? null : accounts.findByUsernameIgnoreCase(viewer).orElse(null);
        List<ReviewView> all = views(reviews.findByProductIdOrderByCreatedAtDesc(productId), me);
        ReviewView mine = all.stream().filter(ReviewView::mine).findFirst().orElse(null);
        List<ReviewView> others = all.stream().filter(r -> !r.mine())
                .sorted(Comparator.comparingLong(ReviewView::helpful).reversed()
                        .thenComparing(ReviewView::createdAt, Comparator.reverseOrder()))
                .toList();
        long up = all.stream().filter(ReviewView::recommended).count();
        int percent = all.isEmpty() ? 0 : (int) Math.round(100.0 * up / all.size());
        GameReviews.Status status = me == null ? GameReviews.Status.GUEST
                : mine != null ? GameReviews.Status.WRITTEN
                : orders.owns(me.getId(), productId) ? GameReviews.Status.CAN_WRITE
                : GameReviews.Status.NOT_BOUGHT;
        return new GameReviews(others, mine, all.size(), percent, status);
    }

    /** A person's reviews, newest first, as their profile shows them. */
    public List<ReviewView> byAuthor(Account author, String viewer) {
        Account me = viewer == null ? null : accounts.findByUsernameIgnoreCase(viewer).orElse(null);
        List<Review> list = reviews.findByAccountIdOrderByCreatedAtDesc(author.getId());
        return views(list, me);
    }

    /** Helpful votes on everything this person wrote. */
    public long helpfulReceived(Account author) {
        return jdbc.sql("select count(*) from review_vote v join review r on r.id = v.review_id where r.account_id = :id")
                .param("id", author.getId()).query(Long.class).single();
    }

    /** Writes the viewer's review of a game, or updates the one they already wrote. */
    @Transactional
    public Review save(Long productId, String username, ReviewForm form) {
        Account me = account(username);
        Product game = catalog.product(productId);
        if (!orders.owns(me.getId(), productId)) {
            throw new ReviewException("Only people who bought " + game.getName() + " here can review it.");
        }
        return reviews.findByAccountIdAndProductId(me.getId(), productId)
                .map(existing -> {
                    existing.edit(form.recommended(), form.body());
                    return existing;
                })
                .orElseGet(() -> reviews.save(new Review(me, game, form.recommended(), form.body())));
    }

    /** Deletes a review. Its author can, and so can an admin (to take down abuse). Returns the game's id. */
    @Transactional
    public Long delete(Long reviewId, String username) {
        Review review = reviews.findWithAccountById(reviewId)
                .orElseThrow(() -> new ReviewException("That review is already gone."));
        Account me = account(username);
        if (!review.getAccount().equals(me) && !me.isAdmin()) {
            throw new ReviewException("You can only delete your own reviews.");
        }
        reviews.delete(review);
        return review.getProduct().getId();
    }

    /** Marks a review helpful, or takes the mark back if the viewer had already given it. */
    @Transactional
    public Helpful toggleHelpful(Long reviewId, String username) {
        Review review = reviews.findWithAccountById(reviewId)
                .orElseThrow(() -> new ReviewException("That review is gone."));
        Account me = account(username);
        if (review.getAccount().equals(me)) {
            throw new ReviewException("You can't mark your own review helpful.");
        }
        int removed = jdbc.sql("delete from review_vote where review_id = :r and account_id = :a")
                .param("r", reviewId).param("a", me.getId()).update();
        if (removed == 0) {
            jdbc.sql("insert into review_vote (review_id, account_id) values (:r, :a) on conflict do nothing")
                    .param("r", reviewId).param("a", me.getId()).update();
        }
        return new Helpful(reviewId, helpfulCounts(List.of(reviewId)).getOrDefault(reviewId, 0L), removed == 0);
    }

    /** The game a review belongs to, for redirects. */
    public Long gameOf(Long reviewId) {
        return reviews.findWithAccountById(reviewId).map(r -> r.getProduct().getId())
                .orElseThrow(() -> new ReviewException("That review is gone."));
    }

    private List<ReviewView> views(List<Review> list, Account viewer) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(Review::getId).toList();
        Map<Long, Long> helpful = helpfulCounts(ids);
        Set<Long> voted = viewer == null ? Set.of() : votedBy(viewer.getId(), ids);
        Set<Long> authors = list.stream().map(r -> r.getAccount().getId()).collect(Collectors.toSet());
        Map<Long, Long> games = orders.countOwnedGames(authors).stream()
                .collect(Collectors.toMap(AccountGames::accountId, AccountGames::games));
        return list.stream().map(r -> new ReviewView(r.getId(), r.getAccount().getUsername(),
                games.getOrDefault(r.getAccount().getId(), 0L),
                r.getProduct().getId(), r.getProduct().getName(), r.getProduct().getImageUrl(),
                r.isRecommended(), r.getBody(), r.getCreatedAt(), r.getUpdatedAt() != null,
                helpful.getOrDefault(r.getId(), 0L), voted.contains(r.getId()),
                viewer != null && r.getAccount().equals(viewer))).toList();
    }

    private Map<Long, Long> helpfulCounts(Collection<Long> reviewIds) {
        Map<Long, Long> counts = new HashMap<>();
        jdbc.sql("select review_id, count(*) from review_vote where review_id in (:ids) group by review_id")
                .param("ids", reviewIds)
                .query((rs, n) -> counts.put(rs.getLong(1), rs.getLong(2))).list();
        return counts;
    }

    private Set<Long> votedBy(Long accountId, Collection<Long> reviewIds) {
        return new HashSet<>(jdbc.sql("select review_id from review_vote where account_id = :a and review_id in (:ids)")
                .param("a", accountId).param("ids", reviewIds).query(Long.class).list());
    }

    private Account account(String username) {
        return accounts.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ReviewException("Sign in again to do that."));
    }
}
