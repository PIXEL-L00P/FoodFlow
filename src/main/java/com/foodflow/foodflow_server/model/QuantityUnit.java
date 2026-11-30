package com.foodflow.foodflow_server.model;

/**
 * Unit of a donation's quantity (column food_donation.quantity_unit).
 * Instead of free text we use a fixed list (dropdown) so that totals can
 * be added up correctly per unit, e.g. in the impact report ("120 portions, 35 kg").
 */
public enum QuantityUnit {
    PORTIONS("portions"),
    KG("kg"),
    PIECES("pieces"),
    LITERS("liters"),
    PACKETS("packets");

    private final String label;

    QuantityUnit(String label) {
        this.label = label;
    }

    /** Text for pages, e.g. "40 portions". */
    public String getLabel() {
        return label;
    }
}
