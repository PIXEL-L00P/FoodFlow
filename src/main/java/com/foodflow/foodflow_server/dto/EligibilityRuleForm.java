package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * The form on "Manage Eligibility Rules". Integer (not int) so an EMPTY box becomes null and @NotNull
 * shows a clear message, instead of a confusing conversion error.
 * The rule "review hours must be MORE than the minimum" involves two fields, so EligibilityRuleService checks it.
 */
public class EligibilityRuleForm {

    @NotNull(message = "Please enter the minimum hours")
    @Min(value = 1, message = "At least 1 hour")
    @Max(value = 48, message = "At most 48 hours")
    private Integer minimumHours;

    @NotNull(message = "Please enter the review hours")
    @Min(value = 2, message = "At least 2 hours")
    @Max(value = 72, message = "At most 72 hours")
    private Integer reviewHours;

    public Integer getMinimumHours() { return minimumHours; }
    public void setMinimumHours(Integer minimumHours) { this.minimumHours = minimumHours; }

    public Integer getReviewHours() { return reviewHours; }
    public void setReviewHours(Integer reviewHours) { this.reviewHours = reviewHours; }
}
