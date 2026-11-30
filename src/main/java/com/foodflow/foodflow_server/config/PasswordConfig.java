package com.foodflow.foodflow_server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * One shared BCrypt password encoder for the whole application.
 *
 * @Configuration = a class that creates objects for Spring.
 * @Bean = "call this method once at startup and keep the result". Any class that asks for a
 * PasswordEncoder in its constructor (AuthService, SetupService, later the profile and admin
 * services) receives this same object. Before, AuthService made its own; now that several
 * services hash passwords, one shared encoder keeps them consistent.
 */
@Configuration
public class PasswordConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
