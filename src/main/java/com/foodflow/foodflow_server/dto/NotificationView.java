package com.foodflow.foodflow_server.dto;

/**
 * One notification as shown on /notifications (a DTO: pages never get the entity itself).
 *
 * @param createdAt readable date, e.g. "21 Nov 2026, 11:05 PM"
 * @param unread    true until the user marks it as read (shown highlighted)
 */
public record NotificationView(Long notificationId, String message, String createdAt, boolean unread) {
}
