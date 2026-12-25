
package com.connectly.connectly.websocket;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.UserRepository;
import com.connectly.connectly.security.JwtTokenProvider;
import com.connectly.connectly.service.DeviceSecurityService;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.List;

@Component
public class JwtChannelInterceptor implements ChannelInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final DeviceSecurityService deviceSecurityService;
    private final UserRepository userRepository;
    private final ConversationMemberRepository memberRepository;

    public JwtChannelInterceptor(
            JwtTokenProvider jwtTokenProvider,
            DeviceSecurityService deviceSecurityService,
            UserRepository userRepository,
            ConversationMemberRepository memberRepository) {

        this.jwtTokenProvider = jwtTokenProvider;
        this.deviceSecurityService = deviceSecurityService;
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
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

        if (accessor == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();

        if (StompCommand.CONNECT.equals(command)) {

            List<String> headers =
                    accessor.getNativeHeader("Authorization");

            if (headers == null || headers.isEmpty()) {
                throw new IllegalArgumentException(
                        "Authorization header is required"
                );
            }

            String authHeader = headers.get(0);

            if (authHeader == null ||
                    !authHeader.startsWith("Bearer ")) {
                throw new IllegalArgumentException(
                        "Invalid Authorization header"
                );
            }

            String token = authHeader.substring(7);

            if (!jwtTokenProvider.validateToken(token)) {
                throw new IllegalArgumentException(
                        "Invalid or expired token"
                );
            }

            String email =
                    jwtTokenProvider.getEmailFromToken(token);

            Long sessionId =
                    jwtTokenProvider.getSessionIdFromToken(token);

            if (sessionId == null ||
                    !deviceSecurityService.isSessionAuthorized(
                            sessionId, email)) {
                throw new IllegalArgumentException(
                        "Device session is not authorized"
                );
            }

            Authentication authentication =
                    new UsernamePasswordAuthenticationToken(
                            email,
                            null,
                            List.of()
                    );

            accessor.setUser(authentication);
        }

        if (StompCommand.SUBSCRIBE.equals(command)) {

            Principal principal = accessor.getUser();
            String destination = accessor.getDestination();

            if (principal == null || destination == null) {
                throw new IllegalArgumentException(
                        "Unauthorized subscription"
                );
            }

            String prefix = "/topic/conversations/";

            if (!destination.startsWith(prefix)) {
                throw new IllegalArgumentException(
                        "Invalid subscription destination"
                );
            }

            String conversationIdText =
                    destination.substring(prefix.length());

            if (!conversationIdText.matches("\\d+")) {
                throw new IllegalArgumentException(
                        "Invalid conversation ID"
                );
            }

            Long conversationId =
                    Long.parseLong(conversationIdText);

            User user = userRepository.findByEmail(
                    principal.getName()
            ).orElseThrow(() ->
                    new IllegalArgumentException("User not found")
            );

            boolean isMember =
                    memberRepository
                            .existsByConversation_IdAndUser_Id(
                                    conversationId,
                                    user.getId()
                            );

            if (!isMember) {
                throw new IllegalArgumentException(
                        "You are not a member of this conversation"
                );
            }
        }

        if (StompCommand.SEND.equals(command)) {

            String destination = accessor.getDestination();

            if (!"/app/chat.send".equals(destination)) {
                throw new IllegalArgumentException(
                        "Invalid message destination"
                );
            }
        }

        return message;
    }
}
