package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.RatingViews.Line;
import com.foodflow.foodflow_server.dto.RatingViews.Summary;
import com.foodflow.foodflow_server.dto.RatingViews.ToRate;
import com.foodflow.foodflow_server.model.ClaimParty;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.Rating;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.ClaimLookupRepository;
import com.foodflow.foodflow_server.repository.RatingRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * STAR RATINGS. The rules, all in this one class:
 *  - Only the two sides of a COMPLETED claim rate each other, with 1 to 5 stars.
 *  - Once per claim per side, any time after completion, never changed afterwards.
 *  - A rating counts as soon as it is given (the other side may never rate; that is fine).
 *  - The public profile shows the average and the count.
 * Ratings are separate from negative marks and from verified distribution proofs (no combined score).
 */
@Service
public class RatingService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final RatingRepository ratingRepository;
    private final ClaimLookupRepository claimLookup;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public RatingService(RatingRepository ratingRepository, ClaimLookupRepository claimLookup,
                         UserRepository userRepository, NotificationService notificationService) {
        this.ratingRepository = ratingRepository;
        this.claimLookup = claimLookup;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // ---------- rating a claim ----------

    /** Completed claims this user took part in and has NOT rated yet, newest first. */
    @Transactional(readOnly = true)
    public List<ToRate> toRate(Long userId) {
        return claimLookup.findForPartyWithStatus(userId, ClaimStatus.COMPLETED).stream()
                .filter(c -> !ratingRepository.existsByClaim_ClaimIdAndRater_UserId(c.getClaimId(), userId))
                .map(c -> {
                    User other = otherSide(c, userId);
                    return new ToRate(c.getClaimId(), c.getDonation().getFoodName(), nameOf(other), roleOf(other),
                            c.getClaimDate().format(DATE));
                }).toList();
    }

    @Transactional(readOnly = true)
    public int countToRate(Long userId) {
        return toRate(userId).size();
    }

    /** The claim to rate, if this user may still rate it; otherwise a clear message. */
    @Transactional(readOnly = true)
    public ToRate canRate(Long userId, Long claimId) {
        return toRate(userId).stream().filter(t -> t.claimId().equals(claimId)).findFirst()
                .orElseThrow(() -> new BusinessRuleException(
                        "You can rate only a completed claim you took part in, and only once."));
    }

    /** Saves the rating and tells the rated account. */
    @Transactional
    public void rate(Long userId, Long claimId, Integer stars) {
        canRate(userId, claimId);
        if (stars == null || stars < 1 || stars > 5) {
            throw new BusinessRuleException("Please choose 1 to 5 stars");
        }
        DonationClaim claim = claimLookup.findById(claimId).orElseThrow();
        User rater = NegativeMarkService.real(userRepository.findById(userId).orElseThrow());
        User rated = otherSide(claim, userId);
        ratingRepository.save(new Rating(claim, rater, rated, stars));
        notificationService.notify(rated, nameOf(rater) + " rated you " + stars
                + (stars == 1 ? " star" : " stars") + " for \"" + claim.getDonation().getFoodName()
                + "\". You can see it on My ratings.");
    }

    // ---------- "My ratings" ----------

    @Transactional(readOnly = true)
    public List<Line> given(Long userId) {
        return ratingRepository.findByRater_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> line(r, nameOf(r.getRated()))).toList();
    }

    @Transactional(readOnly = true)
    public List<Line> received(Long userId) {
        return ratingRepository.findByRated_UserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> line(r, nameOf(r.getRater()))).toList();
    }

    // ---------- public profile ----------

    /** The average and the number of ratings shown on a public profile. */
    @Transactional(readOnly = true)
    public Summary summaryFor(Long ratedId) {
        List<Rating> ratings = ratingRepository.findByRated_UserIdOrderByCreatedAtDesc(ratedId);
        if (ratings.isEmpty()) {
            return new Summary(null, 0);
        }
        double average = ratings.stream().mapToInt(Rating::getStars).average().orElse(0);
        return new Summary(average, ratings.size());
    }

    // ---------- helpers ----------

    private Line line(Rating r, String otherName) {
        return new Line(r.getStars(), otherName, r.getClaim().getDonation().getFoodName(),
                r.getCreatedAt().format(DATE));
    }

    /** The other side of the claim: the provider for the recipient, the recipient for the provider. */
    private static User otherSide(DonationClaim c, Long userId) {
        User recipient = NegativeMarkService.real(c.getRecipient());
        User provider = NegativeMarkService.real(c.getDonation().getProvider());
        return recipient.getUserId().equals(userId) ? provider : recipient;
    }

    static String nameOf(User userOrProxy) {
        User u = NegativeMarkService.real(userOrProxy);
        // ClaimParty: a provider gives its business name, a recipient its organization name.
        return u instanceof ClaimParty party ? party.getDisplayName() : u.getFullName();
    }

    private static String roleOf(User u) {
        return u instanceof ClaimParty party ? party.getRoleLabel() : "Administrator";
    }
}
