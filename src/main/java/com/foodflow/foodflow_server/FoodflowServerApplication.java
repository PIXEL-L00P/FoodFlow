package com.foodflow.foodflow_server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * @EnableScheduling switches on Spring's timer. Without it, methods marked @Scheduled (
 * ClaimTimeJob, DonationExpiryJob) are simply never called: no error, they just never run.
 * With it, Spring calls each @Scheduled method by itself at its interval (every 5 minutes).
 */
@SpringBootApplication
@EnableScheduling
public class FoodflowServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(FoodflowServerApplication.class, args);
	}

}
