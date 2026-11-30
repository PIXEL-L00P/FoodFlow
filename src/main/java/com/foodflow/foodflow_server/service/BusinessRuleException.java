package com.foodflow.foodflow_server.service;

/**
 * Thrown by a service when a request breaks a business rule
 * (e.g. "This email is already registered", "Invalid email or password").
 *
 * The service only THROWS it; it doesn't know about web pages. The page controller that called
 * the service catches it and shows the message on the page.
 * RuntimeException = "unchecked", so we don't need "throws ..." on every method.
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
