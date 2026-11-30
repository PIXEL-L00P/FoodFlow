package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.Rating;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/** Database access for ratings ("User_UserId" style names follow a link and compare its id). */
public interface RatingRepository extends JpaRepository<Rating, Long> {

    /** Has this user already rated this claim? (once per claim per side) */
    boolean existsByClaim_ClaimIdAndRater_UserId(Long claimId, Long raterId);

    /** The ratings a user gave, newest first ("My ratings" page). */
    List<Rating> findByRater_UserIdOrderByCreatedAtDesc(Long raterId);

    /** The ratings a user received, newest first ("My ratings" page and the public profile). */
    List<Rating> findByRated_UserIdOrderByCreatedAtDesc(Long ratedId);
}
