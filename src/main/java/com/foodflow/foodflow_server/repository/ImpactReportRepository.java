package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.ImpactReport;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for impact_report rows. */
public interface ImpactReportRepository extends JpaRepository<ImpactReport, Long> {

    /** "My reports" list: one recipient's reports, newest first. */
    List<ImpactReport> findByRecipientOrderByGeneratedAtDesc(RecipientOrganization recipient);
}
