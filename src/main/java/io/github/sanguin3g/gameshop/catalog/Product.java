package io.github.sanguin3g.gameshop.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    // BigDecimal, not double: 0.1 + 0.2 must be exactly 0.3 when we add up an order.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, columnDefinition = "text")
    private String description = "";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "release_date", nullable = false)
    private LocalDate releaseDate;

    @Column(nullable = false, precision = 2, scale = 1)
    private BigDecimal rating;

    @Column(nullable = false)
    private int stock;

    @Column(name = "staff_pick", nullable = false)
    private boolean staffPick;

    @Column(name = "steam_app_id", unique = true)
    private Integer steamAppId;

    protected Product() {
        // for JPA
    }

    public Product(String name, String imageUrl, BigDecimal price, String description,
                   Category category, LocalDate releaseDate, BigDecimal rating, int stock,
                   boolean staffPick, Integer steamAppId) {
        update(name, imageUrl, price, description, category, releaseDate, rating, stock, staffPick, steamAppId);
    }

    /** Replaces all editable fields at once (used by the admin form). */
    public void update(String name, String imageUrl, BigDecimal price, String description,
                       Category category, LocalDate releaseDate, BigDecimal rating, int stock,
                       boolean staffPick, Integer steamAppId) {
        this.name = name.strip();
        this.imageUrl = imageUrl.strip();
        this.price = price;
        this.description = description.strip();
        this.category = category;
        this.releaseDate = releaseDate;
        this.rating = rating;
        this.stock = stock;
        this.staffPick = staffPick;
        this.steamAppId = steamAppId;
    }

    public void changeStock(int newStock) {
        if (newStock < 0) {
            throw new IllegalArgumentException("Stock can't be negative");
        }
        this.stock = newStock;
    }

    public boolean isFree() {
        return price.signum() == 0;
    }

    public boolean isInStock() {
        return stock > 0;
    }

    public boolean isLowStock() {
        return stock > 0 && stock <= 5;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getDescription() {
        return description;
    }

    public Category getCategory() {
        return category;
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public int getStock() {
        return stock;
    }

    public boolean isStaffPick() {
        return staffPick;
    }

    public Integer getSteamAppId() {
        return steamAppId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Product other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Product.class.hashCode();
    }
}
