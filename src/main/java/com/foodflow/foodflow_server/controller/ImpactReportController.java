package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.CsvExport;
import com.foodflow.foodflow_server.dto.ImpactForm;
import com.foodflow.foodflow_server.dto.ImpactReportView;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ImpactReportService;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

/**
 * The recipient's impact reports:
 *   GET  /recipient/impact-report                    the date form + the list of my reports
 *   POST /recipient/impact-report                    generate a report
 *   GET  /recipient/impact-report/{id}               one report
 *   GET  /recipient/impact-report/{id}/export.csv    the same report as a CSV file
 * "/recipient/**" is for recipient organizations only (AccessInterceptor); the service also checks
 * that a report belongs to the person asking.
 */
@Controller
public class ImpactReportController {

    private final ImpactReportService reportService;

    public ImpactReportController(ImpactReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/recipient/impact-report")
    public String page(HttpSession session, Model model) {
        model.addAttribute("form", new ImpactForm());
        return showPage(session, model);
    }

    @PostMapping("/recipient/impact-report")
    public String generate(@ModelAttribute("form") ImpactForm form, BindingResult result,
                           HttpSession session, Model model) {
        // A text that is not a date (typeMismatch) is already in "result"; add the rule problems too.
        Map<String, String> problems = reportService.findProblems(form);
        problems.forEach((field, message) -> {
            if (!result.hasFieldErrors(field)) {
                result.rejectValue(field, "invalid", message);
            }
        });
        if (result.hasErrors()) {
            return showPage(session, model);
        }
        try {
            Long id = reportService.generate(currentUser(session).userId(), form);
            return "redirect:/recipient/impact-report/" + id;
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return showPage(session, model);
        }
    }

    @GetMapping("/recipient/impact-report/{id}")
    public String view(@PathVariable Long id, HttpSession session, Model model) {
        ImpactReportView report;
        try {
            report = reportService.getView(currentUser(session).userId(), id);
        } catch (BusinessRuleException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("report", report);
        return "impact/impact-report-view";
    }

    /**
     * Sends the CSV as a download. Content-Type text/csv tells the browser what it is;
     * Content-Disposition "attachment" makes it save the file instead of showing it.
     */
    @GetMapping("/recipient/impact-report/{id}/export.csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long id, HttpSession session) {
        CsvExport csv;
        try {
            csv = reportService.exportCsv(currentUser(session).userId(), id);
        } catch (BusinessRuleException e) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(csv.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(csv.content().getBytes(StandardCharsets.UTF_8));
    }

    private String showPage(HttpSession session, Model model) {
        model.addAttribute("reports", reportService.listFor(currentUser(session).userId()));
        return "impact/impact-report";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
