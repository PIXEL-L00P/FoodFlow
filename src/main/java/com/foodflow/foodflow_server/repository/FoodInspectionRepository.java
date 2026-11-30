package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodInspection;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for food_inspection rows. Spring writes the SQL from the method names. */
public interface FoodInspectionRepository extends JpaRepository<FoodInspection, Long> {

    /** True if this claim already has its inspection (a claim can be inspected only once). */
    boolean existsByClaim(DonationClaim claim);
}
