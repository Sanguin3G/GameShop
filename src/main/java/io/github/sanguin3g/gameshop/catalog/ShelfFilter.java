package io.github.sanguin3g.gameshop.catalog;

/** The quick filters above the admin's Games list. */
public enum ShelfFilter {
    ALL("Everything"),
    LOW("5 or fewer"),
    OUT("Sold out"),
    ADD_ONS("Add-ons"),
    PICKS("Staff picks");

    private final String label;

    ShelfFilter(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Lets the URL say ?show=low instead of ?show=LOW. */
    public String param() {
        return name().toLowerCase().replace('_', '-');
    }

    public static ShelfFilter from(String param) {
        for (ShelfFilter filter : values()) {
            if (filter.param().equalsIgnoreCase(param == null ? "" : param.strip())) {
                return filter;
            }
        }
        return ALL;
    }
}
