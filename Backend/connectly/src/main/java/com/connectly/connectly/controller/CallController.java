package com.connectly.connectly.controller;

import com.connectly.connectly.dto.CallSignal;
import com.connectly.connectly.entity.CallLog;
import com.connectly.connectly.service.CallService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class CallController {
    private final CallService calls;
    private final String stunUrl;
    private final String turnUrl;
    private final String turnUsername;
    private final String turnCredential;

    public CallController(CallService calls,
                          @Value("${app.webrtc.stun-url:stun:stun.l.google.com:19302}") String stunUrl,
                          @Value("${app.webrtc.turn-url:}") String turnUrl,
                          @Value("${app.webrtc.turn-username:}") String turnUsername,
                          @Value("${app.webrtc.turn-credential:}") String turnCredential) {
        this.calls = calls;
        this.stunUrl = stunUrl;
        this.turnUrl = turnUrl;
        this.turnUsername = turnUsername;
        this.turnCredential = turnCredential;
    }

    @MessageMapping("/call.signal")
    public void signal(@Payload CallSignal signal, Principal principal) {
        if (principal == null) throw new IllegalArgumentException("Not authenticated");
        calls.handle(principal.getName(), signal);
    }

    @MessageExceptionHandler(IllegalArgumentException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public Map<String, String> error(IllegalArgumentException ex) {
        return Map.of("error", ex.getMessage());
    }

    @GetMapping("/api/calls")
    public List<CallLog> history(Authentication a) { return calls.history(a.getName()); }

    @GetMapping("/api/calls/ice-servers")
    public List<Map<String, String>> iceServers() {
        List<Map<String, String>> servers = new ArrayList<>();
        servers.add(Map.of("urls", stunUrl));
        if (!turnUrl.isBlank()) {
            servers.add(Map.of("urls", turnUrl, "username", turnUsername, "credential", turnCredential));
        }
        return servers;
    }
}
