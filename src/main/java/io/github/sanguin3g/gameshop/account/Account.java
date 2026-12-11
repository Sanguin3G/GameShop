package io.github.sanguin3g.gameshop.account;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String username;

    // Only ever a BCrypt hash. The plain password never reaches the database.
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.CUSTOMER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    // Profile: a short bio, up to four favourite games, and whether the games they bought
    // and their recent purchases are shown to others.
    @Column(length = 280)
    private String bio;

    @Column(name = "show_library", nullable = false)
    private boolean showLibrary = true;

    @ElementCollection(fetch = FetchType.EAGER) // four ids at most; pages read them outside a transaction
    @CollectionTable(name = "showcase", joinColumns = @JoinColumn(name = "account_id"))
    @OrderColumn(name = "position")
    @Column(name = "product_id")
    private List<Long> showcase = new ArrayList<>();

    protected Account() {
        // for JPA
    }

    public Account(String username, String passwordHash, Role role) {
        this.username = username.strip();
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
    }

    public void changeRole(Role newRole) {
        this.role = newRole;
    }

    /** The caller has checked that every showcased game was bought by this account. */
    public void updateProfile(String bio, boolean showLibrary, List<Long> showcase) {
        this.bio = bio == null || bio.isBlank() ? null : bio.strip();
        this.showLibrary = showLibrary;
        this.showcase.clear();
        this.showcase.addAll(showcase);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getBio() {
        return bio;
    }

    public boolean isShowLibrary() {
        return showLibrary;
    }

    public List<Long> getShowcase() {
        return List.copyOf(showcase);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Account other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Account.class.hashCode();
    }
}
