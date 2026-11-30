package com.foodflow.foodflow_server.model;

/**
 * The two kinds of administrator.
 * Both review flagged items; only the OWNER manages other administrators.
 *
 * NAME ON THE PAGES: the code (and the database) keeps the value OWNER, but users see the LABEL
 * "Supreme admin". The label lives only here,
 * so every page and message uses getLabel() and the word can be changed again in one place.
 * Changing a label never touches the database: the table stores the name OWNER, not the label.
 */
public enum AdminRole {
    /** The first administrator, created on the /setup page. Adds and deactivates admins. */
    OWNER("Supreme admin"),
    /** Added by the supreme admin with a temporary password. */
    ADMIN("Administrator");

    private final String label;

    AdminRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
