
package com.connectly.connectly.controller;

import com.connectly.connectly.dto.ConnectIdResponse;
import com.connectly.connectly.dto.UserSearchResponse;
import com.connectly.connectly.service.ConnectIdService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/connect-id")
public class ConnectIdController {

    private final ConnectIdService connectIdService;

    public ConnectIdController(
            ConnectIdService connectIdService) {

        this.connectIdService = connectIdService;
    }

    // Get My ConnectID
    @GetMapping("/me")
    public ResponseEntity<ConnectIdResponse> getMyConnectId(
            Authentication authentication) {

        ConnectIdResponse response =
                connectIdService.getMyConnectId(
                    authentication.getName()
                );

        return ResponseEntity.ok(response);
    }

    // Search User Using ConnectID
    @GetMapping("/search/{connectId}")
    public ResponseEntity<UserSearchResponse> searchByConnectId(
            @PathVariable String connectId) {

        UserSearchResponse response =
                connectIdService.findUserByConnectId(connectId);

        return ResponseEntity.ok(response);
    }
}

