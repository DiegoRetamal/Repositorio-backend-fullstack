package cl.delicias.backend.dto;

import cl.delicias.backend.model.Pizza;
import com.fasterxml.jackson.annotation.JsonProperty;

public record PizzaResponse(
        Long id,
        String nombre,
        Integer precio,
        @JsonProperty("desc") String desc,
        String img,
        boolean disponible
) {
    public static PizzaResponse of(Pizza p) {
        return new PizzaResponse(p.getId(), p.getNombre(), p.getPrecio(), p.getDescripcion(), p.getImg(), p.isDisponible());
    }
}
