package com.foodflow.foodflow_server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Every 5 minutes: unclaimed donations (AVAILABLE / NEEDS_REVIEW) whose expiry time has passed become
 * EXPIRED, and the provider is notified (business rule "Expiry"; the rules are in DonationService.expireOverdue).
 *
 * How it runs by itself: the main class has @EnableScheduling, so Spring calls every @Scheduled method
 * on its own timer. fixedDelay = wait 5 minutes AFTER each run ends (runs never overlap);
 * initialDelay = first run 30 seconds after the server starts, so a restart also catches up at once.
 * Recipients never see expired food anyway (search only shows donations with time left); this job makes
 * the STATUS honest for the provider's history, the admin pages and the reports.
 */
@Component
public class DonationExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(DonationExpiryJob.class);

    private final DonationService donationService;

    public DonationExpiryJob(DonationService donationService) {
        this.donationService = donationService;
    }

    @Scheduled(fixedDelay = 5 * 60 * 1000, initialDelay = 30 * 1000)
    public void expireOverdueDonations() {
        int expired = donationService.expireOverdue();
        if (expired > 0) {
            log.info("Expiry job: {} donation(s) expired", expired);
        }
    }
}
