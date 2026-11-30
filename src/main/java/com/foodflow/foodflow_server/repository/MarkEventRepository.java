package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.MarkEvent;
import com.foodflow.foodflow_server.model.MarkEventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

/** Database access for mark events. "User_UserId" follows the user link and compares its id. */
public interface MarkEventRepository extends JpaRepository<MarkEvent, Long> {

    /** "How many of this event in the last 30 days?" = created after (now - 30 days). */
    long countByUser_UserIdAndTypeAndCreatedAtAfter(Long userId, MarkEventType type, LocalDateTime after);

    /** The same, but only the events that cost a mark (public profile). */
    long countByUser_UserIdAndTypeAndMarkGivenTrueAndCreatedAtAfter(Long userId, MarkEventType type, LocalDateTime after);

    /** System reports: marks that really cost a mark in a date range (free events and removals are not counted). */
    long countByMarkGivenTrueAndTypeNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            MarkEventType notThisType, LocalDateTime from, LocalDateTime to);

    /** The record for the admin's marks page, newest first. */
    List<MarkEvent> findTop50ByUser_UserIdOrderByCreatedAtDescMarkEventIdDesc(Long userId);
}
