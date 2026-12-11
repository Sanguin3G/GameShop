package io.github.sanguin3g.gameshop.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    @Column(nullable = false)
    private String description = "";

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    protected Category() {
        // for JPA
    }

    public Category(String name, String description, int displayOrder) {
        this.name = name;
        this.description = description;
        this.displayOrder = displayOrder;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    // Entities are equal when they are the same database row. Using instanceof (not getClass())
    // keeps this working when Hibernate hands out a lazy proxy subclass instead of the real class.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Category other && id != null && id.equals(other.getId());
    }

    // Constant per class: the id is null before the entity is saved, so it can't be part of the hash.
    @Override
    public int hashCode() {
        return Category.class.hashCode();
    }
}
