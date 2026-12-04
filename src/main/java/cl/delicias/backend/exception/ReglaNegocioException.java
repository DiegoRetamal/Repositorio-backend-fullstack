package cl.delicias.backend.exception;

/** Se lanza cuando una operación válida en formato viola una regla de negocio (HTTP 409). */
public class ReglaNegocioException extends RuntimeException {

    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
