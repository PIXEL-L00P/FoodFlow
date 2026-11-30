package com.foodflow.foodflow_server.model;

/**
 * Where a dispute stands (column dispute.status). Stored by NAME; the label is only for pages.
 * Both values exist before the dispute table is created.
 */
public enum DisputeStatus {
    /** Reported; the other side may reply; waiting for an administrator. */
    OPEN("Open"),
    /** An administrator decided and wrote the resolution notes. */
    RESOLVED("Resolved");

    private final String label;

    DisputeStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
