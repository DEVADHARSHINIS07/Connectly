
package com.connectly.connectly.service;

import com.connectly.connectly.dto.UserResponse;
import com.connectly.connectly.dto.UserSearchResponse;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Get current logged-in user
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getConnectId(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }

    // Search users by name or ConnectID
    @Transactional(readOnly = true)
    public List<UserSearchResponse> searchUsers(String query) {

        if (query == null || query.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Search query cannot be empty"
            );
        }

        String search = query.trim();

        return userRepository
                .findByNameContainingIgnoreCaseOrConnectIdContainingIgnoreCase(
                        search,
                        search
                )
                .stream()
                .map(user -> new UserSearchResponse(
                        user.getId(),
                        user.getName(),
                        user.getConnectId()
                ))
                .toList();
    }
}
