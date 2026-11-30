package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Database access for notifications.
 * "User_UserId" in a method name = follow the user link and compare its userId (Spring writes the join).
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** The newest 100 of one user (older ones stay in the database, the page just doesn't list them). */
    List<Notification> findTop100ByUser_UserIdOrderByCreatedAtDescNotificationIdDesc(Long userId);

    /** The number next to "Notifications" in the sidebar. */
    long countByUser_UserIdAndReadAtIsNull(Long userId);

    /**
     * "Mark all as read" in ONE SQL UPDATE instead of loading every row.
     * @Modifying tells Spring this query changes data (it must run inside a transaction).
     */
    @Modifying
    @Query("update Notification n set n.readAt = :now where n.user.userId = :userId and n.readAt is null")
    int markAllRead(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
