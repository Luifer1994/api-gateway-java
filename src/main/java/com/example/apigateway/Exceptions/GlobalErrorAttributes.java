package com.example.apigateway.Exceptions;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.web.reactive.error.DefaultErrorAttributes;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class GlobalErrorAttributes extends DefaultErrorAttributes {

    private final MessageSource messageSource;

    @Override
    public Map<String, Object> getErrorAttributes(ServerRequest request, ErrorAttributeOptions options) {
        Map<String, Object> map = super.getErrorAttributes(request, options);
        Throwable error = getError(request);

        // Determinamos el Locale (idioma)
        Locale locale = request.exchange().getLocaleContext().getLocale();
        if (locale == null) {
            locale = Locale.ENGLISH;
        }

        String messageKey = "error.internal";
        HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;

        if (error instanceof ResponseStatusException) {
            ResponseStatusException rse = (ResponseStatusException) error;
            status = HttpStatus.valueOf(rse.getStatusCode().value());

            if (status == HttpStatus.NOT_FOUND) {
                messageKey = "error.route.not.found";
            } else {
                // Si el mensaje de la excepción es una key válida (sin espacios), la usamos
                // Simplificación: asumimos que si no tiene espacios es una key
                String msg = rse.getReason();
                if (msg != null && !msg.contains(" ")) {
                    messageKey = msg;
                }
            }
        }

        // Resolvimos el mensaje
        String localizedMessage = messageSource.getMessage(messageKey, null, messageKey, locale);

        // Limpiamos el mapa por defecto de Spring (timestamp, path, requestId, error)
        // Y armamos nuestra estructura estándar
        Map<String, Object> errorResponse = new HashMap<>();
        errorResponse.put("success", false);
        errorResponse.put("message", localizedMessage);

        return errorResponse;
    }
}
