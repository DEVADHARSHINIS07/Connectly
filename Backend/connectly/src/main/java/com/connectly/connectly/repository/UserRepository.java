
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.User;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Find user by email
    Optional<User> findByEmail(String email);

    // Check whether email already exists
    boolean existsByEmail(String email);

    // Find user by ConnectID
    Optional<User> findByConnectId(String connectId);

    // Check whether ConnectID already exists
    boolean existsByConnectId(String connectId);

    // Search users by name or ConnectID
    List<User> findByNameContainingIgnoreCaseOrConnectIdContainingIgnoreCase(
            String name,
            String connectId
    );
}
