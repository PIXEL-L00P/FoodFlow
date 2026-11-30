package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.NotificationView;
import com.foodflow.foodflow_server.model.Notification;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Sends a notification to a user at each key event (business rule "Notifications"): account result,
 * donation flagged / rejected / available / expired, claim approved / rejected / missed, claim completed,
 * proof result, dispute result, ...
 *
 * Everyone calls notificationService.notify(user, message).
 * It SAVES a row in the notification table, which the user sees on /notifications.
 *
 * Transactions: notify() joins the caller's transaction (Spring's default). So if the caller's action
 * fails and is rolled back, its notification is rolled back too: nobody is told about something
 * that didn't happen.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final int MAX_LENGTH = 1000; // the column size

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public void notify(User user, String message) {
        if (user == null || message == null || message.isBlank()) {
            return; // nothing to send
        }
        String text = message.trim();
        if (text.length() > MAX_LENGTH) {
            text = text.substring(0, MAX_LENGTH - 3) + "..."; // never fail an action because a message is long
        }
        notificationRepository.save(new Notification(user, text, LocalDateTime.now()));
        log.info("[notification for user {}] {}", user.getUserId(), text); // still visible in the console
    }

    /** The user's notifications, newest first. */
    @Transactional(readOnly = true)
    public List<NotificationView> listFor(Long userId) {
        return notificationRepository.findTop100ByUser_UserIdOrderByCreatedAtDescNotificationIdDesc(userId).stream()
                .map(n -> new NotificationView(n.getNotificationId(), n.getMessage(),
                        n.getCreatedAt().format(DATE_TIME), !n.isRead()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnread(Long userId) {
        return userId == null ? 0 : notificationRepository.countByUser_UserIdAndReadAtIsNull(userId);
    }

    /** Marks ONE notification as read, but only if it belongs to this user (nobody can touch another's). */
    @Transactional
    public void markRead(Long userId, Long notificationId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new BusinessRuleException("Notification not found"));
        if (!n.getUser().getUserId().equals(userId)) {
            throw new BusinessRuleException("Notification not found"); // same message: don't reveal that it exists
        }
        n.markRead(LocalDateTime.now());
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId, LocalDateTime.now());
    }
}
