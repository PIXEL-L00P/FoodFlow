package com.foodflow.foodflow_server.dto;

import java.util.List;

/**
 * A provider's or recipient's negative marks: the total and one counter per rule
 * ("My negative marks" on the profile, and the admin's marks page).
 *
 * @param marks    the total negative marks (FoodProvider / RecipientOrganization.negativeMarkCount)
 * @param counters one line per counted rule, e.g. "Cancelled approved claims: 2 of 4 free"
 */
public record MarkSummary(String name, String roleLabel, int marks, List<Counter> counters, int windowDays) {

    /**
     * @param used   how many in the last 30 days
     * @param free   how many are free (0 = every one costs a mark)
     * @param text   ready to show, e.g. "2 of 4 free" or "1 (each one costs a mark)"
     * @param atRisk true when the NEXT one will cost a mark (shown highlighted)
     */
    public record Counter(String label, long used, int free, String text, boolean atRisk) {
    }
}
