package cl.delicias.backend.exception;

/** Login o refresh fallido. El mensaje es deliberadamente genérico para no revelar qué dato falló. */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
