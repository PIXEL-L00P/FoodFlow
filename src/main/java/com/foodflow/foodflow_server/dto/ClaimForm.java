package com.foodflow.foodflow_server.dto;

import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The claim form (/donations/{id}/claim): what the recipient types.
 *
 * The rules (time inside the window, before expiry) need the donation, so they are
 * checked in ClaimService.findProblems, not with annotations here.
 *
 * pickupTime: the HTML input type="datetime-local" (a date + time picker built into the browser,
 * no JavaScript) sends text like "2026-11-21T19:30". @DateTimeFormat tells Spring to turn that
 * text into a LocalDateTime.
 */
public class ClaimForm {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime pickupTime;

    public LocalDateTime getPickupTime() { return pickupTime; }
    public void setPickupTime(LocalDateTime pickupTime) { this.pickupTime = pickupTime; }
}
