package com.foodflow.foodflow_server.model;

/**
 * Kind of food in a donation (column food_donation.food_type).
 * Instead of free text we use an enum so the provider picks from a dropdown
 * and recipients can filter reliably (a typo like "bakary" could never match a filter).
 *
 * Each value carries a "label": the friendly text shown on pages (the database stores the
 * constant name, e.g. COOKED_MEAL). Also used by the search filter.
 */
public enum FoodType {
    COOKED_MEAL("Cooked meal"),
    BAKERY("Bakery"),
    FRUITS_VEGETABLES("Fruits and vegetables"),
    DAIRY("Dairy"),
    PACKAGED_FOOD("Packaged food"),
    BEVERAGES("Beverages"),
    OTHER("Other");

    // An enum can have fields and a constructor like a normal class.
    // The constructor runs once per constant, e.g. COOKED_MEAL("Cooked meal").
    private final String label;

    FoodType(String label) {
        this.label = label;
    }

    /** Text for pages, e.g. in a Thymeleaf dropdown: th:text="${type.label}". */
    public String getLabel() {
        return label;
    }
}
