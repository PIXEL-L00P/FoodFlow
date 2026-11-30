package com.foodflow.foodflow_server.dto;

import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The distribution form: what the recipient types about giving the food out.
 * The photo is NOT here: a file arrives separately (a MultipartFile in the controller).
 * The rules (not in the future, not above the donated quantity, ...) are checked in
 * DistributionService.findProblems because some of them need the claim.
 *
 * Integer / Double (not int / double): an empty box becomes null, so the service can say
 * "please enter ..." instead of silently using 0.
 */
public class DistributionForm {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) // text from the datetime-local input -> LocalDateTime
    private LocalDateTime distributionTime;

    private Integer peopleServed;

    private Double quantityDistributed;

    private String notes;

    public LocalDateTime getDistributionTime() { return distributionTime; }
    public void setDistributionTime(LocalDateTime distributionTime) { this.distributionTime = distributionTime; }

    public Integer getPeopleServed() { return peopleServed; }
    public void setPeopleServed(Integer peopleServed) { this.peopleServed = peopleServed; }

    public Double getQuantityDistributed() { return quantityDistributed; }
    public void setQuantityDistributed(Double quantityDistributed) { this.quantityDistributed = quantityDistributed; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
