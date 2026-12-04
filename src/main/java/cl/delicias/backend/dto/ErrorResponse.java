package cl.delicias.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Formato único de error para toda la API. */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        List<String> details
) {
}
