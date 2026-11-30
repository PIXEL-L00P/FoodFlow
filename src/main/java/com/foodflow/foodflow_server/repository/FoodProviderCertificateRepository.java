package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodProviderCertificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Database access for certificates. "Provider_UserId" follows the provider link and compares its id. */
public interface FoodProviderCertificateRepository extends JpaRepository<FoodProviderCertificate, Long> {

    /** "My certificates": newest first. */
    List<FoodProviderCertificate> findByProvider_UserIdOrderByIssuedAtDesc(Long providerId);

    /** One claim has at most one certificate: issueFor first looks whether it already exists. */
    Optional<FoodProviderCertificate> findByClaim(DonationClaim claim);

    /** For the reports. */
    long countByProvider_UserId(Long providerId);

    /** System reports: certificates issued in a date range (from inclusive, to exclusive). */
    long countByIssuedAtGreaterThanEqualAndIssuedAtLessThan(java.time.LocalDateTime from, java.time.LocalDateTime to);
}
