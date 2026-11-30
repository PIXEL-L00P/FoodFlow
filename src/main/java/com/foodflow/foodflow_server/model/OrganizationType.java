package com.foodflow.foodflow_server.model;

/**
 * What kind of recipient an account is.
 *
 * One value instead of three recipient SUBCLASSES (NGO,
 * CommunityOrganization, OtherRecipientOrganization) with one "organization_type" column.
 * VOLUNTEER is for (individual volunteers who collect food for people in need).
 *
 * The label is the text shown on the registration pages; the database stores the name.
 */
public enum OrganizationType {
    NGO("NGO"),
    COMMUNITY_ORGANIZATION("Community organization"),
    /** An individual volunteer: NID + a reference, reviewed by an administrator. */
    VOLUNTEER("Volunteer"),
    /** Charities, shelters and anything else. */
    OTHER("Other (charity, shelter, ...)");

    private final String label;

    OrganizationType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
