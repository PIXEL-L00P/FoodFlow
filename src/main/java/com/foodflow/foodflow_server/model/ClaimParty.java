package com.foodflow.foodflow_server.model;

/**
 * One side of a claim: a food provider or a recipient organization (never an administrator).
 *
 * WHY an interface (and not only the Member class): an interface is a CONTRACT. It lists what every side
 * of a claim must be able to tell about itself, but not HOW. The two classes answer differently:
 *   getDisplayName()   -> a provider gives its business name, a recipient its organization name
 *   getCategoryLabel() -> a provider gives its ProviderType label, a recipient its OrganizationType label
 * So pages and services (disputes, ratings, public profiles, marks) can write ONE line,
 * "party.getDisplayName()", instead of "if provider ... else if recipient ..." every time.
 *
 * Member (the abstract class) holds the DATA the two sides share; this interface names the BEHAVIOUR
 * they promise. An interface can't hold data (fields), which is exactly why both exist.
 * In UML: «interface» ClaimParty, realized by Member (dashed line with a hollow triangle).
 */
public interface ClaimParty {

    /** The account's id (the same number as users.user_id). */
    Long getUserId();

    /** The name other users see: business name (provider) or organization name (recipient). */
    String getDisplayName();

    /** "Food provider" or "Recipient organization". */
    String getRoleLabel();

    /** The account type, e.g. "Restaurant, hotel, or café" or "NGO". */
    String getCategoryLabel();

    /** Current negative marks (changed only by NegativeMarkService). */
    int getNegativeMarkCount();
}
