package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

/**
 * "Monitoring" and "System reports" for administrators. Both start with /admin/monitoring or
 * /admin/reports, so AccessInterceptor only lets admins with "Monitoring and reports" (and the supreme admin) in.
 *
 *   GET /admin/monitoring                       -> statuses now, newest donations and claims, what needs attention
 *   GET /admin/reports?from=2026-11-01&to=...   -> totals for a date range (a GET form, so a report can be
 *                                                  refreshed or bookmarked; default = the last 30 days)
 */
@Controller
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/admin/monitoring")
    public String monitoring(Model model) {
        model.addAttribute("m", reportService.monitoring());
        return "report/monitoring";
    }

    /**
     * The boxes are <input type="date">, which send "2026-11-01". @DateTimeFormat(iso = DATE) turns that into a
     * LocalDate. A wrong or empty value simply means "use the default".
     */
    @GetMapping("/admin/reports")
    public String reports(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                          Model model) {
        try {
            model.addAttribute("r", reportService.report(from, to));
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("r", reportService.report(null, null)); // show the default range instead
        }
        return "report/reports";
    }
}
