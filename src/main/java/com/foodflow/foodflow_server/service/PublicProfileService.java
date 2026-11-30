package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.PublicProfileView;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.ProofStatus;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.ClaimLookupRepository;
import com.foodflow.foodflow_server.repository.FoodDonationRepository;
import com.foodflow.foodflow_server.repository.FoodProviderCertificateRepository;
import com.foodflow.foodflow_server.repository.ProofLookupRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Public profiles: a page about a food provider or recipient organization that
 * other LOGGED-IN users reach by clicking that account's name (there is no list or search of all users).
 *
 * Only ACTIVE providers and recipients have one. Administrators, accounts still waiting for review, rejected
 * and suspended accounts get "not found", so a page never shows an account that can't take part right now.
 * It only READS: the claim and proof numbers come through read-only lookups (nothing is changed).
 */
@Service
public class PublicProfileService {

    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    /** At most this many areas are listed, so a busy provider's profile stays short. */
    private static final int MAX_AREAS = 5;

    private final UserRepository userRepository;
    private final NegativeMarkService negativeMarkService;
    private final FoodDonationRepository donationRepository;
    private final FoodProviderCertificateRepository certificateRepository;
    private final ClaimLookupRepository claimLookup;
    private final ProofLookupRepository proofLookup;
    private final RatingService ratingService;

    public PublicProfileService(UserRepository userRepository, NegativeMarkService negativeMarkService,
                                FoodDonationRepository donationRepository,
                                FoodProviderCertificateRepository certificateRepository,
                                ClaimLookupRepository claimLookup, ProofLookupRepository proofLookup,
                                RatingService ratingService) {
        this.userRepository = userRepository;
        this.negativeMarkService = negativeMarkService;
        this.donationRepository = donationRepository;
        this.certificateRepository = certificateRepository;
        this.claimLookup = claimLookup;
        this.proofLookup = proofLookup;
        this.ratingService = ratingService;
    }

    /**
     * @param userId        whose profile
     * @param viewerId      who is looking (to say "this is how others see you" on your own profile)
     * @return empty when there is no public profile for this id
     */
    @Transactional(readOnly = true)
    public Optional<PublicProfileView> find(Long userId, Long viewerId) {
        User found = userRepository.findById(userId).map(NegativeMarkService::real).orElse(null);
        if (!(found instanceof Member u) || u.getAccountStatus() != AccountStatus.ACTIVE) {
            return Optional.empty(); // administrators (not a Member) and inactive accounts have no public profile
        }
        Long id = u.getUserId();
        // ClaimParty (the interface): each side answers these three in its own way.
        String name = u.getDisplayName(), role = u.getRoleLabel(), category = u.getCategoryLabel();
        long donations = 0, certificates = 0, pickups = 0, verified = 0;
        int reputation = 0;
        List<String> areas = List.of();
        boolean provider = u instanceof FoodProvider;
        if (u instanceof FoodProvider) {
            donations = donationRepository.countByProvider_UserIdAndStatus(id, DonationStatus.COMPLETED);
            certificates = certificateRepository.countByProvider_UserId(id);
            areas = donationRepository.findAreasOfProvider(id).stream()
                    .filter(Objects::nonNull).filter(a -> !a.isBlank()).limit(MAX_AREAS).toList();
        } else {
            RecipientOrganization r = (RecipientOrganization) u;
            pickups = claimLookup.countByRecipient_UserIdAndStatus(id, ClaimStatus.COMPLETED);
            verified = proofLookup.countByRecord_Claim_Recipient_UserIdAndStatus(id, ProofStatus.VERIFIED);
            reputation = r.getReputationScore();
        }
        // Each contact detail only if the account ticked it on My profile (three separate boxes).
        return Optional.of(new PublicProfileView(id, name, role, category,
                u.getCreatedAt().format(MONTH_YEAR), ActivityLabel.of(u.getLastLoginAt()),
                negativeMarkService.penalizedMissedConfirmations(id), PlatformRules.WINDOW_DAYS,
                provider, donations, certificates, areas, pickups, verified, reputation,
                u.isShowNameOnProfile() ? u.getFullName() : null,
                u.isShowPhoneOnProfile() ? u.getPhone() : null,
                u.isShowEmailOnProfile() ? u.getEmail() : null,
                ratingService.summaryFor(id), id.equals(viewerId)));
    }
}
