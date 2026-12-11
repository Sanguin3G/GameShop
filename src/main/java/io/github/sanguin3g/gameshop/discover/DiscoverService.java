package io.github.sanguin3g.gameshop.discover;

import io.github.sanguin3g.gameshop.catalog.Product;
import io.github.sanguin3g.gameshop.catalog.ProductRepository;
import io.github.sanguin3g.gameshop.discover.Pick.Reason;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Discover: a short crate of games picked for one shopper, each with the reason it was picked.
 *
 * <p>The idea is the one record shops use: "people who bought this also bought that". We start
 * from the games you like (what you bought, what's in your cart, what you said "into it" to),
 * look at other players who bought those, and count what else they bought. Games on the same shelf
 * and staff picks fill in when there's little to go on; best sellers start a crate for a new visitor.
 *
 * <p>The counting query is plain SQL through {@link JdbcClient}: it's a report over orders, not
 * entities we want to load and change, so JPA would only get in the way.
 */
@Service
public class DiscoverService {

    /** How many games one crate holds. Small on purpose: a few good picks beat an endless feed. */
    public static final int CRATE_SIZE = 12;
    private static final int STARTERS = 12;

    private final ProductRepository products;
    private final JdbcClient jdbc;

    public DiscoverService(ProductRepository products, JdbcClient jdbc) {
        this.products = products;
        this.jdbc = jdbc;
    }

    /**
     * The shopper's crate right now.
     *
     * @param username the signed-in shopper, or null for a guest
     * @param inCart   product ids in the cart (they count as liked, and aren't suggested again)
     */
    @Transactional(readOnly = true)
    public Crate crate(String username, Taste taste, Collection<Long> inCart) {
        List<Product> pool = products.findByBaseGameIsNullOrderByNameAsc();
        Map<Long, Product> byId = pool.stream().collect(Collectors.toMap(Product::getId, Function.identity()));

        Set<Long> owned = username == null ? Set.of() : owned(username);
        Set<Long> seeds = new LinkedHashSet<>(owned);
        seeds.addAll(baseGames(inCart));
        seeds.addAll(taste.liked());
        seeds.retainAll(byId.keySet());

        Set<Long> skip = new LinkedHashSet<>(seeds);
        skip.addAll(taste.passed());

        Map<Long, Integer> sales = sales();
        List<Pick> picks = rank(pool, seeds, skip, boughtTogether(seeds, username), sales);
        int left = Math.max(0, CRATE_SIZE - taste.dug());

        List<Product> starters = seeds.isEmpty()
                ? pool.stream()
                        .sorted(Comparator.comparing((Product p) -> sales.getOrDefault(p.getId(), 0)).reversed()
                                .thenComparing(Product::getName))
                        .limit(STARTERS).toList()
                : List.of();

        return new Crate(picks.stream().limit(left).toList(), taste.dug(),
                ids(owned, byId), ids(taste.liked(), byId), starters);
    }

    /**
     * Scores every game against the seeds and keeps the reason that counted most. Pure (no
     * database), so it can be tested on its own.
     *
     * @param together candidate id -> (seed id -> how many players bought both)
     */
    static List<Pick> rank(List<Product> pool, Set<Long> seeds, Set<Long> skip,
                           Map<Long, Map<Long, Integer>> together, Map<Long, Integer> sales) {
        Map<Long, Product> byId = pool.stream().collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Scored> scored = new ArrayList<>();
        for (Product game : pool) {
            if (skip.contains(game.getId())) {
                continue;
            }
            double score = 0;

            // 1. Bought together: each other player who owns a seed and this game is a vote.
            Long closest = null;
            int closestBuyers = 0;
            for (var entry : together.getOrDefault(game.getId(), Map.of()).entrySet()) {
                score += 3.0 * entry.getValue();
                if (entry.getValue() > closestBuyers) {
                    closest = entry.getKey();
                    closestBuyers = entry.getValue();
                }
            }

            // 2. Same shelf as a game you like.
            Long shelfMate = null;
            for (Long seed : seeds) {
                Product liked = byId.get(seed);
                if (liked != null && liked.getCategory().getId().equals(game.getCategory().getId())) {
                    score += 2.0;
                    if (shelfMate == null) {
                        shelfMate = seed;
                    }
                }
            }

            // 3. Small nudges: staff picks, how well it's rated, how well it sells.
            if (game.isStaffPick()) {
                score += 1.5;
            }
            score += game.getRating().doubleValue() * 0.6;
            score += Math.log1p(sales.getOrDefault(game.getId(), 0)) * 0.5;

            Pick pick;
            if (closestBuyers >= 2) {
                pick = new Pick(game, Reason.BOUGHT_TOGETHER, byId.get(closest), closestBuyers);
            } else if (shelfMate != null) {
                pick = new Pick(game, Reason.SAME_SHELF, byId.get(shelfMate), 0);
            } else if (game.isStaffPick()) {
                pick = new Pick(game, Reason.STAFF_PICK, null, 0);
            } else {
                pick = new Pick(game, Reason.BEST_SELLER, null, sales.getOrDefault(game.getId(), 0));
            }
            scored.add(new Scored(pick, score));
        }
        return scored.stream()
                .sorted(Comparator.comparingDouble(Scored::score).reversed()
                        .thenComparing(s -> s.pick().game().getName()))
                .map(Scored::pick)
                .toList();
    }

    /** Games this shopper has bought. An add-on counts as its game. */
    private Set<Long> owned(String username) {
        return new LinkedHashSet<>(jdbc.sql("""
                        select distinct coalesce(p.base_game_id, p.id) as game_id
                        from order_item oi
                        join orders o on o.id = oi.order_id
                        join account a on a.id = o.account_id
                        join product p on p.id = oi.product_id
                        where lower(a.username) = lower(:me)
                        """)
                .param("me", username)
                .query(Long.class)
                .list());
    }

    private Set<Long> baseGames(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Set.of();
        }
        return new LinkedHashSet<>(jdbc.sql("select coalesce(base_game_id, id) from product where id in (:ids)")
                .param("ids", productIds)
                .query(Long.class)
                .list());
    }

    /** For each game: how many other players bought it together with each seed. */
    private Map<Long, Map<Long, Integer>> boughtTogether(Set<Long> seeds, String username) {
        if (seeds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<Long, Integer>> together = new HashMap<>();
        jdbc.sql("""
                        select b.product_id as game_id, a.product_id as seed_id, count(distinct oa.account_id) as buyers
                        from order_item a
                        join orders oa on oa.id = a.order_id
                        join account who on who.id = oa.account_id
                        join orders ob on ob.account_id = oa.account_id
                        join order_item b on b.order_id = ob.id
                        where a.product_id in (:seeds)
                          and b.product_id <> a.product_id
                          and lower(who.username) <> lower(:me)
                        group by b.product_id, a.product_id
                        """)
                .param("seeds", seeds)
                .param("me", username == null ? "" : username)
                .query((rs, row) -> together
                        .computeIfAbsent(rs.getLong("game_id"), id -> new HashMap<>())
                        .put(rs.getLong("seed_id"), rs.getInt("buyers")))
                .list();
        return together;
    }

    private Map<Long, Integer> sales() {
        Map<Long, Integer> sales = new HashMap<>();
        jdbc.sql("select product_id, sum(quantity) as sold from order_item group by product_id")
                .query((rs, row) -> sales.put(rs.getLong("product_id"), rs.getInt("sold")))
                .list();
        return sales;
    }

    private static List<Product> ids(Set<Long> ids, Map<Long, Product> byId) {
        return ids.stream().map(byId::get).filter(p -> p != null).toList();
    }

    private record Scored(Pick pick, double score) { }

    /**
     * @param picks    what's left in this crate, best first; the first one is on top
     * @param dug      how many games of this crate were already looked at
     * @param owned    games the shopper bought (they steer the picks)
     * @param liked    games the shopper said "into it" to this visit
     * @param starters popular games to tap when we know nothing yet; empty otherwise
     */
    public record Crate(List<Pick> picks, int dug, List<Product> owned, List<Product> liked, List<Product> starters) {

        public Pick top() {
            return picks.isEmpty() ? null : picks.getFirst();
        }

        /** The two sleeves peeking out behind the top one. */
        public List<Pick> behind() {
            return picks.stream().skip(1).limit(2).toList();
        }

        public boolean knowsYou() {
            return !owned.isEmpty() || !liked.isEmpty();
        }

        public int size() {
            return CRATE_SIZE;
        }
    }
}
