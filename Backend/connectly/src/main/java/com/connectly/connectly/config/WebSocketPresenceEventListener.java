package com.connectly.connectly.config;

import com.connectly.connectly.service.PresenceService;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class WebSocketPresenceEventListener {

    private final PresenceService presence;

    public WebSocketPresenceEventListener(PresenceService presence) {
        this.presence = presence;
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor =
                StompHeaderAccessor.wrap(event.getMessage());

        String sessionId = accessor.getSessionId();

        if (event.getUser() == null || sessionId == null) {
            return;
        }

        presence.userConnected(
                event.getUser().getName(),
                sessionId
        );
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();

        if (sessionId != null) {
            presence.userDisconnected(sessionId);
        }
    }
}