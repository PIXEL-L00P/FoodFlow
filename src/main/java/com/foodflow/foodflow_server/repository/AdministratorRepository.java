package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.Administrator;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for administrators.
 * The inherited count() method (SELECT COUNT(*) FROM administrator) tells the setup page
 * whether any administrator exists yet.
 */
public interface AdministratorRepository extends JpaRepository<Administrator, Long> {
}
