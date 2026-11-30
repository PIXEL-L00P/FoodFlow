package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.EligibilityRule;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for the one row of donation time limits (findById(1) / save are all we need). */
public interface EligibilityRuleRepository extends JpaRepository<EligibilityRule, Long> {
}
