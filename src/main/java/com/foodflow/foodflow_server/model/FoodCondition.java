package com.foodflow.foodflow_server.model;

/**
 * How the recipient found the food when they collected it (column food_inspection.food_condition).
 * A fixed list (dropdown) instead of free text, so reports can count them.
 *
 * All values exist BEFORE the food_inspection table is created on purpose: Hibernate adds a CHECK rule
 * listing the allowed values when it creates the table, and never updates it later.
 */
public enum FoodCondition {
    GOOD("Good: fresh and as described"),
    ACCEPTABLE("Acceptable: small problems, still safe to give out"),
    POOR("Poor: not as described");

    private final String label;

    FoodCondition(String label) {
        this.label = label;
    }

    /** Text for pages (the dropdown). */
    public String getLabel() {
        return label;
    }
}
