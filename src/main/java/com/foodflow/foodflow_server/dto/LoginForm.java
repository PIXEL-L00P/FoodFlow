package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.NotBlank;

/** The login form (/login). */
public class LoginForm {

    @NotBlank(message = "Please enter your email address")
    private String email;

    @NotBlank(message = "Please enter your password")
    private String password;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
