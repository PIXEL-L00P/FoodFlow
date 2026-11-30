package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.CsvExport;
import com.foodflow.foodflow_server.dto.ImpactForm;
import com.foodflow.foodflow_server.dto.ImpactLine;
import com.foodflow.foodflow_server.dto.ImpactReportRow;
import com.foodflow.foodflow_server.dto.ImpactReportView;
import com.foodflow.foodflow_server.model.DistributionProof;
import com.foodflow.foodflow_server.model.DistributionRecord;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.ImpactReport;
import com.foodflow.foodflow_server.model.ProofStatus;
import com.foodflow.foodflow_server.model.QuantityUnit;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.repository.DistributionProofRepository;
import com.foodflow.foodflow_server.repository.DistributionRecordRepository;
import com.foodflow.foodflow_server.repository.ImpactReportRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Impact reports for recipients.
 *
 * Rule: a recipient generates a report for a date range (totals from their distribution
 * records) and can export it as CSV. Every distribution record of the recipient inside the range counts.
 * Each person only ever sees THEIR OWN reports (the recipient id comes from the session).
 */
@Service
public class ImpactReportService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    private final ImpactReportRepository reportRepository;
    private final DistributionRecordRepository recordRepository;
    private final DistributionProofRepository proofRepository;
    private final UserRepository userRepository;

    public ImpactReportService(ImpactReportRepository reportRepository, DistributionRecordRepository recordRepository,
                               DistributionProofRepository proofRepository, UserRepository userRepository) {
        this.reportRepository = reportRepository;
        this.recordRepository = recordRepository;
        this.proofRepository = proofRepository;
        this.userRepository = userRepository;
    }

    /** Checks the date range. Returns field name -> message (empty map = fine), shown next to the inputs. */
    public Map<String, String> findProblems(ImpactForm form) {
        Map<String, String> problems = new LinkedHashMap<>();
        if (form.getStartDate() == null) {
            problems.put("startDate", "Please choose the first day");
        }
        if (form.getEndDate() == null) {
            problems.put("endDate", "Please choose the last day");
        } else if (form.getEndDate().isAfter(LocalDate.now())) {
            problems.put("endDate", "The last day cannot be in the future");
        }
        if (problems.isEmpty() && form.getStartDate().isAfter(form.getEndDate())) {
            problems.put("startDate", "The first day must not be after the last day");
        }
        return problems;
    }

    /** Adds up the recipient's distribution records in the range and saves the totals as a report. */
    @Transactional
    public Long generate(Long recipientId, ImpactForm form) {
        Map<String, String> problems = findProblems(form);
        if (!problems.isEmpty()) {
            throw new BusinessRuleException(problems.values().iterator().next());
        }
        RecipientOrganization recipient = findRecipient(recipientId);
        List<DistributionRecord> records = recordsInRange(recipient, form.getStartDate(), form.getEndDate());

        int people = records.stream().mapToInt(DistributionRecord::getPeopleServed).sum();
        // Quantities are added PER UNIT (portions with portions, kg with kg): adding different units is meaningless.
        Map<QuantityUnit, Double> perUnit = new EnumMap<>(QuantityUnit.class);
        for (DistributionRecord r : records) {
            perUnit.merge(r.getClaim().getDonation().getQuantityUnit(), r.getQuantityDistributed(), Double::sum);
        }
        String summary = perUnit.isEmpty() ? "0" : perUnit.entrySet().stream()
                .map(e -> QUANTITY.format(e.getValue()) + " " + e.getKey().getLabel())
                .collect(Collectors.joining(", "));

        return reportRepository.save(new ImpactReport(recipient, form.getStartDate(), form.getEndDate(),
                records.size(), people, summary)).getReportId();
    }

    /** "My reports": this recipient's saved reports, newest first. */
    @Transactional(readOnly = true)
    public List<ImpactReportRow> listFor(Long recipientId) {
        return reportRepository.findByRecipientOrderByGeneratedAtDesc(findRecipient(recipientId)).stream()
                .map(r -> new ImpactReportRow(r.getReportId(), period(r), r.getGeneratedAt().format(DAY_TIME),
                        r.getDistributionCount(), r.getTotalPeopleServed(), r.getQuantitySummary()))
                .toList();
    }

    /** One report with its lines. Only its owner may open it (the id comes from the address). */
    @Transactional(readOnly = true)
    public ImpactReportView getView(Long recipientId, Long reportId) {
        ImpactReport report = findOwnReport(recipientId, reportId);
        return new ImpactReportView(report.getReportId(), report.getRecipient().getOrganizationName(),
                period(report), report.getGeneratedAt().format(DAY_TIME), report.getDistributionCount(),
                report.getTotalPeopleServed(), report.getQuantitySummary(), linesOf(report));
    }

    /**
     * The report as a CSV file (opens in Excel). Starts with a BOM so Excel reads non-English text
     * correctly. Every text cell goes through csv(): quotes are escaped, and a cell that starts with
     * = + - or @ gets a leading ' so a spreadsheet cannot run it as a formula.
     */
    @Transactional(readOnly = true)
    public CsvExport exportCsv(Long recipientId, Long reportId) {
        ImpactReport report = findOwnReport(recipientId, reportId);
        StringBuilder out = new StringBuilder("﻿");
        out.append("Organization,").append(csv(report.getRecipient().getOrganizationName())).append("\r\n");
        out.append("Period,").append(csv(period(report))).append("\r\n");
        out.append("Generated,").append(csv(report.getGeneratedAt().format(DAY_TIME))).append("\r\n");
        out.append("Distributions,").append(report.getDistributionCount()).append("\r\n");
        out.append("People served,").append(report.getTotalPeopleServed()).append("\r\n");
        out.append("Quantity given out,").append(csv(report.getQuantitySummary())).append("\r\n\r\n");
        out.append("Food,Provider,Given out,People served,Quantity,Photo check,Note\r\n");
        for (ImpactLine l : linesOf(report)) {
            out.append(csv(l.foodName())).append(',').append(csv(l.providerName())).append(',')
               .append(csv(l.distributedAt())).append(',').append(l.peopleServed()).append(',')
               .append(csv(l.quantity())).append(',').append(csv(l.proofStatus())).append(',')
               .append(csv(l.notes())).append("\r\n");
        }
        String name = "impact-report-" + report.getStartDate() + "-to-" + report.getEndDate() + ".csv";
        return new CsvExport(name, out.toString());
    }

    // ---------------------------------------------------------------- helpers

    private List<DistributionRecord> recordsInRange(RecipientOrganization recipient, LocalDate from, LocalDate to) {
        // Both days included: from 00:00 of the first day to 23:59:59 of the last day.
        return recordRepository.findByClaimRecipientAndDistributionTimeBetweenOrderByDistributionTimeAsc(
                recipient, from.atStartOfDay(), LocalDateTime.of(to, LocalTime.MAX));
    }

    private List<ImpactLine> linesOf(ImpactReport report) {
        return recordsInRange(report.getRecipient(), report.getStartDate(), report.getEndDate()).stream()
                .map(r -> {
                    FoodDonation d = r.getClaim().getDonation();
                    String proof = proofRepository.findByRecord(r).map(DistributionProof::getStatus)
                            .map(ImpactReportService::proofLabel).orElse("");
                    return new ImpactLine(d.getFoodName(), d.getProvider().getBusinessName(),
                            r.getDistributionTime().format(DAY_TIME), r.getPeopleServed(),
                            QUANTITY.format(r.getQuantityDistributed()) + " " + d.getQuantityUnit().getLabel(),
                            proof, r.getNotes() == null ? "" : r.getNotes());
                })
                .toList();
    }

    private static String proofLabel(ProofStatus status) {
        return switch (status) {
            case PENDING -> "Waiting";
            case VERIFIED -> "Verified";
            case REJECTED -> "Rejected";
        };
    }

    private static String period(ImpactReport r) {
        return r.getStartDate().format(DATE) + " to " + r.getEndDate().format(DATE);
    }

    private ImpactReport findOwnReport(Long recipientId, Long reportId) {
        return reportRepository.findById(reportId)
                .filter(r -> r.getRecipient().getUserId().equals(recipientId))
                .orElseThrow(() -> new BusinessRuleException("This report was not found."));
    }

    private RecipientOrganization findRecipient(Long recipientId) {
        return userRepository.findById(recipientId)
                .filter(RecipientOrganization.class::isInstance)
                .map(RecipientOrganization.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Only recipient organizations have impact reports."));
    }

    /** Makes ONE text safe as a CSV cell (see exportCsv). */
    private static String csv(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String safe = text;
        char first = safe.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@') {
            safe = "'" + safe;
        }
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            safe = "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
