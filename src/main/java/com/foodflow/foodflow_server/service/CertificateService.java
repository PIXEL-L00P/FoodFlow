package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.CertificateView;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.FoodProviderCertificate;
import com.foodflow.foodflow_server.repository.FoodProviderCertificateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Issues a FoodProviderCertificate when a claim becomes COMPLETED (business rule "Certificate", required
 * change 6: "generateCertificate" and "issueCertificate" are merged into this ONE system action).
 * Providers never request certificates; the SYSTEM issues them.
 *
 * The claim code calls certificateService.issueFor(claim) right after a claim
 * becomes COMPLETED (after the food inspection, or when the 24-hour inspection deadline passes).
 * Certificates are never requested by hand.
 */
@Service
public class CertificateService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    private final FoodProviderCertificateRepository certificateRepository;
    private final NotificationService notificationService;

    public CertificateService(FoodProviderCertificateRepository certificateRepository,
                              NotificationService notificationService) {
        this.certificateRepository = certificateRepository;
        this.notificationService = notificationService;
    }

    /**
     * Issues the certificate for this completed claim, or does nothing if it already has one.
     * "Does nothing" (instead of an error) on purpose: if the claim code ever calls it twice for the same claim
     * (e.g. inspection + deadline job), the provider still gets exactly ONE certificate.
     * Joins the caller's transaction: if completing the claim fails, no certificate is kept either.
     */
    @Transactional
    public void issueFor(DonationClaim claim) {
        if (claim.getStatus() != ClaimStatus.COMPLETED) {
            throw new BusinessRuleException("A certificate is only issued for a completed claim");
        }
        if (certificateRepository.findByClaim(claim).isPresent()) {
            return; // already issued: one claim, at most one certificate
        }
        FoodDonation donation = claim.getDonation();
        FoodProvider provider = donation.getProvider();
        LocalDateTime now = LocalDateTime.now();
        // When the food was handed over: the pickup time if recorded, otherwise now.
        LocalDateTime completedAt = claim.getCollectionTime() != null ? claim.getCollectionTime() : now;

        FoodProviderCertificate certificate = certificateRepository.save(new FoodProviderCertificate(
                claim, provider, provider.getBusinessName(), donation.getFoodName(),
                QUANTITY.format(donation.getQuantity()) + " " + donation.getQuantityUnit().getLabel(),
                claim.getRecipient().getOrganizationName(), completedAt, now));
        // save() gave the row its id, so now the readable number can be made from it: FF-2026-000012.
        certificate.assignNumber(String.format("FF-%d-%06d", now.getYear(), certificate.getCertificateId()));

        notificationService.notify(provider, "Thank you! Your donation \"" + donation.getFoodName()
                + "\" reached " + claim.getRecipient().getOrganizationName()
                + ". Your certificate " + certificate.getCertificateNumber() + " is on the \"My certificates\" page.");
    }

    /** "My certificates": this provider's certificates, newest first. */
    @Transactional(readOnly = true)
    public List<CertificateView> listFor(Long providerId) {
        return certificateRepository.findByProvider_UserIdOrderByIssuedAtDesc(providerId).stream()
                .map(this::toView).toList();
    }

    /** One certificate for the printable page, only if it belongs to this provider. */
    @Transactional(readOnly = true)
    public CertificateView getOwn(Long providerId, Long certificateId) {
        FoodProviderCertificate c = certificateRepository.findById(certificateId)
                .filter(cert -> cert.getProvider().getUserId().equals(providerId))
                .orElseThrow(() -> new BusinessRuleException("Certificate not found"));
        return toView(c);
    }

    private CertificateView toView(FoodProviderCertificate c) {
        return new CertificateView(c.getCertificateId(), c.getCertificateNumber(), c.getProviderName(),
                c.getFoodName(), c.getQuantity(), c.getRecipientName(),
                c.getCompletedAt().format(DATE), c.getIssuedAt().format(DATE));
    }
}
