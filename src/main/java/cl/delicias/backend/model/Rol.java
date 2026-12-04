package cl.delicias.backend.model;

/** Roles del sistema. En el JWT viajan como "CLIENTE"/"ADMIN" y Spring los usa como ROLE_CLIENTE/ROLE_ADMIN. */
public enum Rol {
    CLIENTE,
    ADMIN
}
