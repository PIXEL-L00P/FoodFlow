package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ReportViews.Amount;
import com.foodflow.foodflow_server.dto.ReportViews.Count;
import com.foodflow.foodflow_server.dto.ReportViews.MonitorClaim;
import com.foodflow.foodflow_server.dto.ReportViews.MonitorDonation;
import com.foodflow.foodflow_server.dto.ReportViews.Monitoring;
import com.foodflow.foodflow_server.dto.ReportViews.Ranked;
import com.foodflow.foodflow_server.dto.ReportViews.SystemReport;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DisputeStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.FoodType;
import com.foodflow.foodflow_server.model.MarkEventType;
import com.foodflow.foodflow_server.model.QuantityUnit;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.ClaimLookupRepository;
import com.foodflow.foodflow_server.repository.DisputeRepository;
import com.foodflow.foodflow_server.repository.FoodDonationRepository;
import com.foodflow.foodflow_server.repository.FoodProviderCertificateRepository;
import com.foodflow.foodflow_server.repository.MarkEventRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * "Monitoring overview" and "System reports" for administrators.
 * Everything here only READS: it counts rows in the tables the other steps fill.
 *
 * Monitoring = what is happening NOW (statuses, newest donations and claims, what needs attention).
 * Reports    = what HAPPENED in a date range (donations posted, claims, certificates, disputes, marks, top lists).
 *
 * The sums are done in Java over the rows of the range (a course project has hundreds of rows, not millions);
 * a big website would let the database do the GROUP BY instead.
 */
@Service
public class ReportService {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    /** The longest range a report may cover (so a mistyped year can't make a huge report). */
    private static final int MAX_DAYS = 366;

    private final FoodDonationRepository donationRepository;
    private final ClaimLookupRepository claimLookup;
    private final UserRepository userRepository;
    private final FoodProviderCertificateRepository certificateRepository;
    private final DisputeRepository disputeRepository;
    private final MarkEventRepository markEventRepository;

    public ReportService(FoodDonationRepository donationRepository, ClaimLookupRepository claimLookup,
                         UserRepository userRepository, FoodProviderCertificateRepository certificateRepository,
                         DisputeRepository disputeRepository, MarkEventRepository markEventRepository) {
        this.donationRepository = donationRepository;
        this.claimLookup = claimLookup;
        this.userRepository = userRepository;
        this.certificateRepository = certificateRepository;
        this.disputeRepository = disputeRepository;
        this.markEventRepository = markEventRepository;
    }

    // ===================== monitoring (now) =====================

    @Transactional(readOnly = true)
    public Monitoring monitoring() {
        List<Count> donations = Arrays.stream(DonationStatus.values())
                .map(s -> new Count(s.name(), s.getLabel(), donationRepository.countByStatus(s))).toList();
        List<Count> claims = Arrays.stream(ClaimStatus.values())
                .map(s -> new Count(s.name(), label(s), claimLookup.countByStatus(s))).toList();
        List<MonitorDonation> recentDonations = donationRepository.findTop20ByOrderByCreatedAtDesc().stream()
                .map(d -> new MonitorDonation(d.getDonationId(), d.getFoodName(), d.getProvider().getBusinessName(),
                        d.getArea(), d.getStatus().name(), d.getStatus().getLabel(),
                        d.getExpiryTime().format(DAY_TIME), d.getCreatedAt().format(DAY_TIME)))
                .toList();
        List<MonitorClaim> recentClaims = claimLookup.findTop20ByOrderByClaimDateDesc().stream()
                .map(c -> new MonitorClaim(c.getClaimId(), c.getDonation().getFoodName(),
                        c.getRecipient().getOrganizationName(), c.getDonation().getProvider().getBusinessName(),
                        c.getStatus().name(), label(c.getStatus()),
                        c.getPickupSchedule().format(DAY_TIME), c.getClaimDate().format(DAY_TIME)))
                .toList();
        return new Monitoring(donations, claims,
                donationRepository.countByStatus(DonationStatus.NEEDS_REVIEW),
                disputeRepository.countByStatus(DisputeStatus.OPEN),
                userRepository.countByAccountStatus(AccountStatus.PENDING_REVIEW),
                recentDonations, recentClaims);
    }

    // ===================== system report (a date range) =====================

    /**
     * @param from first day (inclusive); null = 29 days before "to"
     * @param to   last day (inclusive); null = today
     */
    @Transactional(readOnly = true)
    public SystemReport report(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) {
            throw new BusinessRuleException("The start date must be on or before the end date");
        }
        if (start.plusDays(MAX_DAYS).isBefore(end)) {
            throw new BusinessRuleException("Please choose at most one year");
        }
        // "to" is a whole day: everything BEFORE the start of the next day counts.
        LocalDateTime fromTime = start.atStartOfDay();
        LocalDateTime toTime = end.plusDays(1).atStartOfDay();

        List<FoodDonation> donations = donationRepository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(fromTime, toTime);
        List<DonationClaim> claims = claimLookup.findByClaimDateGreaterThanEqualAndClaimDateLessThan(fromTime, toTime);

        // Accounts: the CURRENT numbers (accounts don't belong to a date range in the same way).
        List<User> users = userRepository.findAll();
        long providers = users.stream().filter(u -> u instanceof FoodProvider && u.getAccountStatus() == AccountStatus.ACTIVE).count();
        long recipients = users.stream().filter(u -> u instanceof RecipientOrganization && u.getAccountStatus() == AccountStatus.ACTIVE).count();
        long waiting = users.stream().filter(u -> u.getAccountStatus() == AccountStatus.PENDING_REVIEW).count();

        Map<DonationStatus, Long> byStatus = countBy(donations, FoodDonation::getStatus);
        List<Count> donationsByStatus = Arrays.stream(DonationStatus.values())
                .map(s -> new Count(s.name(), s.getLabel(), byStatus.getOrDefault(s, 0L))).toList();
        Map<FoodType, Long> byType = countBy(donations, FoodDonation::getFoodType);
        List<Count> donationsByType = Arrays.stream(FoodType.values())
                .map(t -> new Count(t.name(), t.getLabel(), byType.getOrDefault(t, 0L)))
                .filter(c -> c.count() > 0).toList();
        Map<QuantityUnit, Double> byUnit = donations.stream()
                .collect(Collectors.groupingBy(FoodDonation::getQuantityUnit, Collectors.summingDouble(FoodDonation::getQuantity)));
        List<Amount> quantities = Arrays.stream(QuantityUnit.values())
                .filter(byUnit::containsKey)
                .map(u -> new Amount(u.getLabel(), new DecimalFormat("0.##").format(byUnit.get(u)))).toList();

        long completed = claims.stream().filter(c -> c.getStatus() == ClaimStatus.COMPLETED).count();
        String rate = claims.isEmpty() ? "–" : Math.round(100.0 * completed / claims.size()) + "%";

        // Top providers: donations that reached a recipient (COMPLETED) in the range.
        List<Ranked> topProviders = top(donations.stream().filter(d -> d.getStatus() == DonationStatus.COMPLETED)
                .map(d -> d.getProvider().getBusinessName()).toList());
        // Top areas: where most donations were posted.
        List<Ranked> topAreas = top(donations.stream().map(d -> d.getArea().trim()).toList());

        return new SystemReport(start.toString(), end.toString(), start.format(DAY) + " – " + end.format(DAY),
                providers, recipients, waiting,
                donations.size(), donationsByStatus, donationsByType, quantities,
                claims.size(), completed, rate,
                certificateRepository.countByIssuedAtGreaterThanEqualAndIssuedAtLessThan(fromTime, toTime),
                disputeRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(fromTime, toTime),
                disputeRepository.countByResolvedAtGreaterThanEqualAndResolvedAtLessThan(fromTime, toTime),
                markEventRepository.countByMarkGivenTrueAndTypeNotAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        MarkEventType.ADMIN_REMOVED, fromTime, toTime),
                topProviders, topAreas);
    }

    // ---------- helpers ----------

    private static <T, K> Map<K, Long> countBy(List<T> rows, Function<T, K> key) {
        return rows.stream().collect(Collectors.groupingBy(key, Collectors.counting()));
    }

    /** The 5 most frequent names, most first (ties by name, so the order never jumps around). */
    private static List<Ranked> top(List<String> names) {
        return names.stream().collect(Collectors.groupingBy(n -> n, Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(5)
                .map(e -> new Ranked(e.getKey(), e.getValue()))
                .toList();
    }

    /** "COLLECTED" -> "Collected" (ClaimStatus has no labels of its own). */
    private static String label(ClaimStatus s) {
        String n = s.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }
}
