package com.connectly.connectly.config;

import com.connectly.connectly.security.WebSocketAuthInterceptor;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig
        implements WebSocketMessageBrokerConfigurer {

    private final WebSocketAuthInterceptor authInterceptor;

    public WebSocketConfig(
            WebSocketAuthInterceptor authInterceptor) {

        this.authInterceptor = authInterceptor;
    }

    @Override
    public void configureMessageBroker(
            MessageBrokerRegistry config) {

        // Message subscription destinations
        config.enableSimpleBroker(
            "/topic",
            "/queue"
        );

        // Client message destination prefix
        config.setApplicationDestinationPrefixes(
            "/app"
        );

        // User-specific message destination
        config.setUserDestinationPrefix(
            "/user"
        );
    }

    @Override
    public void registerStompEndpoints(
            StompEndpointRegistry registry) {

        registry.addEndpoint("/ws")
                .setAllowedOrigins(
                    "http://localhost:3000",
                    "http://localhost:5173",
                    "http://localhost:8080",
                    "http://127.0.0.1:8080"
                );
    }

    // JWT check on STOMP CONNECT / SUBSCRIBE
    @Override
    public void configureClientInboundChannel(
            ChannelRegistration registration) {

        registration.interceptors(authInterceptor);
    }
}
