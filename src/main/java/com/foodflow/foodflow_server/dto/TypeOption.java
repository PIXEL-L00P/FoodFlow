package com.foodflow.foodflow_server.dto;

/**
 * One card on the "choose your type" registration page.
 *
 * @param value       the enum name sent in the link, e.g. "VOLUNTEER"
 * @param label       e.g. "Volunteer"
 * @param needs       what this type must provide
 * @param automatic   true = can become active automatically; false = checked by an administrator
 */
public record TypeOption(String value, String label, String needs, boolean automatic) {
}
