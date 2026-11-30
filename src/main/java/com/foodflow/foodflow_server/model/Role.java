package com.foodflow.foodflow_server.model;

/**
 * Which kind of account a user is. Chosen at registration.
 *
 * There is NO "role" column in the database: the role is already known from WHICH subclass
 * the user is (a row in food_provider, recipient_organization or administrator).
 * This enum just gives that fact a simple name the client app can read.
 */
public enum Role {
    FOOD_PROVIDER,
    RECIPIENT_ORGANIZATION,
    ADMINISTRATOR;

    /** Finds the role of a user object from its Java class. */
    public static Role of(User user) {
        if (user instanceof FoodProvider) {
            return FOOD_PROVIDER;
        }
        if (user instanceof RecipientOrganization) {
            return RECIPIENT_ORGANIZATION;
        }
        if (user instanceof Administrator) {
            return ADMINISTRATOR;
        }
        // Can't happen today (User is abstract and has only these 3 subclasses),
        // but if someone adds a new subclass and forgets this method, fail loudly.
        throw new IllegalStateException("Unknown user type: " + user.getClass().getSimpleName());
    }
}
