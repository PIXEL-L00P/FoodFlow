package com.foodflow.foodflow_server.dto;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * How recently a user was active, as a simple label other users may see.
 * Recipients see the provider's label on donations, providers see the recipient's label on claims,
 * administrators see it next to the exact date. Nobody is ever blocked for being inactive.
 *
 * ONE place decides the wording, so every page says the same thing.
 * Usage in a service:  ActivityLabel.of(user.getLastLoginAt())
 * Usage in a page:     <span class="badge" th:classappend="${a.badgeClass}" th:text="${a.label}">...</span>
 *
 * @param label      e.g. "Active this week"
 * @param badgeClass the CSS class for the colour: badge-success (recent), badge-warning (this month),
 *                   "" (grey: older or never)
 */
public record ActivityLabel(String label, String badgeClass) {

    public static ActivityLabel of(LocalDateTime lastLoginAt) {
        if (lastLoginAt == null) {
            return new ActivityLabel("Not active yet", "");
        }
        LocalDateTime now = LocalDateTime.now();
        if (lastLoginAt.toLocalDate().equals(LocalDate.now())) {
            return new ActivityLabel("Active today", "badge-success");
        }
        long days = Duration.between(lastLoginAt, now).toDays();
        if (days < 7) {
            return new ActivityLabel("Active this week", "badge-success");
        }
        if (days <= 30) {
            return new ActivityLabel("Active this month", "badge-warning");
        }
        return new ActivityLabel("Last active over a month ago", "");
    }
}
