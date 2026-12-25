
package com.connectly.connectly.service;

import com.connectly.connectly.dto.ConnectIdResponse;
import com.connectly.connectly.dto.UserSearchResponse;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConnectIdService {

    private final UserRepository userRepository;

    public ConnectIdService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Get my ConnectID
    @Transactional(readOnly = true)
    public ConnectIdResponse getMyConnectId(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );

        return new ConnectIdResponse(
                user.getConnectId()
        );
    }

    // Find user using ConnectID
    @Transactional(readOnly = true)
    public UserSearchResponse findUserByConnectId(
            String connectId) {

        User user = userRepository.findByConnectId(
                connectId.trim().toUpperCase()
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "No user found with this ConnectID"
                )
        );

        return new UserSearchResponse(
                user.getId(),
                user.getName(),
                user.getConnectId()
        );
    }
}
