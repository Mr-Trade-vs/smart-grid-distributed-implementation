package co.edu.icesi.ami.distributed.config;

import java.security.Principal;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import co.edu.icesi.ami.distributed.cod.ScopeService;
import co.edu.icesi.ami.distributed.cod.TokenService;

/**
 * Canal WebSocket/STOMP entre el COD y la Estación del Operador. En el CONNECT se valida el token
 * (C7) y se registra el ámbito del operador (C6); sin token válido no hay conexión.
 */
@Configuration
@Profile("cod")
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final TokenService tokens;
    private final ScopeService scopes;

    public WebSocketConfig(TokenService tokens, ScopeService scopes) {
        this.tokens = tokens;
        this.scopes = scopes;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue", "/topic");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (acc == null || acc.getCommand() == null) {
                    return message;
                }
                if (StompCommand.CONNECT.equals(acc.getCommand())) {
                    TokenService.Usuario u = tokens.validate(acc.getFirstNativeHeader("Authorization"));
                    if (u == null) {
                        throw new IllegalArgumentException("Token inválido");
                    }
                    Principal p = u::nombre;
                    acc.setUser(p);
                    scopes.connected(u.nombre(), u.circuitos());
                }
                return message;
            }
        });
    }
}
