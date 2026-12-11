package io.github.sanguin3g.gameshop.community;

import io.github.sanguin3g.gameshop.account.Account;
import io.github.sanguin3g.gameshop.account.AccountRepository;
import io.github.sanguin3g.gameshop.order.OrderRepository;
import io.github.sanguin3g.gameshop.order.OwnedGame;
import io.github.sanguin3g.gameshop.order.PurchaseLine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public profiles: what a person bought here, their favourites, and what they wrote. */
@Service
@Transactional(readOnly = true)
public class ProfileService {

    static final int ACTIVITY_LINES = 8;

    private final AccountRepository accounts;
    private final OrderRepository orders;
    private final ReviewService reviews;

    public ProfileService(AccountRepository accounts, OrderRepository orders, ReviewService reviews) {
        this.accounts = accounts;
        this.orders = orders;
        this.reviews = reviews;
    }

    public Profile profile(String username, String viewer) {
        Account account = accounts.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ProfileNotFoundException(username));
        boolean own = viewer != null && viewer.equalsIgnoreCase(account.getUsername());
        List<OwnedGame> owned = orders.findOwnedGames(account.getId());
        Map<Long, OwnedGame> byId = owned.stream()
                .collect(Collectors.toMap(OwnedGame::productId, Function.identity()));
        // Showcased games stay in the owner's order; one they no longer own is skipped.
        List<OwnedGame> showcase = account.getShowcase().stream().map(byId::get).filter(g -> g != null).toList();
        List<ReviewView> written = reviews.byAuthor(account, viewer);
        boolean hidden = !account.isShowLibrary() && !own;
        return new Profile(account, own, owned.size(), written.size(), reviews.helpfulReceived(account),
                showcase, hidden ? List.of() : owned, !account.isShowLibrary(),
                written, hidden ? activityOf(List.of(), written) : activityOf(purchases(account), written));
    }

    /** The games this person can put in their showcase: everything they bought. */
    public List<OwnedGame> ownedGames(String username) {
        return orders.findOwnedGames(account(username).getId());
    }

    @Transactional
    public void update(String username, ProfileForm form) {
        Account account = account(username);
        List<Long> owned = orders.findOwnedGames(account.getId()).stream().map(OwnedGame::productId).toList();
        List<Long> picks = orderPicks(account.getShowcase(), form.showcaseOrEmpty()).stream()
                .filter(owned::contains).limit(4).toList();
        account.updateProfile(form.bio(), form.showLibrary(), picks);
    }

    /**
     * The form sends ticked games in library order, so saving would shuffle the favourites. Games already on the
     * shelf keep their place; new ones go after them. Package-private for the unit test.
     */
    static List<Long> orderPicks(List<Long> current, List<Long> ticked) {
        List<Long> picks = new ArrayList<>(current.stream().filter(ticked::contains).toList());
        ticked.stream().filter(id -> !picks.contains(id)).forEach(picks::add);
        return picks;
    }

    public Account account(String username) {
        return accounts.findByUsernameIgnoreCase(username).orElseThrow(() -> new ProfileNotFoundException(username));
    }

    /** Orders grouped into one line each. */
    private List<Activity> purchases(Account account) {
        Map<Long, List<PurchaseLine>> byOrder = new LinkedHashMap<>();
        for (PurchaseLine line : orders.findPurchaseLines(account.getId(), PageRequest.of(0, 40))) {
            byOrder.computeIfAbsent(line.orderId(), id -> new ArrayList<>()).add(line);
        }
        return byOrder.values().stream()
                .map(lines -> new Activity(lines.getFirst().at(), Activity.Kind.BOUGHT, lines.stream()
                        .map(l -> new OwnedGame(l.productId(), l.name(), l.imageUrl(), l.at())).toList()))
                .toList();
    }

    /** Purchases and reviews together, newest first. Package-private for the unit test. */
    static List<Activity> activityOf(List<Activity> purchases, List<ReviewView> written) {
        List<Activity> all = new ArrayList<>(purchases);
        for (ReviewView r : written) {
            all.add(new Activity(r.createdAt(),
                    r.recommended() ? Activity.Kind.RECOMMENDED : Activity.Kind.NOT_RECOMMENDED,
                    List.of(new OwnedGame(r.productId(), r.productName(), r.productImage(), r.createdAt()))));
        }
        return all.stream().sorted(Comparator.comparing(Activity::at).reversed()).limit(ACTIVITY_LINES).toList();
    }
}
