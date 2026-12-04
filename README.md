# Delicias De Lo Errazuriz — Backend (Spring Boot)

API REST para la tienda de pizzas (frontend Next.js en `delicias-tienda`).

## Requisitos
- Java 17 o superior
- Maven 3.9+ (o usar tu IDE: IntelliJ / VS Code / Eclipse / STS)
- Opcional: Docker (solo si quieres MySQL en vez de H2)

## Ejecutar (base de datos H2 en archivo, sin instalar nada)
```bash
cd delicias-backend
mvn spring-boot:run
```
- API: http://localhost:8080/api
- **Swagger UI: http://localhost:8080/swagger-ui.html**
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Estado/BD: http://localhost:8080/api/estado
- Consola H2: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:file:./data/deliciasdb`, usuario `sa`, sin clave)

La primera vez se cargan automáticamente las 7 pizzas del menú (las que estaban en `db.json`).

## Ejecutar con MySQL
```bash
docker compose up -d
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```
Variables opcionales: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`.

## Tests
```bash
mvn test
```

## Conectar el frontend
En la carpeta del frontend copia `.env.local.example` a `.env.local` (apunta a `http://localhost:8080/api`),
luego `npm run dev` y abre http://localhost:3000. Ya no se necesita `json-server`.
Para comprar hay que iniciar sesión (el frontend redirige a `/login`).

## Seguridad (JWT + roles)
Al arrancar se crea un administrador inicial: **`admin@delicias.cl` / `Admin123!`**
(cámbialo con las variables de entorno `ADMIN_EMAIL` y `ADMIN_PASSWORD` antes del primer arranque).
Los clientes se registran desde el frontend (`/login`) o con `POST /api/auth/register` y siempre quedan con rol `CLIENTE`.

En producción define también `JWT_SECRET` (mínimo 32 caracteres aleatorios); si no, se usa una clave de desarrollo.

**Probar en Swagger:** `POST /api/auth/login` → copia el `accessToken` → botón **Authorize** (arriba a la derecha) → pega el token
(sin escribir "Bearer") → ya puedes llamar a los endpoints protegidos.

## Endpoints
Acceso: 🌐 público · 🔑 cualquier usuario con sesión · 🛡️ solo ADMIN

| Acceso | Método | Ruta | Descripción |
|---|---|---|---|
| 🌐 | POST | `/api/auth/register` | Crear cuenta (rol CLIENTE) |
| 🌐 | POST | `/api/auth/login` | Iniciar sesión → accessToken + refreshToken |
| 🌐 | POST | `/api/auth/refresh` | Renovar tokens (rota el refreshToken) |
| 🌐 | POST | `/api/auth/logout` | Revocar el refreshToken |
| 🔑 | GET | `/api/auth/me` | Usuario actual |
| 🌐 | GET | `/api/pizzas?buscar=&soloDisponibles=` | Listar / buscar menú |
| 🌐 | GET | `/api/pizzas/{id}` | Obtener pizza |
| 🛡️ | POST / PUT / DELETE | `/api/pizzas`, `/api/pizzas/{id}` | Crear / actualizar / eliminar pizza (409 si tiene pedidos) |
| 🛡️ | GET/POST | `/api/clientes` | Listar / crear clientes |
| 🛡️ | GET/PUT/DELETE | `/api/clientes/{id}` | Obtener / actualizar / eliminar |
| 🔑 | POST | `/api/pedidos` | Crear pedido (checkout); queda a nombre del usuario |
| 🔑 | GET | `/api/pedidos/mis-pedidos` | Mis pedidos |
| 🔑 | GET | `/api/pedidos/{id}` | Obtener pedido (cliente: solo los suyos) |
| 🛡️ | GET | `/api/pedidos?estado=&clienteId=` | Listar todos los pedidos |
| 🛡️ | PUT | `/api/pedidos/{id}` | Modificar pedido (solo PENDIENTE) |
| 🛡️ | PATCH | `/api/pedidos/{id}/estado` | Cambiar estado |
| 🛡️ | DELETE | `/api/pedidos/{id}` | Eliminar pedido (PENDIENTE/CANCELADO) |
| 🛡️ | GET | `/api/usuarios` | Listar usuarios |
| 🛡️ | PATCH | `/api/usuarios/{id}/rol` | Cambiar rol |
| 🛡️ | PATCH | `/api/usuarios/{id}/activo` | Activar / desactivar cuenta |
| 🌐 | GET | `/api/estado` | Verifica conexión a la BD |
