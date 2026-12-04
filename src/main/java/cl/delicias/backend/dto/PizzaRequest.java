package cl.delicias.backend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cuerpo para crear/actualizar una pizza. El campo "desc" mantiene el nombre usado por el frontend. */
public record PizzaRequest(
        @Schema(example = "Pepperoni Suprema")
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
        String nombre,

        @Schema(example = "8990", description = "Precio en pesos chilenos")
        @NotNull(message = "El precio es obligatorio")
        @Min(value = 1, message = "El precio debe ser mayor a 0")
        Integer precio,

        @Schema(example = "Doble pepperoni con queso mozzarella.")
        @JsonProperty("desc")
        @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
        String desc,

        @Schema(example = "https://images.unsplash.com/photo-1534308983496-4fabb1a015ee?auto=format&fit=crop&w=500&q=80")
        @Size(max = 500, message = "La URL de la imagen no puede superar los 500 caracteres")
        String img,

        @Schema(example = "true", description = "Si se omite, la pizza queda disponible")
        Boolean disponible
) {
}
