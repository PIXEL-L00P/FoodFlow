package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * The email and password given at login.
 * Passed from the login page to AuthService.
 */
public record LoginRequest(

        @NotBlank(message = "email is required")
        String email,

        @NotBlank(message = "password is required")
        String password
) {
}
