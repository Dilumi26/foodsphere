package com.foodsphere.user.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring writes the code behind this interface: save, findById, and the methods below. */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    /** Is there any account with this role? Used at start-up to create the first admin (#45). */
    boolean existsByRole(Role role);
}
