package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Database access for ALL accounts (providers, recipients, admins).
 *
 * HOW A REPOSITORY WORKS (first one in the project):
 * - This is only an INTERFACE. We never write a class that implements it.
 * - When the server starts, Spring Data JPA creates a hidden class behind this interface
 *   and gives it to any service that asks for a UserRepository (dependency injection).
 * - "extends JpaRepository<User, Long>" = repository for the User entity, whose id is a Long.
 *   That alone gives us save(), findById(), findAll(), delete(), count(), ... for free.
 * - Extra methods are written ONLY as a name. Spring reads the name and writes the SQL:
 *     findByEmail(email)   ->  SELECT ... FROM users ... WHERE email = ?
 *     existsByEmail(email) ->  SELECT COUNT(...) ... WHERE email = ?  (true if > 0)
 *
 * Because User uses JOINED inheritance, a query on User also LEFT JOINs food_provider,
 * recipient_organization and administrator, so we get back the right subclass object
 * (e.g. a FoodProvider) automatically.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** Optional = "maybe a user, maybe nothing": forces us to handle "email not found". */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** "Flagged accounts" page: all accounts with this status, oldest first (the one waiting longest on top). */
    List<User> findByAccountStatusOrderByCreatedAtAsc(AccountStatus status);

    /** The waiting count on the admin dashboard: SELECT COUNT(*) ... WHERE account_status = ? */
    long countByAccountStatus(AccountStatus status);

    /**
     * Only the status of one account (a tiny query, used by AccessInterceptor on every page).
     * @Query lets us write the query ourselves in JPQL: it talks about the User CLASS and its
     * fields (u.accountStatus), not the table, and Hibernate turns it into SQL.
     */
    @Query("select u.accountStatus from User u where u.userId = :id")
    Optional<AccountStatus> findAccountStatusById(@Param("id") Long id);
}
