package com.foodflow.foodflow_server.dto;

/** One row of the record on the admin's marks page (never the entity). */
public record MarkEventView(String when, String label, boolean markGiven, String effect, String note,
                            Long claimId, String adminName) {
}
