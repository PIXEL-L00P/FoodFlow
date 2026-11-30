package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.DonationCard;
import com.foodflow.foodflow_server.dto.DonationDetails;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodType;
import com.foodflow.foodflow_server.repository.DonationClaimRepository;
import com.foodflow.foodflow_server.repository.FoodDonationRepository;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business rules for recipients' donation search.
 *
 * Rule: recipients only see AVAILABLE donations with MORE than the minimum time
 * (2 hours) left before expiry. They can filter by area and food type.
 */
@Service
public class SearchService {


    // Formats for the page: "19 Nov, 7:00 PM". Locale.ENGLISH so it always prints "PM", "Nov".
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    // Prints 40.0 as "40" and 2.5 as "2.5".
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    private final FoodDonationRepository donationRepository;
    // The minimum hours come from the ONE place that knows the time limits (an admin can change them).
    private final EligibilityRuleService eligibilityRules;
    // Read only: to show a "Requested" badge on a donation that already has a PENDING claim.
    private final DonationClaimRepository claimRepository;

    // Constructor injection: Spring passes in the objects it created.
    public SearchService(FoodDonationRepository donationRepository, EligibilityRuleService eligibilityRules,
                         DonationClaimRepository claimRepository) {
        this.donationRepository = donationRepository;
        this.eligibilityRules = eligibilityRules;
        this.claimRepository = claimRepository;
    }

    /**
     * Returns the donations a recipient may see, filtered by area and food type.
     *
     * @param area     typed by the user; blank = all areas. Matching ignores upper/lower case and
     *                 also accepts part of the name ("dhan" finds "Dhanmondi").
     * @param foodType chosen in the dropdown; null = all types.
     *
     * @Transactional(readOnly = true): keeps the database session open while this method runs.
     * That matters because FoodDonation.provider is LAZY: reading getProvider().getBusinessName()
     * outside a transaction would fail (open-in-view is off). So we build the DTOs right here.
     */
    @Transactional(readOnly = true)
    public List<DonationCard> searchAvailable(String area, FoodType foodType) {
        // "More than 2 hours left" = expiry time is after (now + 2 hours).
        LocalDateTime visibleIfExpiresAfter = LocalDateTime.now().plusHours(eligibilityRules.getMinimumHours());

        String areaFilter = (area == null) ? "" : area.trim().toLowerCase(Locale.ROOT);

        return donationRepository
                .findByStatusAndExpiryTimeAfterOrderByExpiryTimeAsc(DonationStatus.AVAILABLE, visibleIfExpiresAfter)
                .stream()
                .filter(d -> areaFilter.isEmpty() || d.getArea().toLowerCase(Locale.ROOT).contains(areaFilter))
                .filter(d -> foodType == null || d.getFoodType() == foodType)
                .map(this::toCard)
                .toList();
    }

    /**
     * Finds ONE donation for the details page, only if a recipient may see it.
     * The same rule as the search list: status AVAILABLE and MORE than the minimum hours left.
     * We check again here (not only in the list) because anybody can type /donations/5 in the
     * address bar, or open an old bookmark of a donation that has since been claimed or expired.
     * Optional.empty() = "not visible" -> the controller shows the 404 page.
     */
    @Transactional(readOnly = true)
    public Optional<DonationDetails> findVisibleDetails(Long id) {
        LocalDateTime visibleIfExpiresAfter = LocalDateTime.now().plusHours(eligibilityRules.getMinimumHours());
        return donationRepository.findById(id)
                .filter(d -> d.getStatus() == DonationStatus.AVAILABLE)
                .filter(d -> d.getExpiryTime().isAfter(visibleIfExpiresAfter))
                .map(this::toDetails);
    }

    private DonationDetails toDetails(FoodDonation d) {
        // ONE place for the wording ("Active today", "Active this week" ...).
        ActivityLabel activity = ActivityLabel.of(d.getProvider().getLastLoginAt());
        return new DonationDetails(
                d.getDonationId(),
                d.getFoodName(),
                QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel(),
                d.getFoodType().getLabel(),
                d.getProvider().getBusinessName(),
                d.getArea(),
                d.getPickupLocation(),
                d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME),
                d.getExpiryTime().format(DAY_TIME),
                d.getPreparationTime() == null ? null : d.getPreparationTime().format(DAY_TIME),
                blankToNull(d.getPackagingDetails()),
                blankToNull(d.getHandlingDetails()),
                activity.label(),
                activity.badgeClass());
    }

    /** Empty text becomes null, so the page can simply hide that row. */
    private static String blankToNull(String text) {
        return (text == null || text.isBlank()) ? null : text;
    }

    /** Copies one entity into a display-ready DTO. */
    private DonationCard toCard(FoodDonation d) {
        String quantity = QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel();
        String window = d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME);
        ActivityLabel activity = ActivityLabel.of(d.getProvider().getLastLoginAt());
        return new DonationCard(
                d.getDonationId(),
                d.getFoodName(),
                quantity,
                d.getArea(),
                d.getFoodType().getLabel(),
                d.getProvider().getBusinessName(),
                window,
                d.getExpiryTime().format(DAY_TIME),
                activity.label(),
                activity.badgeClass(),
                // One claim at a time: while a claim is PENDING nobody else can claim it, so tell the others
                // it is "Requested" (it can become free again if that claim is rejected or cancelled).
                claimRepository.existsByDonationAndStatusIn(d, List.of(ClaimStatus.PENDING)));
    }
}
