package com.example.apigateway.Config;

import com.example.apigateway.Utils.HttpResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.SerializationFeature; // Importante
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.context.MessageSource;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class AuthenticationFilter extends AbstractGatewayFilterFactory<AuthenticationFilter.Config> {

    private final SecretKey KEY = Keys.hmacShaKeyFor(
            "ESTA_ES_UNA_LLAVE_MUY_SECRETA_Y_LARGA_PARA_SEGURIDAD_123456".getBytes(StandardCharsets.UTF_8));

    // Configuramos el mapper para que la fecha sea String
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);

    private final MessageSource messageSource;

    public AuthenticationFilter(MessageSource messageSource) {
        super(Config.class);
        this.messageSource = messageSource;
    }

    public static class Config {
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                return onError(exchange, "security.auth.required", HttpStatus.UNAUTHORIZED);
            }

            try {
                String token = authHeader.substring(7);
                Jwts.parser().verifyWith(KEY).build().parseSignedClaims(token);
                return chain.filter(exchange);
            } catch (Exception e) {
                return onError(exchange, "security.token.invalid", HttpStatus.UNAUTHORIZED);
            }
        };
    }

    private Mono<Void> onError(ServerWebExchange exchange, String key, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        java.util.Locale locale = exchange.getLocaleContext().getLocale();
        if (locale == null) {
            locale = java.util.Locale.ENGLISH;
        }

        String message = messageSource.getMessage(key, null, key, locale);
        ResponseEntity<Object> entity = HttpResponse.send(message, status);

        try {
            byte[] bytes = mapper.writeValueAsBytes(entity.getBody());
            DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
            return exchange.getResponse().writeWith(Mono.just(buffer));
        } catch (Exception e) {
            return exchange.getResponse().setComplete();
        }
    }
}