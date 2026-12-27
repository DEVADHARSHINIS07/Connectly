
package com.connectly.connectly.security;

import com.connectly.connectly.service.ChatService;
import com.connectly.connectly.service.DeviceSecurityService;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Principal;

@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private static final String CONVERSATION_TOPIC =
            "/topic/conversations/";

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final DeviceSecurityService deviceSecurityService;
    private final ChatService chatService;

    public WebSocketAuthInterceptor(
            JwtTokenProvider jwtTokenProvider,
            CustomUserDetailsService userDetailsService,
            DeviceSecurityService deviceSecurityService,
            ChatService chatService) {

        this.jwtTokenProvider = jwtTokenProvider;
        this.userDetailsService = userDetailsService;
        this.deviceSecurityService = deviceSecurityService;
        this.chatService = chatService;
    }

    @Override
    public Message<?> preSend(
            Message<?> message,
            MessageChannel channel) {

        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(
                        message,
                        StompHeaderAccessor.class
                );

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {
            authenticate(accessor);

        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            requireLiveSession(accessor);
            authorizeSubscription(accessor);

        } else if (StompCommand.SEND.equals(command)) {
            requireLiveSession(accessor);
            authorizeSend(accessor);
        }

        return message;
    }

    // Logout, password reset and account deletion also stop already-open sockets from sending.
    private void requireLiveSession(StompHeaderAccessor accessor) {
        Object id = accessor.getSessionAttributes() == null ? null : accessor.getSessionAttributes().get("sessionId");
        if (accessor.getUser() == null || !(id instanceof Long sessionId)
                || !deviceSecurityService.isSessionAuthorized(sessionId, accessor.getUser().getName())) {
            throw new MessagingException("Session is no longer valid");
        }
    }

    // =====================================
    // CONNECT - JWT AUTHENTICATION
    // =====================================

    private void authenticate(StompHeaderAccessor accessor) {

        String header =
                accessor.getFirstNativeHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            throw new MessagingException(
                    "Missing Authorization header"
            );
        }

        String token = header.substring(7);

        if (!jwtTokenProvider.validateToken(token)) {
            throw new MessagingException(
                    "Invalid or expired JWT token"
            );
        }

        String email =
                jwtTokenProvider.getEmailFromToken(token);

        Long sessionId =
                jwtTokenProvider.getSessionIdFromToken(token);

        if (!deviceSecurityService.isSessionAuthorized(
                sessionId, email)) {

            throw new MessagingException(
                    "Device session is revoked or unauthorized"
            );
        }

        UserDetails userDetails =
                userDetailsService.loadUserByUsername(email);

        if (!userDetails.isEnabled()) {
            throw new MessagingException(
                    "Account is disabled"
            );
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        email,
                        null,
                        userDetails.getAuthorities()
                );

        accessor.setUser(authentication);
        if (accessor.getSessionAttributes() != null) accessor.getSessionAttributes().put("sessionId", sessionId);
    }

    // =====================================
    // SEND - DESTINATION AUTHORIZATION
    // =====================================

    private void authorizeSend(StompHeaderAccessor accessor) {

        Principal user = accessor.getUser();

        if (user == null) {
            throw new MessagingException("Not authenticated");
        }

        String destination = accessor.getDestination();

        if (destination == null) {
            throw new MessagingException("Missing destination");
        }

        if ("/app/chat.send".equals(destination)
                || "/app/chat.delivered".equals(destination)
                || "/app/chat.read".equals(destination)
                || "/app/chat.typing".equals(destination)
                || "/app/chat.edit".equals(destination)
                || "/app/chat.deleteForMe".equals(destination)
                || "/app/chat.deleteForEveryone".equals(destination)
                || "/app/chat.react".equals(destination)
                || "/app/call.signal".equals(destination)) {

            return;
        }

        throw new MessagingException(
                "Sending to this destination is not allowed"
        );
    }

    // =====================================
    // SUBSCRIBE - MEMBERSHIP AUTHORIZATION
    // =====================================

    private void authorizeSubscription(
            StompHeaderAccessor accessor) {

        Principal user = accessor.getUser();

        if (user == null) {
            throw new MessagingException("Not authenticated");
        }

        String destination = accessor.getDestination();

        if (destination == null) {
            throw new MessagingException("Missing destination");
        }

        if (destination.startsWith("/user/queue/")) {
            return;
        }

        if (destination.startsWith(CONVERSATION_TOPIC)) {

            Long conversationId;

            try {
                conversationId = Long.valueOf(
                        destination.substring(
                                CONVERSATION_TOPIC.length()
                        )
                );

            } catch (NumberFormatException exception) {

                throw new MessagingException(
                        "Invalid conversation id"
                );
            }

            if (!chatService.isMember(
                    user.getName(),
                    conversationId)) {

                throw new MessagingException(
                        "You are not a member of this conversation"
                );
            }

            return;
        }

        throw new MessagingException(
                "Subscription to this destination is not allowed"
        );
    }
}
