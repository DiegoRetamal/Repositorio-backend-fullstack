package cl.delicias.backend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/estado")
@Tag(name = "Estado", description = "Verificación de que el backend y la base de datos están operativos")
public class EstadoController {

    private final DataSource dataSource;

    public EstadoController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping
    @Operation(summary = "Comprobar conexión a la base de datos",
            description = "Abre una conexión real a la BD y devuelve el motor y la URL usados.")
    public ResponseEntity<Map<String, Object>> estado() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        try (Connection c = dataSource.getConnection()) {
            body.put("api", "UP");
            body.put("baseDeDatos", "UP");
            body.put("motor", c.getMetaData().getDatabaseProductName() + " " + c.getMetaData().getDatabaseProductVersion());
            body.put("url", c.getMetaData().getURL());
            return ResponseEntity.ok(body);
        } catch (SQLException e) {
            body.put("api", "UP");
            body.put("baseDeDatos", "DOWN");
            body.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
        }
    }
}
